// SPDX-License-Identifier: GPL-3.0-or-later
package boxconfig

import (
	"fmt"
	"net/netip"
	"net/url"
	"strconv"
	"strings"
)

func upgradeDNS(dns object) error {
	delete(dns, "independent_cache")
	fakeIP := child(dns, "fakeip")
	delete(dns, "fakeip")
	var servers []any
	rcodes := make(map[string]string)
	strategies := make(map[string]string)
	for _, item := range array(dns["servers"]) {
		server, ok := item.(object)
		if !ok || server["type"] != nil {
			servers = append(servers, item)
			continue
		}
		address, _ := server["address"].(string)
		tag, _ := server["tag"].(string)
		strategy, _ := server["strategy"].(string)
		if strategy != "" {
			strategies[tag] = strategy
		}
		if rcode, found := strings.CutPrefix(address, "rcode://"); found {
			code, known := map[string]string{
				"success": "NOERROR", "format_error": "FORMERR", "server_failure": "SERVFAIL",
				"name_error": "NXDOMAIN", "not_implemented": "NOTIMP", "refused": "REFUSED",
			}[rcode]
			if !known {
				return fmt.Errorf("unknown legacy DNS response %q", rcode)
			}
			rcodes[tag] = code
			continue
		}
		if err := upgradeDNSServer(server, address, fakeIP); err != nil {
			return fmt.Errorf("DNS server %q: %w", tag, err)
		}
		servers = append(servers, server)
	}
	if dns["servers"] != nil {
		dns["servers"] = servers
	}
	if dns["rules"] != nil {
		dns["rules"] = upgradeDNSRules(array(dns["rules"]), rcodes, strategies)
	}
	if final, _ := dns["final"].(string); final != "" {
		if _, oldRcode := rcodes[final]; oldRcode {
			return fmt.Errorf("legacy DNS response %q must be used in a DNS rule", final)
		}
		if strategy := strategies[final]; strategy != "" && dns["strategy"] == nil {
			dns["strategy"] = strategy
		}
	}
	return nil
}

func upgradeDNSServer(server object, address string, fakeIP object) error {
	resolver, _ := server["address_resolver"].(string)
	resolveStrategy, _ := server["address_strategy"].(string)
	for _, key := range []string{"address", "address_resolver", "address_strategy", "address_fallback_delay", "strategy", "client_subnet"} {
		delete(server, key)
	}
	if address == "local" || address == "fakeip" {
		server["type"] = address
		delete(server, "detour")
		if address == "fakeip" {
			for _, key := range []string{"inet4_range", "inet6_range"} {
				if value := fakeIP[key]; value != nil {
					server[key] = value
				}
			}
		}
		return nil
	}
	if !strings.Contains(address, "://") {
		if ip, err := netip.ParseAddr(address); err == nil && ip.Is6() {
			address = "[" + address + "]"
		}
		address = "udp://" + address
	}
	parsed, err := url.Parse(address)
	if err != nil || parsed.Hostname() == "" {
		return fmt.Errorf("invalid legacy DNS address")
	}
	dnsType := parsed.Scheme
	if dnsType == "https+h3" {
		dnsType = "h3"
	}
	switch dnsType {
	case "udp", "tcp", "tls", "quic", "https", "h3":
		server["type"] = dnsType
	default:
		return fmt.Errorf("unsupported legacy DNS scheme %q", dnsType)
	}
	server["server"] = parsed.Hostname()
	if parsed.Port() != "" {
		port, err := strconv.ParseUint(parsed.Port(), 10, 16)
		if err != nil || port == 0 {
			return fmt.Errorf("invalid DNS port")
		}
		server["server_port"] = port
	}
	if (dnsType == "https" || dnsType == "h3") && parsed.RequestURI() != "/" {
		server["path"] = parsed.RequestURI()
	}
	if _, err := netip.ParseAddr(parsed.Hostname()); err != nil && resolver != "" {
		domainResolver := object{"server": resolver}
		if resolveStrategy != "" {
			domainResolver["strategy"] = resolveStrategy
		}
		server["domain_resolver"] = domainResolver
	}
	if server["detour"] == "direct" || server["detour"] == "bypass" {
		delete(server, "detour")
	}
	return nil
}

func upgradeDNSRules(rules []any, rcodes, strategies map[string]string) []any {
	var updated []any
	for _, item := range rules {
		rule, ok := item.(object)
		if !ok {
			updated = append(updated, item)
			continue
		}
		outbounds := stringsArray(rule["outbound"])
		if len(rule) == 2 && len(outbounds) == 1 && outbounds[0] == "any" && rule["server"] == "dns-direct" {
			// The direct bootstrap DNS server is now configured via domain_resolver.
			continue
		}
		if rule["rules"] != nil {
			rule["rules"] = upgradeDNSRules(array(rule["rules"]), rcodes, strategies)
		}
		server, _ := rule["server"].(string)
		if rcode, exists := rcodes[server]; exists {
			rule["action"] = "predefined"
			rule["rcode"] = rcode
			for _, key := range []string{"server", "disable_cache", "strategy", "rewrite_ttl", "client_subnet"} {
				delete(rule, key)
			}
		} else if strategy := strategies[server]; strategy != "" && rule["strategy"] == nil && server != "dns-fake" {
			rule["strategy"] = strategy
		}
		updated = append(updated, rule)
	}
	return updated
}

func serverExists(dns object, tag string) bool {
	for _, item := range array(dns["servers"]) {
		if server, ok := item.(object); ok && server["tag"] == tag {
			return true
		}
	}
	return false
}
