// SPDX-License-Identifier: GPL-3.0-or-later
package mihomobridge

import (
	"context"
	"fmt"
	"strings"

	mDNS "github.com/miekg/dns"
	"github.com/sagernet/sing-box/adapter"
	"github.com/sagernet/sing-box/dns"
	"github.com/sagernet/sing-box/log"
	"github.com/sagernet/sing/service"
)

const DNSType = "mihomo-dns"

func RegisterDNS(registry *dns.TransportRegistry) {
	dns.RegisterTransport(registry, DNSType, newDNSTransport)
}

type dnsOptions struct {
	Direct  string `json:"direct"`
	Remote  string `json:"remote"`
	Routing string `json:"routing"`
}

type routingDNSTransport struct {
	dns.TransportAdapter
	ctx       context.Context
	manager   adapter.DNSTransportManager
	outbounds adapter.OutboundManager
	options   dnsOptions
	direct    adapter.DNSTransport
	remote    adapter.DNSTransport
}

func newDNSTransport(ctx context.Context, _ log.ContextLogger, tag string, options dnsOptions) (adapter.DNSTransport, error) {
	if options.Direct == "" || options.Remote == "" || options.Direct == options.Remote ||
		options.Direct == tag || options.Remote == tag {
		return nil, fmt.Errorf("Mihomo DNS requires separate direct and remote transports")
	}
	return &routingDNSTransport{
		TransportAdapter: dns.NewTransportAdapter(DNSType, tag, []string{options.Direct, options.Remote}),
		ctx:              ctx,
		manager:          service.FromContext[adapter.DNSTransportManager](ctx),
		outbounds:        service.FromContext[adapter.OutboundManager](ctx),
		options:          options,
	}, nil
}

func (t *routingDNSTransport) Start(stage adapter.StartStage, _ *adapter.Scope) error {
	if stage != adapter.StartStateStart {
		return nil
	}
	t.direct, _ = t.manager.Transport(t.options.Direct)
	t.remote, _ = t.manager.Transport(t.options.Remote)
	if t.direct == nil || t.remote == nil {
		return fmt.Errorf("Mihomo DNS transports are unavailable")
	}
	return nil
}

func (t *routingDNSTransport) Close() error {
	return nil
}

func (t *routingDNSTransport) Reset() {}

func (t *routingDNSTransport) currentPolicy() *routingPolicy {
	if t.outbounds != nil && t.options.Routing != "" {
		if out, loaded := t.outbounds.Outbound(t.options.Routing); loaded {
			if route, ok := out.(*routingOutbound); ok {
				if policy := route.policy.Load(); policy != nil {
					return policy
				}
			}
		}
	}
	policy, _ := bundledPolicy()
	return policy
}

func (t *routingDNSTransport) selectTransport(message *mDNS.Msg) adapter.DNSTransport {
	if message != nil && len(message.Question) > 0 {
		host := strings.ToLower(strings.TrimSuffix(message.Question[0].Name, "."))
		if policy := t.currentPolicy(); policy != nil {
			if direct, matched, _ := policy.matchDomain(host); matched && direct {
				return t.direct
			}
		}
	}
	return t.remote
}

func (t *routingDNSTransport) Exchange(ctx context.Context, message *mDNS.Msg) (*mDNS.Msg, error) {
	return t.selectTransport(message).Exchange(ctx, message)
}

func (t *routingDNSTransport) ExchangeAsync(ctx context.Context, message *mDNS.Msg, callback func(*mDNS.Msg, error)) {
	t.selectTransport(message).ExchangeAsync(ctx, message, callback)
}
