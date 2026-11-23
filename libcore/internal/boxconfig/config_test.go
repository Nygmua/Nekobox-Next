// SPDX-License-Identifier: GPL-3.0-or-later
package boxconfig

import (
	"context"
	"os"
	"path/filepath"
	"testing"

	"github.com/sagernet/sing-box/include"
	"github.com/sagernet/sing-box/option"
	SJSON "github.com/sagernet/sing/common/json"
)

func TestLegacyAndroidConfig(t *testing.T) {
	assets := t.TempDir()
	// GeoSite v0 with one code "test" and the domain suffix "example.test".
	database := append([]byte{0, 1, 4, 't', 'e', 's', 't', 0, 1, 1, 12}, []byte("example.test")...)
	if err := os.WriteFile(filepath.Join(assets, "geosite.db"), database, 0600); err != nil {
		t.Fatal(err)
	}
	const legacy = `{
		"dns": {
			"independent_cache": true,
			"fakeip": {"enabled": true, "inet4_range": "198.18.0.0/15", "inet6_range": "fc00::/18"},
			"servers": [
				{"address": "rcode://success", "tag": "dns-block"},
				{"address": "local", "tag": "dns-local", "detour": "direct"},
				{"address": "223.5.5.5", "tag": "dns-direct", "detour": "direct"},
				{"address": "https://resolver.example/dns-query", "tag": "dns-remote",
				 "detour": "proxy", "address_resolver": "dns-direct"},
				{"address": "fakeip", "tag": "dns-fake", "strategy": "ipv4_only"}
			],
			"rules": [
				{"outbound": ["any"], "server": "dns-direct"},
				{"domain": ["blocked.example"], "server": "dns-block", "disable_cache": true},
				{"inbound": ["tun-in"], "server": "dns-fake", "disable_cache": true}
			],
			"final": "dns-remote"
		},
		"inbounds": [
			{"type": "tun", "tag": "tun-in", "inet4_address": ["172.19.0.1/28"],
			 "endpoint_independent_nat": true, "sniff": true, "sniff_override_destination": true,
			 "domain_strategy": "prefer_ipv4"}
		],
		"outbounds": [
			{"type": "wireguard", "tag": "proxy", "server": "127.0.0.1", "server_port": 51820,
			 "local_address": ["172.16.0.2/32"], "private_key": "test", "peer_public_key": "test"},
			{"type": "direct", "tag": "direct"}
		],
		"route": {
			"rules": [{"rule_set": ["geosite:test"], "outbound": "direct"}],
			"rule_set": [{"type": "local", "tag": "geosite:test", "path": "geosite:test", "format": "binary"}]
		}
	}`
	config, err := Normalize(legacy, assets)
	if err != nil {
		t.Fatal(err)
	}
	ctx := include.Context(context.Background())
	options, err := SJSON.UnmarshalExtendedContext[option.Options](ctx, []byte(config))
	if err != nil {
		t.Fatal(err)
	}
	if len(options.Endpoints) != 1 || options.Route.Final != "proxy" || len(options.Route.Rules) != 3 {
		t.Fatal("legacy TUN, route or WireGuard settings were lost")
	}
	if len(options.DNS.Servers) != 4 || len(options.DNS.Rules) != 2 {
		t.Fatal("legacy DNS settings were lost")
	}
	if len(options.Route.RuleSet[0].InlineOptions.Rules) != 1 {
		t.Fatal("legacy GeoSite rules were lost")
	}
}
