package libcore

import (
	"context"
	"libcore/internal/hysteriapin"
	"libcore/internal/mihomobridge"
	"libcore/internal/xraybridge"
	"log"

	box "github.com/sagernet/sing-box"
	"github.com/sagernet/sing-box/adapter"
	C "github.com/sagernet/sing-box/constant"
	"github.com/sagernet/sing-box/dns"
	"github.com/sagernet/sing-box/include"
	sblog "github.com/sagernet/sing-box/log"
	"github.com/sagernet/sing-box/option"
)

func init() {
	mihomobridge.Install(boxPlatformInterfaceInstance.AutoDetectInterfaceControl)
	if err := xraybridge.Install(boxPlatformInterfaceInstance.AutoDetectInterfaceControl); err != nil {
		log.Printf("initialize Xray socket protection: %v", err)
	}
}

func boxContext(ctx context.Context, localTransport LocalDNSTransport) context.Context {
	outbounds := include.OutboundRegistry()
	hysteriapin.Register(outbounds)
	xraybridge.Register(outbounds)
	mihomobridge.Register(outbounds)
	mihomobridge.RegisterRouting(outbounds)
	ctx = mihomobridge.WithRuleCache(ctx, internalAssetsPath)
	dnsTransports := include.DNSTransportRegistry()
	mihomobridge.RegisterDNS(dnsTransports)
	if localTransport != nil {
		dns.RegisterTransport(dnsTransports, C.DNSTypeLocal, func(ctx context.Context, logger sblog.ContextLogger, tag string, options option.LocalDNSServerOptions) (adapter.DNSTransport, error) {
			return newPlatformTransport(localTransport, tag, options), nil
		})
	}
	return box.Context(ctx, include.InboundRegistry(), outbounds, include.EndpointRegistry(),
		dnsTransports, include.ServiceRegistry(), include.CertificateProviderRegistry())
}
