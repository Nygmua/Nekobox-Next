package io.nekohasekai.sagernet.fmt

import io.nekohasekai.sagernet.database.resolveBypassMode
import io.nekohasekai.sagernet.database.resolveMetaAutoRouting
import io.nekohasekai.sagernet.database.resolveProxyApps
import io.nekohasekai.sagernet.utils.CoreUpdates
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCompatibilityTest {
    @Test
    fun newInstallsDefaultToMetaRoutingAndBypassPerAppProxyWhileHonoringSavedValues() {
        // Fresh install: Meta auto routing + per-app bypass proxy both enabled by default
        assertTrue(resolveMetaAutoRouting(saved = null, legacyMode = null))
        assertTrue(resolveProxyApps(saved = null, legacyMode = null))
        assertTrue(resolveBypassMode(saved = null, legacyMode = null))

        // Legacy v1.4.4 migrations
        assertFalse(resolveMetaAutoRouting(saved = null, legacyMode = "OFF"))
        assertFalse(resolveProxyApps(saved = null, legacyMode = "OFF"))
        assertTrue(resolveProxyApps(saved = null, legacyMode = "MANUAL"))
        assertFalse(resolveBypassMode(saved = null, legacyMode = "AUTO_PROXY"))
        assertTrue(resolveBypassMode(saved = null, legacyMode = "AUTO_BYPASS"))

        // Explicit settings always take precedence
        assertFalse(resolveMetaAutoRouting(saved = false, legacyMode = "META"))
        assertTrue(resolveMetaAutoRouting(saved = true, legacyMode = "OFF"))
        assertFalse(resolveProxyApps(saved = false, legacyMode = "MANUAL"))
        assertTrue(resolveProxyApps(saved = true, legacyMode = "OFF"))
        assertFalse(resolveBypassMode(saved = false, legacyMode = "AUTO_BYPASS"))
    }

    @Test
    fun coreUpdatesCompareVersionsNumericallyAndReadTheProjectPins() {
        val versions = CoreUpdates.moduleVersions(
            """
            require (
                github.com/sagernet/sing-box v1.14.4
                github.com/xtls/libxray v1.261109.0
                github.com/metacubex/mihomo v1.19.34
            )
            """.trimIndent()
        )
        assertEquals(mapOf("sing-box" to "v1.14.4", "Xray" to "v26.11.9", "Mihomo" to "v1.19.34"), versions)
        assertEquals(1, CoreUpdates.compareVersions("v26.11.10", "26.11.9"))
        assertEquals(0, CoreUpdates.compareVersions("v1.19.34", "1.19.34"))
        assertNull(CoreUpdates.compareVersions("v1.15.0-alpha.1", "1.14.4"))
    }

    @Test
    fun releaseDownloadMatchesTheRequestedAbiAndRepository() {
        val asset = "NekoBox-1.4.7-arm64-v8a.apk"
        val url = "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.4.7/$asset"
        val json = JSONObject(
            """{"tag_name":"v1.4.7","assets":[{"name":"$asset","browser_download_url":"$url","size":500,"state":"uploaded"}]}"""
        )
        assertEquals(url, CoreUpdates.findApk(json, listOf("arm64-v8a", "armeabi-v7a")))
        assertNull(CoreUpdates.findApk(json, listOf("x86")))
        json.getJSONArray("assets").getJSONObject(0).put("browser_download_url", url.replace("github.com", "example.test"))
        assertNull(CoreUpdates.findApk(json, listOf("arm64-v8a")))
    }
}
