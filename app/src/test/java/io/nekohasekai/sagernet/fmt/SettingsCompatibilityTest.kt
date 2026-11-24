package io.nekohasekai.sagernet.fmt

import io.nekohasekai.sagernet.IPv6Mode
import io.nekohasekai.sagernet.database.VpnAppRouting
import io.nekohasekai.sagernet.database.VpnAppScope
import io.nekohasekai.sagernet.database.VpnAppFilter
import io.nekohasekai.sagernet.database.androidFilter
import io.nekohasekai.sagernet.database.resolveMetaAutoRouting
import io.nekohasekai.sagernet.fmt.v2ray.VMessBean
import io.nekohasekai.sagernet.fmt.v2ray.buildSingBoxOutboundStandardV2RayBean
import io.nekohasekai.sagernet.fmt.v2ray.buildSingBoxOutboundStreamSettings
import moe.matsuri.nb4a.SingBoxOptions.*
import moe.matsuri.nb4a.checkEmpty
import moe.matsuri.nb4a.makeSingBoxRule
import io.nekohasekai.sagernet.utils.CoreUpdates
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCompatibilityTest {
    @Test
    fun freshInstallsUseAllAppsAndUpgradesKeepTheirActiveList() {
        assertTrue(resolveMetaAutoRouting(null, null))
        assertFalse(resolveMetaAutoRouting(null, "OFF"))
        assertFalse(resolveMetaAutoRouting(false, "META"))
        assertTrue(resolveMetaAutoRouting(true, "OFF"))
        assertEquals(VpnAppRouting(), VpnAppRouting.fromLegacy(null, null, null, false, null))
        assertEquals(VpnAppScope.ALL, VpnAppRouting.fromLegacy(null, null, null, false, "META").scope)
        val bypass = VpnAppRouting(scope = VpnAppScope.BYPASS, bypassed = setOf("com.tencent.mm"))
        assertEquals(bypass, VpnAppRouting.fromLegacy(null, null, "com.tencent.mm\r\n", true, null))
        assertEquals(bypass.copy(scope = VpnAppScope.ALL), VpnAppRouting.fromLegacy(false, true, "com.tencent.mm", true, "MANUAL"))
        assertEquals(VpnAppScope.INCLUDE, VpnAppRouting.fromLegacy(null, null, "", false, "AUTO_PROXY").scope)
        val automatic = VpnAppRouting.fromLegacy(null, null, null, false, "AUTO_PROXY") { bypassMode, oldFeeds ->
            assertFalse(bypassMode)
            assertTrue(oldFeeds)
            setOf("com.example.app")
        }
        assertEquals(setOf("com.example.app"), automatic.included)
        assertEquals(emptySet<String>(), VpnAppRouting.fromLegacy(true, true, "", true, "OFF") { _, _ ->
            error("A deliberately empty list must stay empty")
        }.selected)
        assertEquals(VpnAppScope.BYPASS, VpnAppRouting.fromLegacy(true, true, "", true, "OFF").scope)
        assertEquals(VpnAppScope.INCLUDE, VpnAppRouting.fromLegacy(true, false, "", true, "AUTO_BYPASS").scope)
    }

    @Test
    fun independentListsSurviveSwitchesAndInvalidImports() {
        val bypass = VpnAppRouting().importList("true\r\ncom.tencent.mm\r\n")!!
        val include = bypass.importList("false\norg.example\norg.example")!!
        assertEquals(setOf("org.example"), include.selected)
        assertEquals(bypass.selected, include.copy(scope = VpnAppScope.BYPASS).selected)
        assertEquals(include, VpnAppRouting.decode(include.encode()))
        assertEquals(include, include.importList(include.exportList()))
        assertEquals(include.copy(scope = VpnAppScope.ALL), include.importList("all"))
        assertEquals(emptySet<String>(), include.importList("false")!!.selected)
        for (invalid in listOf("", "random text", "true\ninvalid name", "all\norg.example")) {
            assertNull(include.importList(invalid))
        }
    }

    @Test
    fun androidFilterUsesOneListAndNeverExpandsAnEmptyInclusionToAllApps() {
        val own = "moe.nb4a.debug"
        val all = VpnAppRouting()
        val include = all.copy(scope = VpnAppScope.INCLUDE, included = setOf("app.one"))
        val bypass = all.copy(scope = VpnAppScope.BYPASS, bypassed = setOf("app.one"))
        val installed = mapOf(own to 10001, "app.one" to 10002, "app.sibling" to 10002, "app.two" to 10003, "root" to 0)
        assertEquals(VpnAppFilter(VpnAppScope.ALL, emptySet()), all.androidFilter(own, false) { error("unneeded scan") })
        assertEquals(VpnAppFilter(VpnAppScope.INCLUDE, setOf(own)), include.withSelection(emptySet()).androidFilter(own, false) { installed })
        assertEquals(VpnAppFilter(VpnAppScope.INCLUDE, setOf(own, "app.one")), include.androidFilter(own, false) { installed })
        assertEquals(VpnAppFilter(VpnAppScope.BYPASS, setOf("app.one")), bypass.androidFilter(own, false) { installed })
        assertEquals(VpnAppFilter(VpnAppScope.INCLUDE, setOf(own, "app.two")), bypass.androidFilter(own, true) { installed })
        for (settings in listOf(all, include, bypass, include.withSelection(emptySet()))) {
            val filter = settings.androidFilter(own, false) { installed }
            val selectedUids = settings.selected.mapNotNull(installed::get).toSet()
            val androidUids = filter.packages.mapNotNull(installed::get).toSet()
            for (uid in listOf(10002, 10003)) {
                assertEquals(
                    filter.scope.includesApp(uid in androidUids),
                    settings.scope.includesApp(uid in selectedUids),
                )
            }
        }
    }

    @Test
    fun packageRulesCannotBecomeGlobalAndCombinedRuleSetsSurvive() {
        val installed = mapOf("a" to 10001, "shared" to 10001)
        assertNull(resolveRuleUids(listOf("removed"), true, installed::get))
        assertNull(resolveRuleUids(listOf("a"), false, installed::get))
        assertEquals(emptyList<Int>(), resolveRuleUids(emptyList(), false, installed::get))
        assertEquals(listOf(10001), resolveRuleUids(listOf("a", "shared", "removed"), true, installed::get))
        val combined = Rule_DefaultOptions().apply {
            makeSingBoxRule(listOf("geosite:cn"), false)
            makeSingBoxRule(listOf("geoip:cn"), true)
        }
        assertEquals(listOf("geosite:cn", "geoip:cn"), combined.rule_set)
        assertFalse(Rule_DefaultOptions().apply { ip_is_private = true }.checkEmpty())
        assertFalse(Rule_DefaultOptions().apply { network = listOf("udp") }.checkEmpty())
        assertFalse(Rule_DefaultOptions().apply { protocol = listOf("dns") }.checkEmpty())
        assertFalse(Rule_DefaultOptions().apply { source_port = listOf(123) }.checkEmpty())
    }

    @Test
    fun fullConfigSpeedTestKeepsRuleSetsUsedByDns() {
        val config = JSONObject(
            """
            {
              "inbounds": [{"type": "tun"}],
              "experimental": {"clash_api": {}, "cache_file": {"enabled": true}},
              "dns": {"rules": [{
                "type": "logical", "mode": "and", "server": "local",
                "rules": [{"rule_set": "private-dns"}, {"rule_set": ["dns-query"]}, {"geosite": ["cn"]}]
              }]},
              "route": {
                "rule_set": [
                  {"tag": "private-dns", "type": "inline", "rules": [{"domain_suffix": "example"}]},
                  {"tag": "dns-query", "type": "inline", "rules": [{"query_type": "A"}]},
                  {"tag": "geosite:cn", "type": "inline", "rules": [{"domain_suffix": "example.cn"}]},
                  {"tag": "unrelated", "type": "remote", "url": "https://example.org/unused.srs"}
                ],
                "rules": [{"outbound": "direct"}]
              }
            }
            """.trimIndent()
        )
        val speedTest = JSONObject(sanitizeFullConfigForTest(config.toString()))
        assertEquals(0, speedTest.getJSONArray("inbounds").length())
        assertEquals(0, speedTest.getJSONObject("experimental").length())
        assertFalse(speedTest.getJSONObject("route").has("rules"))
        assertEquals(config.getJSONObject("dns").toString(), speedTest.getJSONObject("dns").toString())
        val retained = speedTest.getJSONObject("route").getJSONArray("rule_set")
        assertEquals(listOf("private-dns", "dns-query", "geosite:cn"),
            (0 until retained.length()).map { retained.getJSONObject(it).getString("tag") })
    }

    @Test
    fun metaRouteAndDnsShareTheVpnInboundsAndRespectEarlierRules() {
        for (http in listOf(false, true)) for (fake in listOf(false, true)) {
            val custom = Rule_DefaultOptions().apply { outbound = "custom" }
            val customDns = DNSRule_DefaultOptions().apply { server = "custom-dns" }
            val options = MyOptions().apply {
                outbounds = mutableListOf()
                route = RouteOptions().apply { rules = mutableListOf(custom) }
                dns = DNSOptions().apply {
                    servers = mutableListOf()
                    rules = mutableListOf(customDns)
                    final_ = "dns-remote"
                }
                addMetaRouting("chosen-node", http, fake)
            }
            val inbounds = if (http) listOf("tun-in", TAG_MIXED) else listOf("tun-in")
            val dispatch = options.outbounds.single() as Outbound_MihomoRoutingOptions
            assertEquals("chosen-node", dispatch.proxy)
            assertEquals(TAG_BYPASS, dispatch.direct)
            assertEquals(custom, options.route.rules.first())
            assertTrue(options.route.find_process)
            val meta = options.route.rules.last() as Rule_DefaultOptions
            assertEquals(inbounds, meta.inbound)
            assertEquals(dispatch.tag, meta.outbound)
            assertEquals(customDns, options.dns.rules.first())
            val fallback = options.dns.rules.last() as DNSRule_DefaultOptions
            assertEquals(inbounds, fallback.inbound)
            assertEquals("dns-meta", fallback.server)
            assertEquals("dns-remote", options.dns.final_)
            assertEquals(if (fake) 3 else 2, options.dns.rules.size)
            if (fake) {
                val address = options.dns.rules[1] as DNSRule_DefaultOptions
                assertEquals(listOf("tun-in"), address.inbound)
                assertEquals(listOf("A", "AAAA"), address.query_type)
                assertEquals("dns-meta-tun", address.server)
            }
        }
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

    @Test
    fun legacyAndModernV2RayNodeFieldsNormalizeCleanly() {
        assertEquals(1, IPv6Mode.ENABLE)

        val vlessNoneFlow = VMessBean().apply {
            initializeDefaultValues()
            alterId = -1
            serverAddress = "node.example.com"
            serverPort = 443
            uuid = "02d42cc5-abe3-4f76-b826-41e1663ddc8e"
            encryption = "none"
        }
        val outNone = buildSingBoxOutboundStandardV2RayBean(vlessNoneFlow) as Outbound_VLESSOptions
        assertNull(outNone.flow)

        val vlessLegacyUdp443 = VMessBean().apply {
            initializeDefaultValues()
            alterId = -1
            serverAddress = "node.example.com"
            serverPort = 443
            uuid = "02d42cc5-abe3-4f76-b826-41e1663ddc8e"
            encryption = "xtls-rprx-vision-udp443"
        }
        val outVision = buildSingBoxOutboundStandardV2RayBean(vlessLegacyUdp443) as Outbound_VLESSOptions
        assertEquals("xtls-rprx-vision", outVision.flow)

        val vmessLegacyCipher = VMessBean().apply {
            initializeDefaultValues()
            serverAddress = "vmess.example.com"
            serverPort = 443
            uuid = "02d42cc5-abe3-4f76-b826-41e1663ddc8e"
            encryption = "chacha20-ietf-poly1305"
            type = "http"
            host = "a.example.com\nb.example.com"
            path = "/h2"
        }
        val outVmess = buildSingBoxOutboundStandardV2RayBean(vmessLegacyCipher) as Outbound_VMessOptions
        assertEquals("chacha20-poly1305", outVmess.security)
        val httpTransport = buildSingBoxOutboundStreamSettings(vmessLegacyCipher) as V2RayTransportOptions_HTTPOptions
        assertEquals(listOf("a.example.com", "b.example.com"), httpTransport.host)
    }
}
