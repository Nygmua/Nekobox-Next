package mihomobridge

import (
	"bytes"
	"context"
	"encoding/json"
	"fmt"
	"net"
	"net/http"
	"net/http/httptest"
	"net/netip"
	"os"
	"path/filepath"
	"strings"
	"sync/atomic"
	"testing"
	"time"

	MC "github.com/metacubex/mihomo/constant"
	box "github.com/sagernet/sing-box"
	"github.com/sagernet/sing-box/include"
	"github.com/sagernet/sing-box/option"
	SJSON "github.com/sagernet/sing/common/json"
	M "github.com/sagernet/sing/common/metadata"
)

func TestBundledMihomoRoutingPolicy(t *testing.T) {
	policy, err := bundledPolicy()
	if err != nil {
		t.Fatal(err)
	}
	for _, tc := range []struct {
		host, ip     string
		fake, direct bool
	}{
		{host: "WWW.BAIDU.COM.", direct: true},
		{host: "github.com", ip: "114.114.114.114"},
		{host: "local-placeholder.invalid", direct: true},
		{host: "neko-routing-fixture-37ff1e4d.com"},
		{ip: "114.114.114.114", direct: true},
		{ip: "8.8.8.8"},
		{ip: "192.168.1.2", direct: true},
		{ip: "fc00::1", fake: true},
		{host: "baidu.com", ip: "198.18.0.1", fake: true, direct: true},
	} {
		ip, _ := netip.ParseAddr(tc.ip)
		if got, _ := policy.match(&MC.Metadata{Host: tc.host, DstIP: ip}, tc.fake); got != tc.direct {
			t.Errorf("%s / %s: direct = %v, want %v", tc.host, tc.ip, got, tc.direct)
		}
	}
}

func TestMihomoRuleRefreshKeepsLastValidCache(t *testing.T) {
	bundledRevision, err := bundledRules.ReadFile("rules/revision.txt")
	if err != nil {
		t.Fatal(err)
	}
	revision := strings.TrimSpace(string(bundledRevision))
	var invalid atomic.Bool
	var ruleRequests atomic.Int32
	server := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, req *http.Request) {
		current := revision
		if invalid.Load() {
			current = strings.Repeat("0", 40)
		}
		if req.URL.Path == "/ref" {
			fmt.Fprintf(w, `{"sha":"%s"}`, current)
			return
		}
		for _, rule := range ruleFiles {
			if req.URL.Path != "/"+current+"/"+rule.source {
				continue
			}
			ruleRequests.Add(1)
			if invalid.Load() && rule.name == "cn-ip.mrs" {
				fmt.Fprint(w, "invalid MRS")
				return
			}
			data, err := bundledRules.ReadFile("rules/" + rule.name)
			if err != nil {
				http.Error(w, err.Error(), http.StatusInternalServerError)
				return
			}
			w.Write(data)
			return
		}
		http.NotFound(w, req)
	}))
	defer server.Close()
	path := filepath.Join(t.TempDir(), "mihomo.json")
	refresh := func(current string) (*routingPolicy, error) {
		return updateRuleCache(context.Background(), server.Client(), path, server.URL+"/ref", server.URL+"/", current)
	}
	if _, err := refresh(""); err != nil {
		t.Fatal(err)
	}
	if policy, err := refresh(revision); err != nil || policy != nil || ruleRequests.Load() != int32(len(ruleFiles)) {
		t.Fatalf("unchanged revision downloaded rule files again: policy=%v, requests=%d, err=%v", policy, ruleRequests.Load(), err)
	}
	original, err := os.ReadFile(path)
	if err != nil {
		t.Fatal(err)
	}
	invalid.Store(true)
	if _, err := refresh(revision); err == nil {
		t.Fatal("invalid update was accepted")
	}
	after, err := os.ReadFile(path)
	if err != nil || !bytes.Equal(after, original) {
		t.Fatalf("last good cache was lost: %v", err)
	}
	if cached, err := readRuleCache(path); err != nil {
		t.Fatal(err)
	} else if cached.revision != revision || cached.updatedAt.IsZero() {
		t.Fatal("the cache did not retain its rule identity and update time")
	}
}

func TestMihomoRoutingOutbound(t *testing.T) {
	registry := include.OutboundRegistry()
	RegisterRouting(registry)
	ctx := box.Context(context.Background(), include.InboundRegistry(), registry, include.EndpointRegistry(),
		include.DNSTransportRegistry(), include.ServiceRegistry(), include.CertificateProviderRegistry())
	config := `{"log":{"disabled":true},"outbounds":[{"type":"direct","tag":"direct"},{"type":"block","tag":"proxy"},
		{"type":"mihomo-routing","tag":"meta-auto","proxy":"proxy","direct":"direct"}],"route":{"final":"meta-auto"}}`
	options, err := SJSON.UnmarshalExtendedContext[option.Options](ctx, []byte(config))
	if err != nil {
		t.Fatal(err)
	}
	instance, err := box.New(box.Options{Context: ctx, Options: options})
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { instance.Close() })
	if err := instance.Start(); err != nil {
		t.Fatal(err)
	}
	dialer := instance.Outbound().Default()
	loopback := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, _ *http.Request) {
		fmt.Fprint(w, "direct")
	}))
	defer loopback.Close()
	testCtx, cancel := context.WithTimeout(ctx, 5*time.Second)
	defer cancel()
	address := M.ParseSocksaddr(strings.TrimPrefix(loopback.URL, "http://"))
	conn, err := dialer.DialContext(testCtx, "tcp", address)
	if err != nil {
		t.Fatal(err)
	}
	conn.Close()
	if foreign, err := dialer.DialContext(testCtx, "tcp", M.ParseSocksaddr("github.com:443")); err == nil {
		foreign.Close()
		t.Fatal("foreign domain did not use the block fixture as proxy")
	}
	var status struct {
		Revision string
		Decision routingDecision
	}
	if err := json.Unmarshal([]byte(RoutingStatus(instance.Outbound())), &status); err != nil {
		t.Fatal(err)
	}
	if status.Revision == "" || status.Decision.Destination != "github.com" ||
		status.Decision.Rule != "GEOSITE,geolocation-!cn" || status.Decision.Direct {
		t.Fatalf("unexpected routing status: %+v", status)
	}
	echo, err := net.ListenPacket("udp4", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	defer echo.Close()
	go func() {
		var payload [32]byte
		if n, peer, err := echo.ReadFrom(payload[:]); err == nil {
			echo.WriteTo(payload[:n], peer)
		}
	}()
	target := M.ParseSocksaddr(echo.LocalAddr().String())
	packets, err := dialer.ListenPacket(testCtx, target)
	if err != nil {
		t.Fatal(err)
	}
	defer packets.Close()
	if err := packets.SetReadDeadline(time.Now().Add(5 * time.Second)); err != nil {
		t.Fatal(err)
	}
	if _, err := packets.WriteTo([]byte("meta"), target.UDPAddr()); err != nil {
		t.Fatal(err)
	}
	var payload [32]byte
	n, _, err := packets.ReadFrom(payload[:])
	if err != nil || string(payload[:n]) != "meta" {
		t.Fatalf("UDP reply through the direct route: %q, %v", payload[:n], err)
	}
}
