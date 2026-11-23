// SPDX-License-Identifier: GPL-3.0-or-later
package xraybridge

import (
	"encoding/base64"
	"encoding/json"
	"errors"
	"net/url"
	"strings"

	"github.com/xtls/libxray/share"
)

// ParseShareLink returns an empty result for links handled by the existing
// sing-box profiles. Advanced transports are kept in their native Xray form.
func ParseShareLink(link string) (string, error) {
	scheme, _, found := strings.Cut(link, "://")
	if !found {
		return "", nil
	}
	switch scheme {
	case "vless", "vmess", "trojan", "ss", "socks", "hy2", "hysteria2":
	default:
		return "", nil
	}
	if !wantsXray(scheme, link) {
		return "", nil
	}
	data, err := share.ConvertShareLinksToXrayJson(link, "")
	if err != nil {
		return "", err
	}
	var document struct {
		Outbounds []json.RawMessage `json:"outbounds"`
	}
	if err := json.Unmarshal(data, &document); err != nil || len(document.Outbounds) != 1 {
		return "", errors.New("expected one Xray outbound")
	}
	return WrapOutbound(string(document.Outbounds[0]))
}

func wantsXray(scheme, link string) bool {
	withoutFragment, _, _ := strings.Cut(link, "#")
	_, rawQuery, _ := strings.Cut(withoutFragment, "?")
	query, _ := url.ParseQuery(rawQuery)
	if strings.EqualFold(query.Get("core"), "xray") {
		return true
	}
	transport := query.Get("type")
	if transport == "" && scheme == "vmess" && !strings.Contains(withoutFragment, "@") {
		transport = vmessQRCodeTransport(strings.TrimPrefix(withoutFragment, "vmess://"))
	}
	switch strings.ToLower(transport) {
	case "xhttp", "splithttp", "kcp", "mkcp":
		return true
	}
	if scheme == "vless" {
		encryption := query.Get("encryption")
		if encryption != "" && !strings.EqualFold(encryption, "none") {
			return true
		}
	}
	for _, field := range []string{"pqv", "spx", "finalmask", "pcs", "vcn"} {
		if query.Get(field) != "" {
			return true
		}
	}
	return false
}

func vmessQRCodeTransport(encoded string) string {
	encoded = strings.NewReplacer("-", "+", "_", "/").Replace(strings.TrimRight(encoded, "="))
	decoded, err := base64.RawStdEncoding.DecodeString(encoded)
	if err != nil {
		return ""
	}
	var node struct {
		Network string `json:"net"`
	}
	if json.Unmarshal(decoded, &node) != nil {
		return ""
	}
	return node.Network
}

func WrapOutbound(raw string) (string, error) {
	var outbound struct {
		Protocol string `json:"protocol"`
	}
	if err := json.Unmarshal([]byte(raw), &outbound); err != nil || !supportsProtocol(outbound.Protocol) {
		return "", errors.New("unsupported Xray outbound")
	}
	data, err := json.Marshal(struct {
		Type     string          `json:"type"`
		Outbound json.RawMessage `json:"outbound"`
	}{Type: Type, Outbound: json.RawMessage(raw)})
	return string(data), err
}

func ShareLink(config, name string) (string, error) {
	var wrapper struct {
		Outbound map[string]json.RawMessage `json:"outbound"`
	}
	if err := json.Unmarshal([]byte(config), &wrapper); err != nil || wrapper.Outbound == nil {
		return "", errors.New("invalid Xray outbound")
	}
	if name != "" {
		wrapper.Outbound["tag"], _ = json.Marshal(name)
	}
	data, err := json.Marshal(map[string]any{"outbounds": []any{wrapper.Outbound}})
	if err != nil {
		return "", err
	}
	link, err := share.ConvertXrayJsonToShareLinks(data)
	if err != nil {
		return "", err
	}
	parsed, err := url.Parse(strings.TrimSpace(link))
	if err != nil {
		// Hysteria port hopping uses a range in the authority.
		base, fragment, hasFragment := strings.Cut(strings.TrimSpace(link), "#")
		separator := "?"
		if strings.Contains(base, "?") {
			separator = "&"
		}
		if hasFragment {
			fragment = "#" + fragment
		}
		return base + separator + "core=xray" + fragment, nil
	}
	query := parsed.Query()
	query.Set("core", "xray")
	parsed.RawQuery = query.Encode()
	return parsed.String(), nil
}
