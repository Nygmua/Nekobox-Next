package libcore

import (
	"errors"
	"strconv"
	"testing"
	"time"
)

func TestUIDPackageCache(t *testing.T) {
	var cache uidPackageCache
	calls := 0
	resolve := func(uid int32) (string, error) {
		calls++
		return strconv.Itoa(int(uid)), nil
	}
	for _, uid := range []int32{10001, 10001, 10257, 10001} {
		if got := cache.lookup(uid, resolve); got != strconv.Itoa(int(uid)) {
			t.Fatalf("wrong package for UID %d: %q", uid, got)
		}
	}
	if calls != 3 {
		t.Fatalf("expected three lookups including collisions, got %d", calls)
	}
	cache[10001%len(cache)].expires = time.Now().Add(-time.Second)
	if got := cache.lookup(10001, func(int32) (string, error) { return "", errors.New("lookup failed") }); got != "" {
		t.Fatalf("returned expired package %q", got)
	}
	cache.lookup(10001, resolve)
	if calls != 4 {
		t.Fatal("did not retry an unsuccessful lookup")
	}
}
