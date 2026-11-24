// SPDX-License-Identifier: GPL-3.0-or-later
package mihomobridge

import (
	"bytes"
	"context"
	"embed"
	"encoding/binary"
	"encoding/hex"
	"encoding/json"
	"fmt"
	"io"
	"net"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"sync"
	"time"

	"github.com/klauspost/compress/zstd"
	MC "github.com/metacubex/mihomo/constant"
	P "github.com/metacubex/mihomo/constant/provider"
	"github.com/metacubex/mihomo/rules/provider"
	M "github.com/sagernet/sing/common/metadata"
)

const (
	ruleSource        = "MetaCubeX/meta-rules-dat"
	ruleRepository    = "https://api.github.com/repos/" + ruleSource + "/commits/meta"
	rawRuleBase       = "https://raw.githubusercontent.com/" + ruleSource + "/"
	ruleCacheName     = "mihomo-routing-rules.json"
	maxRuleBytes      = 2 << 20
	maxCacheBytes     = 12 << 20
	updateInterval    = 24 * time.Hour
	retryInterval     = time.Hour
	rateLimitInterval = 6 * time.Hour
	initialCheckDelay = 15 * time.Second
)

//go:embed rules/*.mrs rules/revision.txt
var bundledRules embed.FS

var ruleFiles = [...]struct {
	name     string
	source   string
	behavior P.RuleBehavior
}{
	{"private-domain.mrs", "geo/geosite/private.mrs", P.Domain},
	{"outside-cn.mrs", "geo/geosite/geolocation-!cn.mrs", P.Domain},
	{"cn-domain.mrs", "geo/geosite/cn.mrs", P.Domain},
	{"cn-ip.mrs", "geo/geoip/cn.mrs", P.IPCIDR},
}

type ruleMatcher interface {
	Match(*MC.Metadata, MC.RuleMatchHelper) bool
	FromMrs(io.Reader, int) error
}

type routingPolicy struct {
	privateDomain ruleMatcher
	outsideChina  ruleMatcher
	chinaDomain   ruleMatcher
	chinaIP       ruleMatcher
	revision      string
	updatedAt     time.Time
	checkedAt     time.Time
}

func (p *routingPolicy) matchDomain(host string) (direct bool, matched bool, rule string) {
	if host == "" {
		return false, false, ""
	}
	meta := MC.Metadata{Host: strings.ToLower(strings.TrimSuffix(host, "."))}
	var helper MC.RuleMatchHelper
	switch {
	case p.privateDomain.Match(&meta, helper):
		return true, true, "GEOSITE,private"
	case p.outsideChina.Match(&meta, helper):
		return false, true, "GEOSITE,geolocation-!cn"
	case p.chinaDomain.Match(&meta, helper):
		return true, true, "GEOSITE,cn"
	default:
		return false, false, ""
	}
}

func (p *routingPolicy) match(meta *MC.Metadata, fakeIP bool) (bool, string) {
	ip := meta.DstIP
	if !fakeIP && (ip.IsPrivate() || ip.IsLoopback() || ip.IsLinkLocalUnicast()) {
		return true, "PRIVATE-IP"
	}
	if direct, matched, rule := p.matchDomain(meta.Host); matched {
		return direct, rule
	}
	var helper MC.RuleMatchHelper
	if !fakeIP && ip.IsValid() && p.chinaIP.Match(meta, helper) {
		return true, "GEOIP,cn"
	}
	return false, "MATCH"
}

// Read the MRS envelope and use Mihomo's strategies for the actual rule data.
func readMRS(data []byte, behavior P.RuleBehavior) (ruleMatcher, error) {
	if len(data) == 0 || len(data) > maxRuleBytes {
		return nil, fmt.Errorf("invalid MRS size")
	}
	reader, err := zstd.NewReader(bytes.NewReader(data), zstd.WithDecoderMaxMemory(32<<20))
	if err != nil {
		return nil, err
	}
	defer reader.Close()
	var header struct {
		Magic      [4]byte
		Behavior   byte
		Count      int64
		ExtraBytes int64
	}
	if err = binary.Read(reader, binary.BigEndian, &header); err != nil {
		return nil, err
	}
	if header.Magic != provider.MrsMagicBytes || header.Behavior != behavior.Byte() ||
		header.Count <= 0 || header.Count > 2_000_000 || header.ExtraBytes < 0 || header.ExtraBytes > 65536 {
		return nil, fmt.Errorf("invalid MRS header")
	}
	if _, err = io.CopyN(io.Discard, reader, header.ExtraBytes); err != nil {
		return nil, err
	}
	var matcher ruleMatcher = provider.NewDomainStrategy()
	if behavior == P.IPCIDR {
		matcher = provider.NewIPCidrStrategy()
	}
	if err = matcher.FromMrs(reader, int(header.Count)); err != nil {
		return nil, err
	}
	return matcher, nil
}

type ruleSnapshot struct {
	Revision  string            `json:"revision"`
	UpdatedAt int64             `json:"updated_at,omitempty"`
	Files     map[string][]byte `json:"files"`
}

func (s ruleSnapshot) policy() (*routingPolicy, error) {
	revision, err := hex.DecodeString(s.Revision)
	if err != nil || len(revision) != 20 {
		return nil, fmt.Errorf("invalid rule revision")
	}
	var parsed [len(ruleFiles)]ruleMatcher
	for i, rule := range ruleFiles {
		matcher, err := readMRS(s.Files[rule.name], rule.behavior)
		if err != nil {
			return nil, fmt.Errorf("%s: %w", rule.name, err)
		}
		parsed[i] = matcher
	}
	policy := &routingPolicy{
		privateDomain: parsed[0], outsideChina: parsed[1],
		chinaDomain: parsed[2], chinaIP: parsed[3], revision: s.Revision,
	}
	if s.UpdatedAt > 0 {
		policy.updatedAt = time.UnixMilli(s.UpdatedAt)
	}
	return policy, nil
}

func bundledSnapshot() (ruleSnapshot, error) {
	revision, err := bundledRules.ReadFile("rules/revision.txt")
	if err != nil {
		return ruleSnapshot{}, err
	}
	snapshot := ruleSnapshot{Revision: strings.TrimSpace(string(revision)), Files: make(map[string][]byte)}
	for _, rule := range ruleFiles {
		data, err := bundledRules.ReadFile("rules/" + rule.name)
		if err != nil {
			return ruleSnapshot{}, err
		}
		snapshot.Files[rule.name] = data
	}
	return snapshot, nil
}

var bundledPolicy = sync.OnceValues(func() (*routingPolicy, error) {
	snapshot, err := bundledSnapshot()
	if err != nil {
		return nil, err
	}
	return snapshot.policy()
})

func (o *routingOutbound) cacheFile() string {
	if dir, _ := o.ctx.Value(cacheKey{}).(string); dir != "" {
		return filepath.Join(dir, ruleCacheName)
	}
	return ""
}

func readRuleCache(path string) (*routingPolicy, error) {
	file, err := os.Open(path)
	if err != nil {
		return nil, err
	}
	defer file.Close()
	var snapshot ruleSnapshot
	if err = json.NewDecoder(io.LimitReader(file, maxCacheBytes)).Decode(&snapshot); err != nil {
		return nil, err
	}
	policy, err := snapshot.policy()
	if err != nil {
		return nil, err
	}
	if stat, err := file.Stat(); err == nil {
		policy.checkedAt = stat.ModTime()
	}
	return policy, nil
}

func fetchRules(ctx context.Context, client *http.Client, url string, limit int64) ([]byte, error) {
	req, err := http.NewRequestWithContext(ctx, http.MethodGet, url, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("User-Agent", "Nekobox-Next")
	res, err := client.Do(req)
	if err != nil {
		return nil, err
	}
	defer res.Body.Close()
	if res.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("rule download: %s", res.Status)
	}
	data, err := io.ReadAll(io.LimitReader(res.Body, limit+1))
	if err == nil && int64(len(data)) > limit {
		return nil, fmt.Errorf("rule download exceeds size limit")
	}
	return data, err
}

// updateRuleCache returns a new policy only when the upstream revision changes.
func updateRuleCache(ctx context.Context, client *http.Client, path, revisionURL, rawBase, currentRevision string) (*routingPolicy, error) {
	body, err := fetchRules(ctx, client, revisionURL, 1<<20)
	if err != nil {
		return nil, err
	}
	var revision struct{ SHA string }
	if err = json.Unmarshal(body, &revision); err != nil {
		return nil, err
	}
	hash, err := hex.DecodeString(revision.SHA)
	if err != nil || len(hash) != 20 {
		return nil, fmt.Errorf("invalid upstream rule revision")
	}
	if revision.SHA == currentRevision {
		now := time.Now()
		if err := os.Chtimes(path, now, now); err != nil && os.IsNotExist(err) {
			if snapshot, snapErr := bundledSnapshot(); snapErr == nil && snapshot.Revision == currentRevision {
				_ = saveRuleCache(path, snapshot)
			}
		}
		return nil, nil
	}
	snapshot := ruleSnapshot{Revision: revision.SHA, Files: make(map[string][]byte)}
	for _, rule := range ruleFiles {
		data, err := fetchRules(ctx, client, rawBase+revision.SHA+"/"+rule.source, maxRuleBytes)
		if err != nil {
			return nil, err
		}
		snapshot.Files[rule.name] = data
	}
	snapshot.UpdatedAt = time.Now().UnixMilli()
	policy, err := snapshot.policy()
	if err != nil {
		return nil, err
	}
	if err = saveRuleCache(path, snapshot); err != nil {
		return nil, err
	}
	policy.checkedAt = policy.updatedAt
	return policy, nil
}

func saveRuleCache(path string, snapshot ruleSnapshot) error {
	if err := os.MkdirAll(filepath.Dir(path), 0700); err != nil {
		return err
	}
	tmp, err := os.CreateTemp(filepath.Dir(path), ".mihomo-rules-*")
	if err != nil {
		return err
	}
	defer os.Remove(tmp.Name())
	writeErr := json.NewEncoder(tmp).Encode(snapshot)
	closeErr := tmp.Close()
	if writeErr != nil {
		return writeErr
	}
	if closeErr != nil {
		return closeErr
	}
	return os.Rename(tmp.Name(), path)
}

func (o *routingOutbound) refreshRules(ctx context.Context, file string) {
	transport := &http.Transport{
		DialContext: func(ctx context.Context, network, address string) (net.Conn, error) {
			return o.proxy.DialContext(ctx, network, M.ParseSocksaddr(address))
		},
		TLSHandshakeTimeout: 12 * time.Second,
		IdleConnTimeout:     15 * time.Second,
	}
	defer transport.CloseIdleConnections()
	client := &http.Client{Transport: transport, Timeout: 25 * time.Second}
	current := o.policy.Load()
	delay := initialCheckDelay
	if !current.checkedAt.IsZero() {
		delay = max(min(time.Until(current.checkedAt.Add(updateInterval)), updateInterval), initialCheckDelay)
	}
	timer := time.NewTimer(delay)
	defer timer.Stop()
	for {
		select {
		case <-ctx.Done():
			return
		case <-timer.C:
		}
		policy, err := updateRuleCache(ctx, client, file, ruleRepository, rawRuleBase, current.revision)
		if ctx.Err() != nil {
			return
		}
		if err != nil {
			o.logger.WarnContext(ctx, "Mihomo rule refresh: ", err)
			msg := err.Error()
			if strings.Contains(msg, "403") || strings.Contains(msg, "429") {
				timer.Reset(rateLimitInterval)
			} else {
				timer.Reset(retryInterval)
			}
			continue
		}
		if policy != nil {
			current = policy
			o.policy.Store(policy)
			o.logger.InfoContext(ctx, "Mihomo rule cache updated")
		} else if current != nil {
			refreshed := *current
			refreshed.checkedAt = time.Now()
			current = &refreshed
			o.policy.Store(&refreshed)
		}
		timer.Reset(updateInterval)
	}
}
