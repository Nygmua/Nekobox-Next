package io.nekohasekai.sagernet.fmt

import io.nekohasekai.sagernet.database.AppRoutingMode
import io.nekohasekai.sagernet.utils.CoreUpdates
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsCompatibilityTest {
    @Test
    fun newInstallsUseMetaAndLegacyManualSelectionsCarryOver() {
        assertEquals(AppRoutingMode.META, AppRoutingMode.restore(null, null))
        assertEquals(AppRoutingMode.MANUAL, AppRoutingMode.restore(null, true))
        assertEquals(AppRoutingMode.OFF, AppRoutingMode.restore(null, false))
        assertEquals(AppRoutingMode.META, AppRoutingMode.restore("META", true))
        assertEquals(AppRoutingMode.MANUAL, AppRoutingMode.restore("MANUAL", null))
        assertEquals(AppRoutingMode.OFF, AppRoutingMode.restore("OFF", null))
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
        val asset = "NekoBox-1.4.2-arm64-v8a-debug.apk"
        val url = "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.4.2-next-r4/$asset"
        val json = JSONObject(
            """{"tag_name":"v1.4.2-next-r4","assets":[{"name":"$asset","browser_download_url":"$url","size":500,"state":"uploaded"}]}"""
        )
        assertEquals(url, CoreUpdates.findApk(json, listOf("arm64-v8a", "armeabi-v7a")))
        assertNull(CoreUpdates.findApk(json, listOf("x86")))
        json.getJSONArray("assets").getJSONObject(0).put("browser_download_url", url.replace("github.com", "example.test"))
        assertNull(CoreUpdates.findApk(json, listOf("arm64-v8a")))
    }
}
