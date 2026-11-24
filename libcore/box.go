package libcore

import (
	"context"
	"crypto/x509"
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"libcore/device"
	"libcore/internal/mihomobridge"
	"libcore/internal/urltest"
	"log"
	"runtime"
	"runtime/debug"
	"strings"
	"sync"
	"sync/atomic"

	box "github.com/sagernet/sing-box"
	"github.com/sagernet/sing-box/adapter"
	"github.com/sagernet/sing-box/constant"
	"github.com/sagernet/sing-box/experimental/v2rayapi"
	sblog "github.com/sagernet/sing-box/log"
	"github.com/sagernet/sing-box/option"
	"github.com/sagernet/sing-box/protocol/group"
	SJSON "github.com/sagernet/sing/common/json"
	N "github.com/sagernet/sing/common/network"
	"github.com/sagernet/sing/service"
	"github.com/sagernet/sing/service/pause"
	xray "github.com/xtls/xray-core/core"
)

var (
	mainInstance atomic.Pointer[BoxInstance]
	mainAccess   sync.Mutex
)

func VersionBox() string {
	version := []string{
		"sing-box: " + constant.Version,
		"Xray: " + xray.Version(),
		"Mihomo: " + mihomobridge.Version(),
		runtime.Version() + "@" + runtime.GOOS + "/" + runtime.GOARCH,
	}

	var tags string
	debugInfo, loaded := debug.ReadBuildInfo()
	if loaded {
		for _, setting := range debugInfo.Settings {
			switch setting.Key {
			case "-tags":
				tags = setting.Value
			}
		}
	}

	if tags != "" {
		version = append(version, tags)
	}

	return strings.Join(version, "\n")
}

func ResetAllConnections(system bool) {
	if instance := mainInstance.Load(); system && instance != nil {
		instance.Box.Network().ResetNetwork(context.Background())
		log.Println("Reset system connections done")
	}
}

type BoxInstance struct {
	access sync.Mutex

	*box.Box
	cancel  context.CancelFunc
	state   int
	forTest bool

	v2api        *v2rayapi.StatsService
	selector     *group.Selector
	pauseManager pause.Manager
	certStore    adapter.CertificateStore
}

func NewSingBoxInstance(config string, localTransport LocalDNSTransport) (*BoxInstance, error) {
	return newSingBoxInstance(config, localTransport, !isBgProcess)
}

// NewSingBoxTestInstance creates an isolated sing-box instance for foreground
// URL/latency tests. It disables PlatformLogWriter and CacheFile so test boxes
// never contend on the shared bbolt cache.db held by the :bg VPN service or by
// concurrent test workers.
func NewSingBoxTestInstance(config string, localTransport LocalDNSTransport) (*BoxInstance, error) {
	return newSingBoxInstance(config, localTransport, true)
}

func newSingBoxInstance(config string, localTransport LocalDNSTransport, forTest bool) (b *BoxInstance, err error) {
	defer device.DeferPanicToError("NewSingBoxInstance", func(err_ error) { err = err_ })

	ctx, cancel := context.WithCancel(context.Background())
	defer func() {
		if b == nil {
			cancel()
		}
	}()
	ctx = boxContext(ctx, localTransport)
	service.MustRegister[adapter.PlatformInterface](ctx, &boxPlatformInterfaceWrapper{})

	if isBgProcess && !forTest {
		loadAssets.Do(extractAssets)
	}
	upgraded, err := NormalizeSingBoxConfig(config)
	if err != nil {
		return nil, err
	}
	options, err := SJSON.UnmarshalExtendedContext[option.Options](ctx, []byte(upgraded))
	if err != nil {
		return nil, fmt.Errorf("decode sing-box config: %w", err)
	}

	var platformLogWriter sblog.PlatformWriter = boxPlatformLogWriter
	if forTest {
		// sing-box 1.14 enables CacheFile whenever PlatformLogWriter != nil;
		// stripping it prevents bbolt flock deadlocks against :bg and sibling tests.
		platformLogWriter = nil
		if options.Experimental != nil {
			options.Experimental.CacheFile = nil
			options.Experimental.ClashAPI = nil
			options.Experimental.V2RayAPI = nil
		}
	}

	// create box
	instance, err := box.New(box.Options{
		Options:           options,
		Context:           ctx,
		PlatformLogWriter: platformLogWriter,
	})
	if err != nil {
		return nil, fmt.Errorf("create sing-box service: %w", err)
	}

	b = &BoxInstance{
		Box:          instance,
		forTest:      forTest,
		cancel:       cancel,
		pauseManager: service.FromContext[pause.Manager](ctx),
		certStore:    service.FromContext[adapter.CertificateStore](ctx),
	}

	// selector
	if proxy, ok := b.Outbound().Outbound("proxy"); ok {
		if selector, ok := proxy.(*group.Selector); ok {
			b.selector = selector
		}
	}

	return b, nil
}

func (b *BoxInstance) Start() (err error) {
	b.access.Lock()
	defer b.access.Unlock()

	defer device.DeferPanicToError("box.Start", func(err_ error) { err = err_ })

	if b.state == 0 {
		b.state = 1
		if err := b.Box.Start(); err != nil {
			return err
		}
		if isBgProcess && !b.forTest {
			go debug.FreeOSMemory()
		}
		return nil
	}
	return errors.New("already started")
}

func (b *BoxInstance) Close() (err error) {
	b.access.Lock()
	defer b.access.Unlock()

	defer device.DeferPanicToError("box.Close", func(err_ error) { err = err_ })

	// no double close
	if b.state == 2 {
		return nil
	}
	b.state = 2

	// clear main instance
	mainAccess.Lock()
	if mainInstance.CompareAndSwap(b, nil) {
		goServeProtect(false)
	}
	mainAccess.Unlock()

	// close box
	if b.cancel != nil {
		b.cancel()
	}
	return b.Box.Close()
}

func (b *BoxInstance) Sleep() {
	if b.pauseManager != nil {
		b.pauseManager.DevicePause()
	}
	// _ = b.Box.Router().ResetNetwork()
}

func (b *BoxInstance) Wake() {
	if b.pauseManager != nil {
		b.pauseManager.DeviceWake()
	}
}

func (b *BoxInstance) MetaRoutingStatus() string {
	b.access.Lock()
	defer b.access.Unlock()
	if b.state != 1 {
		return ""
	}
	return mihomobridge.RoutingStatus(b.Outbound())
}

func (b *BoxInstance) RefreshMetaRules() (string, error) {
	b.access.Lock()
	if b.state != 1 {
		b.access.Unlock()
		return "", errors.New("core not started")
	}
	outbounds := b.Outbound()
	b.access.Unlock()
	return mihomobridge.RefreshRulesNow(outbounds)
}

func CachedMetaRoutingStatus() string {
	return mihomobridge.CachedRoutingStatus(internalAssetsPath)
}

func CachedMetaRoutingStatusForSource(source string) string {
	return mihomobridge.CachedRoutingStatusForSource(internalAssetsPath, source)
}

func RefreshCachedMetaRules(source string, socksPort int32) (string, error) {
	return mihomobridge.RefreshCachedRules(internalAssetsPath, source, int(socksPort), defaultRootCAs())
}

func (b *BoxInstance) SetAsMain() {
	mainAccess.Lock()
	defer mainAccess.Unlock()
	mainInstance.Store(b)
	goServeProtect(true)
}

func (b *BoxInstance) SetV2rayStats(outbounds string) {
	b.access.Lock()
	defer b.access.Unlock()
	if b.v2api != nil {
		log.Println("duplicate call of SetV2rayStats")
		return
	}
	b.v2api = v2rayapi.NewStatsService(option.V2RayStatsServiceOptions{
		Enabled:   true,
		Outbounds: strings.Split(outbounds, "\n"),
	})
	b.Box.Router().AppendTracker(mihomobridge.TrackSelectedOutbound(b.v2api))
}

func (b *BoxInstance) QueryStats(tag, direct string) int64 {
	b.access.Lock()
	defer b.access.Unlock()
	return b.queryStats(tag, direct)
}

// QueryTrafficStats returns little-endian uplink and downlink counts for each
// newline-separated tag in request order, clearing the returned counters.
func (b *BoxInstance) QueryTrafficStats(outbounds string) []byte {
	b.access.Lock()
	defer b.access.Unlock()
	if b.v2api == nil || outbounds == "" {
		return nil
	}
	tags := strings.Split(outbounds, "\n")
	stats := make([]byte, 0, 16*len(tags))
	for _, tag := range tags {
		stats = binary.LittleEndian.AppendUint64(stats, uint64(b.queryStats(tag, "uplink")))
		stats = binary.LittleEndian.AppendUint64(stats, uint64(b.queryStats(tag, "downlink")))
	}
	return stats
}

func (b *BoxInstance) queryStats(tag, direction string) int64 {
	if b.v2api == nil {
		return 0
	}
	stats, err := b.v2api.GetStats(context.Background(), &v2rayapi.GetStatsRequest{
		Name:   "outbound>>>" + tag + ">>>traffic>>>" + direction,
		Reset_: true,
	})
	if err != nil {
		return 0
	}
	return stats.GetStat().GetValue()
}

func (b *BoxInstance) SelectOutbound(tag string) bool {
	if b.selector == nil {
		return false
	}
	previous := b.selector.Selected("tcp")
	selected := b.selector.SelectOutbound(tag)
	if selected && previous != nil && previous.Tag() != tag && intfNB4A != nil {
		intfNB4A.Selector_OnProxySelected(b.selector.Tag(), tag)
	}
	return selected
}

func UrlTest(i *BoxInstance, link string, timeout int32) (latency int32, err error) {
	defer device.DeferPanicToError("box.UrlTest", func(err_ error) { err = err_ })
	if i == nil {
		i = mainInstance.Load()
	}
	var dialer N.Dialer
	var rootCAs *x509.CertPool
	if i != nil {
		out, pickErr := urltest.PickOutbound(i.Box.Outbound())
		if pickErr != nil {
			return 0, pickErr
		}
		dialer = out
		if i.certStore != nil {
			rootCAs = i.certStore.Pool()
		}
	}
	if rootCAs == nil {
		rootCAs = defaultRootCAs()
	}
	return urltest.Test(dialer, link, timeout, rootCAs)
}

var protectCloser io.Closer

func goServeProtect(start bool) {
	if protectCloser != nil {
		_ = protectCloser.Close()
		protectCloser = nil
	}
	if start {
		protectCloser = serveProtect(getProtectSocketPath(), func(fd int) error {
			if intfBox == nil {
				return nil
			}
			return intfBox.AutoDetectInterfaceControl(int32(fd))
		})
	}
}
