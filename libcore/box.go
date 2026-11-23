package libcore

import (
	"context"
	"encoding/binary"
	"errors"
	"fmt"
	"io"
	"libcore/device"
	"libcore/internal/mihomobridge"
	"log"
	"net"
	"net/http"
	"runtime"
	"runtime/debug"
	"strings"
	"sync"
	"sync/atomic"

	"github.com/matsuridayo/libneko/protect_server"
	"github.com/matsuridayo/libneko/speedtest"

	box "github.com/sagernet/sing-box"
	"github.com/sagernet/sing-box/adapter"
	"github.com/sagernet/sing-box/constant"
	"github.com/sagernet/sing-box/experimental/v2rayapi"
	"github.com/sagernet/sing-box/option"
	"github.com/sagernet/sing-box/protocol/group"
	SJSON "github.com/sagernet/sing/common/json"
	M "github.com/sagernet/sing/common/metadata"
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
	cancel context.CancelFunc
	state  int

	v2api        *v2rayapi.StatsService
	selector     *group.Selector
	pauseManager pause.Manager
}

func NewSingBoxInstance(config string, localTransport LocalDNSTransport) (b *BoxInstance, err error) {
	defer device.DeferPanicToError("NewSingBoxInstance", func(err_ error) { err = err_ })

	ctx, cancel := context.WithCancel(context.Background())
	defer func() {
		if b == nil {
			cancel()
		}
	}()
	ctx = boxContext(ctx, localTransport)
	service.MustRegister[adapter.PlatformInterface](ctx, boxPlatformInterfaceInstance)

	if isBgProcess {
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

	// create box
	instance, err := box.New(box.Options{
		Options:           options,
		Context:           ctx,
		PlatformLogWriter: boxPlatformLogWriter,
	})
	if err != nil {
		return nil, fmt.Errorf("create sing-box service: %w", err)
	}

	b = &BoxInstance{
		Box:          instance,
		cancel:       cancel,
		pauseManager: service.FromContext[pause.Manager](ctx),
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
		return b.Box.Start()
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
	transport := &http.Transport{DisableKeepAlives: true}
	if i != nil {
		out := i.Box.Outbound().Default()
		transport.DialContext = func(ctx context.Context, network, address string) (net.Conn, error) {
			return out.DialContext(ctx, network, M.ParseSocksaddr(address))
		}
	}
	defer transport.CloseIdleConnections()
	return speedtest.UrlTest(&http.Client{Transport: transport}, link, timeout, speedtest.UrlTestStandard_RTT)
}

var protectCloser io.Closer

func goServeProtect(start bool) {
	if protectCloser != nil {
		protectCloser.Close()
		protectCloser = nil
	}
	if start {
		protectCloser = protect_server.ServeProtect("protect_path", false, 0, func(fd int) {
			intfBox.AutoDetectInterfaceControl(int32(fd))
		})
	}
}
