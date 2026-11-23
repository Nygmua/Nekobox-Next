// SPDX-License-Identifier: GPL-3.0-or-later
package boxconfig

import (
	"context"
	"encoding/json"
	"errors"
	"fmt"
	"os"
	"path/filepath"
	"strings"

	SJSON "github.com/sagernet/sing/common/json"
)

type object = map[string]any

// Normalize upgrades the fields emitted by older versions of NekoBox before
// sing-box parses the configuration. Current-format fields pass through.
func Normalize(content, assetsDir string) (string, error) {
	config, err := SJSON.UnmarshalExtendedContext[object](context.Background(), []byte(content))
	if err != nil {
		return "", fmt.Errorf("decode config: %w", err)
	}
	if config == nil {
		return "", errors.New("expected a sing-box configuration object")
	}
	dns := child(config, "dns")
	if err := upgradeDNS(dns); err != nil {
		return "", err
	}

	route := child(config, "route")
	if route == nil {
		route = object{}
	}
	upgradeInbounds(config, route)
	upgradeOutbounds(config, route)
	if serverExists(dns, "dns-direct") {
		if _, exists := route["default_domain_resolver"]; !exists {
			route["default_domain_resolver"] = "dns-direct"
		}
	}
	if err := upgradeRuleSets(route, assetsDir); err != nil {
		return "", err
	}
	if len(route) > 0 {
		config["route"] = route
	}
	encoded, err := json.Marshal(config)
	return string(encoded), err
}

func upgradeInbounds(config, route object) {
	var rules []any
	for _, item := range array(config["inbounds"]) {
		inbound, ok := item.(object)
		if !ok {
			continue
		}
		tag, _ := inbound["tag"].(string)
		if sniff, _ := inbound["sniff"].(bool); sniff && tag != "" {
			rule := object{"inbound": tag, "action": "sniff"}
			move(inbound, "sniff_timeout", rule, "timeout")
			rules = append(rules, rule)
		}
		if strategy, _ := inbound["domain_strategy"].(string); strategy != "" && tag != "" {
			rules = append(rules, object{"inbound": tag, "action": "resolve", "strategy": strategy})
		}
		for _, key := range []string{"sniff", "sniff_timeout", "sniff_override_destination", "domain_strategy"} {
			delete(inbound, key)
		}
		if inbound["type"] != "tun" {
			continue
		}
		for _, field := range []string{"address", "route_address", "route_exclude_address"} {
			for _, family := range []string{"inet4_", "inet6_"} {
				if old := stringsArray(inbound[family+field]); len(old) != 0 {
					inbound[field] = append(stringsArray(inbound[field]), old...)
				}
				delete(inbound, family+field)
			}
		}
		if independent, _ := inbound["endpoint_independent_nat"].(bool); independent && inbound["udp_mapping"] == nil {
			inbound["udp_mapping"] = "endpoint_independent"
		}
		delete(inbound, "endpoint_independent_nat")
		delete(inbound, "gso")
	}
	if len(rules) != 0 {
		route["rules"] = append(rules, array(route["rules"])...)
	}
}

func upgradeOutbounds(config, route object) {
	original := array(config["outbounds"])
	var outbounds []any
	endpoints := array(config["endpoints"])
	for i, item := range original {
		out, ok := item.(object)
		if !ok {
			outbounds = append(outbounds, item)
			continue
		}
		if out["domain_strategy"] == "" {
			delete(out, "domain_strategy")
		}
		if out["type"] != "wireguard" {
			outbounds = append(outbounds, out)
			continue
		}
		upgradeWireGuard(out)
		if i == 0 && route["final"] == nil {
			tag, _ := out["tag"].(string)
			if tag == "" {
				tag = "wireguard-0"
				out["tag"] = tag
			}
			route["final"] = tag
		}
		endpoints = append(endpoints, out)
	}
	if len(original) != 0 {
		config["outbounds"] = outbounds
	}
	if len(endpoints) != 0 {
		config["endpoints"] = endpoints
	}
}

func upgradeWireGuard(out object) {
	move(out, "local_address", out, "address")
	move(out, "interface_name", out, "name")
	move(out, "system_interface", out, "system")
	delete(out, "gso")
	delete(out, "network")

	peers := array(out["peers"])
	if len(peers) == 0 {
		peer := object{}
		for old, field := range map[string]string{
			"server": "address", "server_port": "port", "peer_public_key": "public_key",
			"pre_shared_key": "pre_shared_key", "reserved": "reserved",
		} {
			move(out, old, peer, field)
		}
		peers = []any{peer}
	}
	for _, item := range peers {
		peer, ok := item.(object)
		if !ok {
			continue
		}
		move(peer, "server", peer, "address")
		move(peer, "server_port", peer, "port")
		move(peer, "peer_public_key", peer, "public_key")
		if peer["allowed_ips"] == nil {
			peer["allowed_ips"] = []string{"0.0.0.0/0", "::/0"}
		}
	}
	out["peers"] = peers
}

func upgradeRuleSets(route object, assetsDir string) error {
	for _, item := range array(route["rule_set"]) {
		set, ok := item.(object)
		if !ok || set["type"] != "local" {
			continue
		}
		path, _ := set["path"].(string)
		kind, code, hasCode := strings.Cut(path, ":")
		if hasCode && (kind == "geoip" || kind == "geosite") {
			rules, err := legacyGeoRules(assetsDir, kind, strings.ToLower(code))
			if err != nil {
				return fmt.Errorf("load %s: %w", path, err)
			}
			set["type"] = "inline"
			set["rules"] = []object{rules}
			delete(set, "path")
			delete(set, "format")
		} else if path != "" && !filepath.IsAbs(path) && assetsDir != "" {
			candidate := filepath.Join(assetsDir, path)
			if info, err := os.Stat(candidate); err == nil && !info.IsDir() {
				set["path"] = candidate
			}
		}
	}
	return nil
}

func child(parent object, key string) object {
	child, _ := parent[key].(object)
	return child
}

func array(value any) []any {
	values, _ := value.([]any)
	return values
}

func stringsArray(value any) []any {
	if str, ok := value.(string); ok {
		return []any{str}
	}
	return array(value)
}

func move(from object, key string, to object, newKey string) {
	value, exists := from[key]
	if exists {
		delete(from, key)
		if _, exists := to[newKey]; !exists {
			to[newKey] = value
		}
	}
}
