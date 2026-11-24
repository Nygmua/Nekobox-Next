package libcore

import (
	"context"
	"errors"
	"fmt"
	"libcore/procfs"
	"net/netip"
	"os"
	"strings"
	"sync"
	"sync/atomic"
	"syscall"
	"time"

	"github.com/matsuridayo/libneko/neko_log"
	"github.com/sagernet/sing-box/adapter"
	sblog "github.com/sagernet/sing-box/log"
	"github.com/sagernet/sing-box/option"
	tun "github.com/sagernet/sing-tun"
	"github.com/sagernet/sing/common/logger"
	"golang.org/x/sys/unix"
)

var boxPlatformInterfaceInstance adapter.PlatformInterface = &boxPlatformInterfaceWrapper{}

type boxPlatformInterfaceWrapper struct {
	tunAddresses atomic.Pointer[[]netip.Addr]
	packageNames uidPackageCache
}

// Each slot serializes cold lookups for the same UID without holding a global
// lock across the Android callback. A colliding UID replaces only its slot.
type uidPackageCache [256]struct {
	sync.Mutex
	uid     int32
	name    string
	expires time.Time
}

func (c *uidPackageCache) lookup(uid int32, resolve func(int32) (string, error)) string {
	entry := &c[uint32(uid)%uint32(len(c))]
	entry.Lock()
	defer entry.Unlock()
	if entry.uid == uid && entry.name != "" && time.Now().Before(entry.expires) {
		return entry.name
	}
	name, err := resolve(uid)
	if err != nil || name == "" {
		return ""
	}
	entry.uid, entry.name = uid, name
	entry.expires = time.Now().Add(5 * time.Minute)
	return name
}

func (*boxPlatformInterfaceWrapper) Initialize(adapter.NetworkManager) error     { return nil }
func (*boxPlatformInterfaceWrapper) UsePlatformAutoDetectInterfaceControl() bool { return true }

func (*boxPlatformInterfaceWrapper) AutoDetectInterfaceControl(fd int) error {
	if intfBox == nil {
		return nil
	}
	if !isBgProcess {
		// The foreground process can also test profiles when the VPN is stopped.
		err := sendFdToProtect(fd, getProtectSocketPath())
		if errors.Is(err, syscall.ENOENT) || errors.Is(err, syscall.ECONNREFUSED) ||
			errors.Is(err, syscall.ECONNRESET) || errors.Is(err, syscall.EPIPE) {
			return nil
		}
		return err
	}
	return intfBox.AutoDetectInterfaceControl(int32(fd))
}

func (*boxPlatformInterfaceWrapper) UsePlatformInterface() bool { return true }

func (p *boxPlatformInterfaceWrapper) OpenInterface(options *tun.Options, platformOptions option.TunPlatformOptions) (tun.Tun, error) {
	if len(options.IncludeUID) > 0 || len(options.ExcludeUID) > 0 || len(options.IncludeAndroidUser) > 0 {
		return nil, errors.New("Android VPN app selection uses the app's VPN settings")
	}
	// VpnService owns the original descriptor. The tun adapter closes the copy.
	fd, err := intfBox.OpenTun("", "")
	if err != nil {
		return nil, fmt.Errorf("open Android VPN: %w", err)
	}
	duplicate, err := unix.FcntlInt(uintptr(fd), unix.F_DUPFD_CLOEXEC, 0)
	if err != nil {
		return nil, fmt.Errorf("duplicate Android VPN descriptor: %w", err)
	}
	options.FileDescriptor = duplicate
	device, err := tun.New(*options)
	if err != nil {
		unix.Close(duplicate)
		return nil, err
	}
	addresses := make([]netip.Addr, 0, len(options.Inet4Address)+len(options.Inet6Address))
	for _, prefix := range options.Inet4Address {
		addresses = append(addresses, prefix.Addr())
	}
	for _, prefix := range options.Inet6Address {
		addresses = append(addresses, prefix.Addr())
	}
	p.tunAddresses.Store(&addresses)
	return device, nil
}

func (*boxPlatformInterfaceWrapper) ProcessPlatformOptions(option.TunPlatformOptions) error {
	return nil
}
func (*boxPlatformInterfaceWrapper) UsePlatformDefaultInterfaceMonitor() bool { return true }
func (*boxPlatformInterfaceWrapper) CreateDefaultInterfaceMonitor(logger.Logger) tun.DefaultInterfaceMonitor {
	return &interfaceMonitorStub{}
}
func (*boxPlatformInterfaceWrapper) UsePlatformNetworkInterfaces() bool { return false }
func (*boxPlatformInterfaceWrapper) NetworkInterfaces() ([]adapter.NetworkInterface, error) {
	return nil, errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) UnderNetworkExtension() bool              { return false }
func (*boxPlatformInterfaceWrapper) NetworkExtensionIncludeAllNetworks() bool { return false }
func (*boxPlatformInterfaceWrapper) ClearDNSCache()                           {}
func (*boxPlatformInterfaceWrapper) RequestPermissionForWIFIState() error     { return nil }

func (*boxPlatformInterfaceWrapper) ReadWIFIState(context.Context) adapter.WIFIState {
	ssid, bssid, _ := strings.Cut(intfBox.WIFIState(), ",")
	return adapter.WIFIState{SSID: ssid, BSSID: bssid}
}

func (*boxPlatformInterfaceWrapper) UsePlatformConnectionOwnerFinder() bool { return true }

func (p *boxPlatformInterfaceWrapper) FindConnectionOwner(request *adapter.FindConnectionOwnerRequest) (*adapter.ConnectionOwner, error) {
	var uid int32
	if useProcfs {
		src, err := netip.ParseAddr(request.SourceAddress)
		if err != nil {
			return nil, err
		}
		dst, err := netip.ParseAddr(request.DestinationAddress)
		if err != nil {
			return nil, err
		}
		network := "tcp"
		if request.IpProtocol == syscall.IPPROTO_UDP {
			network = "udp"
		}
		uid = procfs.ResolveSocketByProcSearch(network,
			netip.AddrPortFrom(src, uint16(request.SourcePort)), netip.AddrPortFrom(dst, uint16(request.DestinationPort)))
		if uid < 0 {
			return nil, os.ErrNotExist
		}
	} else {
		var err error
		uid, err = intfBox.FindConnectionOwner(request.IpProtocol, request.SourceAddress, request.SourcePort,
			request.DestinationAddress, request.DestinationPort)
		if err != nil {
			return nil, err
		}
	}
	owner := &adapter.ConnectionOwner{UserId: uid}
	if name := p.packageNames.lookup(uid, intfBox.PackageNameByUid); name != "" {
		owner.AndroidPackageNames = []string{name}
	}
	return owner, nil
}

func (*boxPlatformInterfaceWrapper) UsePlatformWIFIMonitor() bool  { return false }
func (*boxPlatformInterfaceWrapper) UsePlatformNotification() bool { return false }
func (*boxPlatformInterfaceWrapper) SendNotification(*adapter.Notification) error {
	return errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) CancelNotification(string, int32) error {
	return errors.ErrUnsupported
}
func (p *boxPlatformInterfaceWrapper) MyInterfaceAddress() []netip.Addr {
	if addresses := p.tunAddresses.Load(); addresses != nil {
		return *addresses
	}
	return nil
}
func (*boxPlatformInterfaceWrapper) UsePlatformNeighborResolver() bool { return false }
func (*boxPlatformInterfaceWrapper) StartNeighborMonitor(adapter.NeighborUpdateListener) error {
	return errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) CloseNeighborMonitor(adapter.NeighborUpdateListener) error {
	return errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) UsePlatformShell() bool    { return false }
func (*boxPlatformInterfaceWrapper) CheckPlatformShell() error { return errors.ErrUnsupported }
func (*boxPlatformInterfaceWrapper) OpenShellSession(*adapter.PlatformUser, string, []string, string, int32, int32) (adapter.ShellSession, error) {
	return nil, errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) LookupUser(string) (*adapter.PlatformUser, error) {
	return nil, errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) LookupSFTPServer() (string, error) {
	return "", errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) ReadSystemSSHHostKey() ([]byte, error) {
	return nil, errors.ErrUnsupported
}
func (*boxPlatformInterfaceWrapper) TailscaleHostname() string { return "" }
func (*boxPlatformInterfaceWrapper) UsePlatformBridge() bool   { return false }
func (*boxPlatformInterfaceWrapper) CreateBridge(adapter.BridgeOptions) (adapter.BridgeSession, error) {
	return nil, errors.ErrUnsupported
}

type boxPlatformLogWriterWrapper struct{}

var boxPlatformLogWriter sblog.PlatformWriter = &boxPlatformLogWriterWrapper{}

func (*boxPlatformLogWriterWrapper) DisableColors() bool { return true }
func (*boxPlatformLogWriterWrapper) WriteMessage(level uint8, message string) {
	if !strings.HasSuffix(message, "\n") {
		message += "\n"
	}
	neko_log.LogWriter.Write([]byte(message))
}
