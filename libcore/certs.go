package libcore

import (
	"crypto/x509"
	"log"
	"os"
	"path/filepath"
	"sync"
	_ "unsafe" // for go:linkname
)

//go:linkname systemRoots crypto/x509.systemRoots
var systemRoots *x509.CertPool

var (
	rootCAsMu     sync.RWMutex
	overrideRoots *x509.CertPool
	cachedRoots   *x509.CertPool
	cachedOnce    sync.Once
)

func updateRootCACerts(pem []byte) {
	x509.SystemCertPool()
	roots := x509.NewCertPool()
	if !roots.AppendCertsFromPEM(pem) {
		log.Println("failed to append certificates from pem")
		return
	}
	systemRoots = roots
	rootCAsMu.Lock()
	overrideRoots = roots
	rootCAsMu.Unlock()
	log.Println("external ca.pem was loaded")
}

// defaultRootCAs returns a certificate pool including Android 14+ Conscrypt APEX
// system CA certificates in addition to Go's standard SystemCertPool.
func defaultRootCAs() *x509.CertPool {
	rootCAsMu.RLock()
	if overrideRoots != nil {
		roots := overrideRoots
		rootCAsMu.RUnlock()
		return roots
	}
	rootCAsMu.RUnlock()

	cachedOnce.Do(func() {
		pool, err := x509.SystemCertPool()
		if err != nil || pool == nil {
			pool = x509.NewCertPool()
		}
		// Android 14+ (API 34+) ships updated system CAs inside the Conscrypt APEX,
		// which Go's crypto/x509 root_linux.go does not scan by default.
		for _, dir := range []string{
			"/apex/com.android.conscrypt/cacerts",
			"/system/etc/security/cacerts",
			"/data/misc/keychain/certs-added",
		} {
			entries, err := os.ReadDir(dir)
			if err != nil {
				continue
			}
			for _, entry := range entries {
				if entry.IsDir() {
					continue
				}
				data, err := os.ReadFile(filepath.Join(dir, entry.Name()))
				if err != nil {
					continue
				}
				pool.AppendCertsFromPEM(data)
			}
		}
		cachedRoots = pool
	})
	return cachedRoots
}

//go:linkname initSystemRoots crypto/x509.initSystemRoots
func initSystemRoots()
