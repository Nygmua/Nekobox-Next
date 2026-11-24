// SPDX-License-Identifier: GPL-3.0-or-later
package urltest

import (
	"context"
	"crypto/tls"
	"crypto/x509"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"net/url"
	"strings"
	"time"

	"github.com/sagernet/sing-box/adapter"
	C "github.com/sagernet/sing-box/constant"
	M "github.com/sagernet/sing/common/metadata"
	N "github.com/sagernet/sing/common/network"
)

const (
	DefaultURL       = "http://cp.cloudflare.com/"
	DefaultTimeoutMs = 5000
)

// PickOutbound selects the proxy outbound to test from a sing-box OutboundManager.
// It prefers the default outbound unless it is missing, direct, or block, in which
// case it falls back to the explicit "proxy" outbound when present.
func PickOutbound(manager adapter.OutboundManager) (adapter.Outbound, error) {
	if manager == nil {
		return nil, errors.New("outbound manager is unavailable")
	}
	out := manager.Default()
	if out == nil || out.Type() == C.TypeDirect || out.Type() == C.TypeBlock {
		if proxy, loaded := manager.Outbound("proxy"); loaded && proxy != nil {
			out = proxy
		}
	}
	if out == nil {
		return nil, errors.New("no proxy outbound available")
	}
	return out, nil
}

// Test executes a single HTTP/1.1 GET probe through dialer (or direct net.Dialer if nil)
// and returns the measured latency in milliseconds (minimum 1ms on success).
func Test(dialer N.Dialer, link string, timeoutMs int32, rootCAs *x509.CertPool) (int32, error) {
	link = strings.TrimSpace(link)
	if link == "" {
		link = DefaultURL
	}
	parsed, err := url.Parse(link)
	if err != nil || (parsed.Scheme != "http" && parsed.Scheme != "https") || parsed.Host == "" {
		return 0, fmt.Errorf("invalid url test target %q", link)
	}
	if timeoutMs <= 0 {
		timeoutMs = DefaultTimeoutMs
	}

	ctx, cancel := context.WithTimeout(context.Background(), time.Duration(timeoutMs)*time.Millisecond)
	defer cancel()

	req, err := http.NewRequestWithContext(ctx, http.MethodGet, link, nil)
	if err != nil {
		return 0, err
	}
	req.Header.Set("Connection", "close")

	transport := &http.Transport{
		DisableKeepAlives: true,
		ForceAttemptHTTP2: false,
		TLSNextProto:      make(map[string]func(authority string, c *tls.Conn) http.RoundTripper),
		TLSClientConfig: &tls.Config{
			RootCAs: rootCAs,
		},
	}
	if dialer != nil {
		transport.DialContext = func(ctx context.Context, network, address string) (net.Conn, error) {
			return dialer.DialContext(ctx, network, M.ParseSocksaddr(address))
		}
	}
	defer transport.CloseIdleConnections()

	client := &http.Client{
		Transport: transport,
		CheckRedirect: func(*http.Request, []*http.Request) error {
			return http.ErrUseLastResponse
		},
	}

	start := time.Now()
	resp, err := client.Do(req)
	if err != nil {
		return 0, err
	}
	_, _ = io.CopyN(io.Discard, resp.Body, 1024)
	_ = resp.Body.Close()

	elapsed := time.Since(start).Milliseconds()
	if elapsed < 1 {
		elapsed = 1
	}
	return int32(elapsed), nil
}
