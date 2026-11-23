// SPDX-License-Identifier: GPL-3.0-or-later
package mihomobridge

import (
	"context"
	"encoding/json"
	"fmt"
	"net"
	"sync/atomic"
	"time"

	MC "github.com/metacubex/mihomo/constant"
	"github.com/sagernet/sing-box/adapter"
	"github.com/sagernet/sing-box/adapter/outbound"
	"github.com/sagernet/sing-box/log"
	M "github.com/sagernet/sing/common/metadata"
	N "github.com/sagernet/sing/common/network"
	"github.com/sagernet/sing/service"
)

const RoutingType = "mihomo-routing"

type cacheKey struct{}

func WithRuleCache(ctx context.Context, directory string) context.Context {
	return context.WithValue(ctx, cacheKey{}, directory)
}

func RegisterRouting(registry *outbound.Registry) {
	outbound.Register(registry, RoutingType, newRoutingOutbound)
}

type routingOptions struct {
	Proxy  string `json:"proxy"`
	Direct string `json:"direct"`
}

type routingOutbound struct {
	outbound.Adapter
	ctx          context.Context
	manager      adapter.OutboundManager
	logger       log.ContextLogger
	options      routingOptions
	proxy        adapter.Outbound
	direct       adapter.Outbound
	policy       atomic.Pointer[routingPolicy]
	lastDecision atomic.Pointer[routingDecision]
}

type routingDecision struct {
	Destination string `json:"destination"`
	Rule        string `json:"rule"`
	Direct      bool   `json:"direct"`
	At          int64  `json:"at"`
}

func newRoutingOutbound(ctx context.Context, _ adapter.Router, logger log.ContextLogger, tag string, options routingOptions) (adapter.Outbound, error) {
	if options.Proxy == "" || options.Direct == "" || options.Proxy == options.Direct || options.Proxy == tag || options.Direct == tag {
		return nil, fmt.Errorf("Mihomo routing requires separate proxy and direct outbounds")
	}
	return &routingOutbound{
		Adapter: outbound.NewAdapter(RoutingType, tag, []string{N.NetworkTCP, N.NetworkUDP}, []string{options.Proxy, options.Direct}),
		ctx:     ctx,
		manager: service.FromContext[adapter.OutboundManager](ctx),
		logger:  logger,
		options: options,
	}, nil
}

func (o *routingOutbound) Start(stage adapter.StartStage, scope *adapter.Scope) error {
	switch stage {
	case adapter.StartStateStart:
		o.proxy, _ = o.manager.Outbound(o.options.Proxy)
		o.direct, _ = o.manager.Outbound(o.options.Direct)
		if o.proxy == nil || o.direct == nil {
			return fmt.Errorf("Mihomo routing outbounds are unavailable")
		}
		policy, err := bundledPolicy()
		if err != nil {
			return err
		}
		o.policy.Store(policy)
		if cached, err := readRuleCache(o.cacheFile()); err == nil {
			o.policy.Store(cached)
		}
	case adapter.StartStatePostStart:
		if file := o.cacheFile(); file != "" {
			ctx, cancel := context.WithCancel(o.ctx)
			done := make(chan struct{})
			scope.Add(func() error {
				cancel()
				<-done
				return nil
			})
			go func() {
				defer close(done)
				o.refreshRules(ctx, file)
			}()
		}
	}
	return nil
}

func (o *routingOutbound) outboundFor(inbound *adapter.InboundContext, dest M.Socksaddr, record bool) adapter.Outbound {
	policy := o.policy.Load()
	meta := MC.Metadata{Host: dest.Fqdn, DstIP: dest.Addr.Unmap(), DstPort: dest.Port}
	fakeIP := false
	if inbound != nil {
		if meta.Host == "" {
			meta.Host = inbound.Domain
		}
		fakeIP = inbound.FakeIP
	}
	direct, rule := false, "MATCH"
	if policy != nil {
		direct, rule = policy.match(&meta, fakeIP)
	}
	if record {
		destination := meta.Host
		if destination == "" {
			destination = dest.AddrString()
		}
		last := o.lastDecision.Load()
		if last == nil || last.Destination != destination || last.Rule != rule {
			o.lastDecision.Store(&routingDecision{destination, rule, direct, time.Now().UnixMilli()})
		}
	}
	if direct {
		return o.direct
	}
	return o.proxy
}

func RoutingStatus(manager adapter.OutboundManager) string {
	for _, out := range manager.Outbounds() {
		route, ok := out.(*routingOutbound)
		if !ok {
			continue
		}
		policy := route.policy.Load()
		if policy == nil {
			continue
		}
		var updatedAt int64
		if !policy.updatedAt.IsZero() {
			updatedAt = policy.updatedAt.UnixMilli()
		}
		data, _ := json.Marshal(struct {
			Revision  string           `json:"revision"`
			UpdatedAt int64            `json:"updated_at"`
			Decision  *routingDecision `json:"decision,omitempty"`
		}{policy.revision, updatedAt, route.lastDecision.Load()})
		return string(data)
	}
	return ""
}

func (o *routingOutbound) DialContext(ctx context.Context, network string, destination M.Socksaddr) (net.Conn, error) {
	return o.outboundFor(adapter.ContextFrom(ctx), destination, true).DialContext(ctx, network, destination)
}

func (o *routingOutbound) ListenPacket(ctx context.Context, destination M.Socksaddr) (net.PacketConn, error) {
	return o.outboundFor(adapter.ContextFrom(ctx), destination, true).ListenPacket(ctx, destination)
}

// Count traffic under the selected node or bypass tag when the route uses the
// Mihomo dispatcher. The embedded tracker also handles unmodified flow routes.
func TrackSelectedOutbound(tracker adapter.ConnectionTracker) adapter.ConnectionTracker {
	return routingTracker{tracker}
}

type routingTracker struct{ adapter.ConnectionTracker }

func (t routingTracker) RoutedConnection(ctx context.Context, conn net.Conn, meta adapter.InboundContext, rule adapter.Rule, next adapter.Outbound) net.Conn {
	if route, ok := next.(*routingOutbound); ok {
		next = route.outboundFor(&meta, meta.Destination, false)
	}
	return t.ConnectionTracker.RoutedConnection(ctx, conn, meta, rule, next)
}

func (t routingTracker) RoutedPacketConnection(ctx context.Context, conn N.PacketConn, meta adapter.InboundContext, rule adapter.Rule, next adapter.Outbound) N.PacketConn {
	if route, ok := next.(*routingOutbound); ok {
		next = route.outboundFor(&meta, meta.Destination, false)
	}
	return t.ConnectionTracker.RoutedPacketConnection(ctx, conn, meta, rule, next)
}
