// SPDX-License-Identifier: GPL-3.0-or-later
package mihomobridge

import (
	"context"
	"errors"
	"net"
	"net/netip"
	"testing"

	C "github.com/metacubex/mihomo/constant"
	"github.com/sagernet/sing-box/adapter"
	SBC "github.com/sagernet/sing-box/constant"
	"github.com/sagernet/sing/common/buf"
	"github.com/sagernet/sing/common/bufio"
	M "github.com/sagernet/sing/common/metadata"
)

type capturePacketConn struct {
	C.PacketConn
	destination net.Addr
	payload     string
}

func (c *capturePacketConn) WriteTo(p []byte, addr net.Addr) (int, error) {
	c.destination = addr
	c.payload = string(p)
	return len(p), nil
}
func (c *capturePacketConn) ReadFrom(p []byte) (int, net.Addr, error) {
	return copy(p, c.payload), c.destination, nil
}
func TestPacketWrapperPreservesDestination(t *testing.T) {
	for _, address := range []string{"example.org:443", "192.0.2.1:443", "[2001:db8::1]:443"} {
		t.Run(address, func(t *testing.T) {
			raw := &capturePacketConn{}
			pc := bufio.NewPacketConn(&mihomoPacketConn{PacketConn: raw})
			destination := M.ParseSocksaddr(address)
			if err := pc.WritePacket(buf.As([]byte("test")), destination); err != nil {
				t.Fatal(err)
			}
			if raw.destination.String() != address || raw.payload != "test" {
				t.Fatalf("destination=%v payload=%q", raw.destination, raw.payload)
			}
			b := buf.NewPacket()
			defer b.Release()
			got, err := pc.ReadPacket(b)
			if err != nil || got != destination || string(b.Bytes()) != "test" {
				t.Fatalf("read %v %q: %v", got, b.Bytes(), err)
			}
		})
	}
}
func TestPacketRejectsMissingDestination(t *testing.T) {
	pc := &mihomoPacketConn{PacketConn: &capturePacketConn{}}
	for _, destination := range []net.Addr{nil, &net.UDPAddr{Port: 443}, M.Socksaddr{Port: 443}} {
		if _, err := pc.WriteTo([]byte("test"), destination); err == nil {
			t.Fatalf("accepted %v", destination)
		}
	}
}

type failingDNSRouter struct {
	adapter.DNSRouter
	result []netip.Addr
	err    error
	calls  int
}

func (r *failingDNSRouter) Lookup(_ context.Context, _ string, _ adapter.DNSQueryOptions) ([]netip.Addr, error) {
	r.calls++
	return r.result, r.err
}
func TestResolverPreservesRouterFailure(t *testing.T) {
	denied := errors.New("query denied")
	for _, wantErr := range []error{denied, context.DeadlineExceeded, nil} {
		router := &failingDNSRouter{err: wantErr}
		ctx := withDNSRouter(context.Background(), router)
		// localhost would succeed through the system resolver, hiding rejection or an empty result.
		got, err := (&singBoxResolver{}).lookup(ctx, "localhost", SBC.DomainStrategyAsIS, "ip")
		if !errors.Is(err, wantErr) || len(got) != 0 || router.calls != 1 {
			t.Fatalf("got=%v err=%v calls=%d want=%v", got, err, router.calls, wantErr)
		}
	}
}
