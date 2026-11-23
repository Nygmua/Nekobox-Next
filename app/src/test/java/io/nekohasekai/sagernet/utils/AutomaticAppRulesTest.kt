package io.nekohasekai.sagernet.utils

import io.nekohasekai.sagernet.database.AppRoutingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class AutomaticAppRulesTest {
    @Test
    fun selectsByUidAndGivesProxyRulesPrecedenceOverBypass() {
        val installed = mapOf(
            "com.example.proxy" to 1,
            "com.example.shareduid" to 1,
            "com.example.local" to 2,
            "com.example.localalias" to 2,
            "com.example.unknown" to 3,
            "com.example.localmixed" to 3,
            "com.example.vpn" to 4,
        )
        val proxy = setOf("com.example.proxy", "com.example.vpn")
        val direct = setOf("com.example.proxy", "com.example.shareduid", "com.example.local",
            "com.example.localalias", "com.example.localmixed", "com.example.vpn")
        assertEquals(setOf("com.example.proxy", "com.example.shareduid"),
            selectAutomaticPackages(AppRoutingMode.AUTO_PROXY, installed, 4, proxy, direct))
        assertEquals(setOf("com.example.local", "com.example.localalias"),
            selectAutomaticPackages(AppRoutingMode.AUTO_BYPASS, installed, 4, proxy, direct))
    }

    @Test
    fun acceptsPackageRulesAndRejectsBrokenOrTruncatedDownloads() {
        val packages = (1..110).map { "com.example.app$it" }.toSet()
        val direct = packages.joinToString("\n", prefix = "payload:\n") { "  - PROCESS-NAME,$it # label" }
        assertEquals(packages, AppRuleFeed.APPS.parse(direct + "\n  - DOMAIN,example.com"))
        assertEquals(packages, AppRuleFeed.PROXY.parse(packages.joinToString("\n")))
        assertThrows(IOException::class.java) { AppRuleFeed.APPS.parse("<html>error</html>") }
        assertThrows(IOException::class.java) { AppRuleFeed.GAMES.parse("payload:\n  - PROCESS-NAME,com.only.one") }
    }

    @Test
    fun restoresAutomaticModesAndHonorsLegacyManualPreference() {
        assertEquals(AppRoutingMode.AUTO_PROXY, AppRoutingMode.restore("AUTO_PROXY", false))
        assertEquals(AppRoutingMode.AUTO_BYPASS, AppRoutingMode.restore("AUTO_BYPASS", true))
        assertEquals(AppRoutingMode.MANUAL, AppRoutingMode.restore(null, true))
        assertEquals(AppRoutingMode.META, AppRoutingMode.restore(null, null))
    }
}
