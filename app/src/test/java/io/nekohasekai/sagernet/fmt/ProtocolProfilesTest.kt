package io.nekohasekai.sagernet.fmt

import io.nekohasekai.sagernet.fmt.hysteria.HysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.buildSingBoxOutboundHysteriaBean
import io.nekohasekai.sagernet.fmt.hysteria.parseHysteria2
import io.nekohasekai.sagernet.fmt.hysteria.toUri
import io.nekohasekai.sagernet.fmt.mieru.buildSingBoxOutboundMieruBean
import io.nekohasekai.sagernet.fmt.mieru.parseClashMieru
import io.nekohasekai.sagernet.fmt.mieru.parseMieru
import io.nekohasekai.sagernet.fmt.mieru.toUri
import io.nekohasekai.sagernet.fmt.mihomo.MihomoProfileForm
import io.nekohasekai.sagernet.fmt.mihomo.isAmneziaWgConf
import io.nekohasekai.sagernet.fmt.mihomo.mihomoShareLink
import io.nekohasekai.sagernet.fmt.mihomo.parseAmneziaWgConf
import io.nekohasekai.sagernet.fmt.mihomo.parseClashMihomoProxy
import io.nekohasekai.sagernet.fmt.mihomo.parseMihomoShareLink
import io.nekohasekai.sagernet.fmt.mihomo.parseSingBoxMasqueJson
import io.nekohasekai.sagernet.fmt.mihomo.parseUsqueMasqueJson
import io.nekohasekai.sagernet.fmt.tuic.buildSingBoxOutboundTuicBean
import io.nekohasekai.sagernet.fmt.tuic.parseClashTuic
import io.nekohasekai.sagernet.fmt.tuic.parseTuic
import io.nekohasekai.sagernet.fmt.tuic.toUri
import io.nekohasekai.sagernet.fmt.wireguard.WireGuardBean
import io.nekohasekai.sagernet.fmt.wireguard.buildSingBoxOutboundWireguardBean
import io.nekohasekai.sagernet.fmt.wireguard.parseClashWireGuard
import io.nekohasekai.sagernet.fmt.xray.XrayProfileForm
import io.nekohasekai.sagernet.fmt.xray.parseMihomoXrayProfile
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import io.nekohasekai.sagernet.group.RawUpdater
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolProfilesTest {
    private val uuid = "02d42cc5-abe3-4f76-b826-41e1663ddc8e"

    @Test
    fun mixedClashJsonUsesYamlDispatchAndRejectsEmptyUpdates() = runBlocking {
        val entries = """[
            {"type":"tsubasa","name":"A","server":"a.example","port":443,"password":"test"},
            {"type":"socks5","name":"B","server":"b.example","port":1080},
            {"type":"vless","network":"xhttp","name":"C","server":"c.example","port":443,"uuid":"$uuid","tls":true},
            {"type":"unknown","name":"D","server":"d.example","port":443}
        ]"""
        val yaml = checkNotNull(RawUpdater.parseRaw("global-client-fingerprint: firefox\nproxies: $entries"))
        val skipped = mutableSetOf<String>()
        val json = checkNotNull(RawUpdater.parseRaw(
            """{"global-client-fingerprint":"firefox","proxies":$entries}""", skippedNames = skipped
        ))
        assertEquals(setOf("D"), skipped)
        for (nodes in listOf(yaml, json)) {
            assertEquals(listOf("A", "B", "C"), nodes.map { it.name })
            assertTrue(nodes[1] is io.nekohasekai.sagernet.fmt.socks.SOCKSBean)
            val xray = nodes[2] as moe.matsuri.nb4a.proxy.config.ConfigBean
            assertEquals("xray", JSONObject(xray.config).getString("type"))
            assertEquals("firefox", JSONObject(xray.config).getJSONObject("outbound")
                .getJSONObject("streamSettings").getJSONObject("tlsSettings").getString("fingerprint"))
        }
        assertNull(RawUpdater.parseRaw("""{"proxies":[]}"""))
        assertNull(RawUpdater.parseRaw("proxies: [{type: socks5}]"))
        assertNull(RawUpdater.parseRaw("""{"proxies":[{"type":"unknown"}]}"""))
        assertNull(RawUpdater.parseRaw("""{"proxies":[{"type":"tsubasa","server":"a.example","port":443}]}"""))
        skipped.clear()
        val partial = """{"proxies":[{"name":"A","type":"socks5","server":"a.example","port":1080},
            {"name":"B","type":"socks5","server":"b.example"}]}"""
        assertEquals("A", checkNotNull(RawUpdater.parseRaw(partial, skippedNames = skipped)).single().name)
        assertEquals(setOf("B"), skipped)
    }

    @Test
    fun nativeOutboundsKeepPriorityOverClashFields() {
        val native = JSONObject("""{"type":"ssh","server":"a.example","server_port":2222,"port":80,"tag":"native"}""")
        val wrapper = JSONObject().put("outbounds", org.json.JSONArray().put(native))
            .put("proxies", org.json.JSONArray())
        for (input in listOf(native, wrapper)) {
            val node = RawUpdater.parseJSON(input).single() as moe.matsuri.nb4a.proxy.config.ConfigBean
            assertEquals("ssh", JSONObject(node.config).getString("type"))
            assertEquals(2222, node.serverPort)
        }
    }

    @Test
    fun tsubasaAuthorityAndConflictingParameters() {
        for (password in listOf("abc:", "abc%3A")) {
            val node = checkNotNull(parseMihomoShareLink("tsubasa://$password@[2001:db8::1]:443/"))
            assertEquals("abc:", JSONObject(node.config).getJSONObject("proxy").getString("password"))
        }
        for (address in listOf("a.example/path:8443", "a.example:443/path", "[2001:db8::1]",
            "a.example:8443?obfs=none&obfs=tls", "a.example:443?transport=udp&transport=faketcp")) {
            assertTrue(runCatching { parseMihomoShareLink("tsubasa://test@$address") }.isFailure)
        }
    }

    @Test
    fun sudokuMaskDefaultsAndExplicitFalseRoundTrip() {
        val node = checkNotNull(parseMihomoShareLink("sudoku://test@a.example:443"))
        val form = checkNotNull(MihomoProfileForm.open(node.config))
        assertEquals("true", form.fields()["httpMask"])
        node.config = form.update(mapOf("httpMask" to "false"))
        assertEquals(false, JSONObject(node.config).getJSONObject("proxy").getBoolean("http-mask"))
        val imported = checkNotNull(parseMihomoShareLink(checkNotNull(node.mihomoShareLink())))
        assertEquals("false", checkNotNull(MihomoProfileForm.open(imported.config)).fields()["httpMask"])
        val nested = checkNotNull(parseClashMihomoProxy(mapOf("type" to "sudoku", "server" to "a.example",
            "port" to 443, "key" to "test", "httpmask" to mapOf("disable" to true))))
        assertNull(nested.mihomoShareLink())
        assertEquals("false", checkNotNull(MihomoProfileForm.open(nested.config)).fields()["httpMask"])
        val old = """{"h":"a.example","p":443,"k":"test","hd":true,"mp":5,"xp":15}"""
        val encoded = okio.ByteString.of(*old.toByteArray()).base64Url().trimEnd('=')
        val legacy = checkNotNull(parseMihomoShareLink("sudoku://$encoded"))
        val legacyProxy = JSONObject(legacy.config).getJSONObject("proxy")
        assertEquals(false, legacyProxy.getBoolean("http-mask"))
        assertEquals(5, legacyProxy.getInt("padding-min"))
        assertTrue(!legacyProxy.has("padding-rate"))
    }

    @Test
    fun sudokuV2LongAndShortLinksPreserveOptions() {
        val short = """{"h":"a.example","p":443,"k":"test","server-key":"public","padding-rate":0.25,"udp-mode":"off","conns":4}"""
        val encoded = okio.ByteString.of(*short.toByteArray()).base64Url().trimEnd('=')
        val long = "test@a.example:443?server-key=public&padding-rate=0.25&udp-mode=off&conns=4"
        for (body in listOf(encoded, long)) {
            val node = checkNotNull(parseMihomoShareLink("sudoku://$body"))
            assertNull(node.mihomoShareLink())
            val form = checkNotNull(MihomoProfileForm.open(node.config))
            assertEquals("false", form.fields()["httpMask"])
            val updated = form.update(mapOf("httpMask" to "true", "httpMaskHost" to "cdn.example"))
            val proxy = JSONObject(updated).getJSONObject("proxy")
            assertEquals("public", proxy.getString("server-key"))
            assertEquals(0.25, proxy.getDouble("padding-rate"), 0.0)
            assertEquals("off", proxy.getString("udp-mode"))
            assertEquals(4, proxy.getInt("conns"))
            assertEquals("cdn.example", proxy.getJSONObject("httpmask").getString("host"))
            val disabled = checkNotNull(MihomoProfileForm.open(updated)).update(mapOf("httpMask" to "false"))
            assertTrue(JSONObject(disabled).getJSONObject("proxy").getJSONObject("httpmask").getBoolean("disable"))
        }
        val masked = checkNotNull(parseMihomoShareLink("sudoku://$long&http_mask=1&http_mask_tls=1"))
        val mask = JSONObject(masked.config).getJSONObject("proxy").getJSONObject("httpmask")
        assertEquals(false, mask.getBoolean("disable"))
        assertTrue(mask.getBoolean("tls"))
        for (invalid in listOf("udp-mode=off", "server-key=x&conns=bad", "padding-rate=1.1")) {
            assertTrue(runCatching { parseMihomoShareLink("sudoku://test@a.example:443?$invalid") }.isFailure)
        }
    }

    @Test
    fun subStoreClashJsonAndProxiesWrapperPreserveTsubasaOptions() {
        val entry = JSONObject("""{
            "name":"Sub-Store", "type":"tsubasa", "server":"streams.example", "port":15300,
            "password":"test-secret", "udp":true, "obfs":true, "look-name":"example.org",
            "also":["192.0.2.2:15301"], "fec":true, "max-rate":"100mbps"
        }""")
        val inputs = listOf(entry, JSONObject().put("proxies", org.json.JSONArray().put(entry)))
        for (input in inputs) {
            val node = RawUpdater.parseJSON(input).single()
                as moe.matsuri.nb4a.proxy.config.ConfigBean
            val proxy = JSONObject(node.config).getJSONObject("proxy")
            assertEquals("Sub-Store", node.name)
            assertTrue(proxy.getBoolean("obfs"))
            assertTrue(proxy.getBoolean("fec"))
            assertEquals("100mbps", proxy.getString("max-rate"))
            assertEquals("192.0.2.2:15301", proxy.getJSONArray("also").getString(0))
        }
    }

    @Test
    fun tsubasaShareLinkDecodesCredentialsIpv6AndNameOnce() {
        val node = checkNotNull(parseMihomoShareLink(
            "tsubasa://test%3Apass%40word@[2001:db8::1]:15300?look=quic&sni=example.org&hello=browser#Test%20%25"
        ))
        val proxy = JSONObject(node.config).getJSONObject("proxy")
        assertEquals("test:pass@word", proxy.getString("password"))
        assertEquals("2001:db8::1", proxy.getString("server"))
        assertEquals("browser", proxy.getString("hello"))
        assertEquals("example.org", proxy.getString("look-name"))
        assertEquals("Test %", node.name)
    }

    @Test
    fun tsubasaShareLinkMapsStandaloneTunOptionsToStreams() {
        val node = checkNotNull(parseMihomoShareLink(
            "tsubasa://test-secret@192.0.2.1:15300?ip=10.9.0.2%2F24&obfs=tls&transport=udp#Test"
        ))
        val proxy = JSONObject(node.config).getJSONObject("proxy")
        assertEquals("test-secret", proxy.getString("password"))
        assertEquals("192.0.2.1", proxy.getString("server"))
        assertEquals(15300, proxy.getInt("port"))
        assertTrue(proxy.getBoolean("obfs"))
        assertTrue(proxy.getBoolean("udp"))
        assertTrue(!proxy.has("ip"))
        assertEquals("Test", node.name)
    }

    @Test(expected = IllegalArgumentException::class)
    fun tsubasaUnsupportedTransportIsNotSilentlyImported() {
        parseMihomoShareLink("tsubasa://secret@192.0.2.1:15300?transport=faketcp")
    }

    @Test
    fun tsubasaClashImportAndEditingPreserveAdvancedOptions() {
        val node = checkNotNull(parseClashMihomoProxy(mapOf(
            "name" to "Streams", "type" to "tsubasa", "server" to "streams.example",
            "port" to 443, "password" to "secret", "udp" to true,
            "look" to "quic", "hello" to "browser", "fec" to true,
            "servers" to listOf("backup.example:8443")
        )))
        assertEquals("Tsubasa v2 Streams (Mihomo)", node.displayType())
        val form = checkNotNull(MihomoProfileForm.open(node.config))
        val updated = JSONObject(form.update(mapOf("server" to "new.example", "mtu" to "1280")))
            .getJSONObject("proxy")
        assertEquals("new.example", updated.getString("server"))
        assertEquals("secret", updated.getString("password"))
        assertEquals("browser", updated.getString("hello"))
        assertEquals("quic", updated.getString("look"))
        assertTrue(updated.getBoolean("fec"))
        assertEquals("backup.example:8443", updated.getJSONArray("servers").getString(0))
        assertEquals(1280, updated.getInt("mtu"))
        val fresh = checkNotNull(MihomoProfileForm.open(MihomoProfileForm.newConfig("tsubasa")))
        val created = JSONObject(fresh.update(mapOf("server" to "streams.example", "password" to "secret")))
        assertEquals("tsubasa", created.getJSONObject("proxy").getString("type"))
        assertTrue(created.getJSONObject("proxy").getBoolean("udp"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun tsubasaRequiresPassword() {
        checkNotNull(MihomoProfileForm.open(MihomoProfileForm.newConfig("tsubasa")))
            .update(mapOf("server" to "streams.example"))
    }

    @Test
    fun tuicShareAndStoragePreserveOptions() {
        val link = "tuic://$uuid:p%3A%40ss@tuic.example:8443?udp_over_stream=1" +
            "&congestion_control=bbr&reduce-rtt=true&heartbeat=3s&network=udp" +
            "&initial_packet_size=1280&disable_path_mtu_discovery=1&sni=peer.example"
        val node = parseTuic(link).clone()
        val imported = parseTuic(node.toUri())
        val outbound = buildSingBoxOutboundTuicBean(imported, globalAllowInsecure = false)
        assertEquals("p:@ss", outbound.password)
        assertEquals("3s", outbound.heartbeat)
        assertEquals("udp", outbound.network)
        assertEquals(1280, outbound.initial_packet_size)
        assertEquals(true, outbound.zero_rtt_handshake)
        assertEquals(true, outbound.udp_over_stream)
        assertEquals(true, outbound.disable_path_mtu_discovery)
        assertNull(outbound.udp_relay_mode)
        assertEquals("peer.example", outbound.tls.server_name)
    }

    @Test
    fun tuicClashIpOverrideKeepsTlsServerName() {
        val node = parseClashTuic(mapOf(
            "name" to "test", "server" to "example.test", "ip" to "192.0.2.4",
            "port" to 443, "uuid" to uuid, "password" to "password",
            "congestion-controller" to "new_reno", "udp-relay-mode" to "quic",
            "heartbeat-interval" to 1800
        ))
        assertEquals("192.0.2.4", node.serverAddress)
        assertEquals("example.test", node.sni)
        assertEquals("1800ms", node.heartbeat)
        assertEquals("quic", node.udpRelayMode)
    }

    @Test
    fun hysteria2RetainsIpv6AndBothSingleAndRangePorts() {
        val original = parseHysteria2(
            "hy2://user:pass@[2001:db8::1]:443,20000-20032/?obfs=gecko&obfs-password=test" +
                "&hop-interval=15s&hop-interval-max=20s&obfs-gecko-min-packet-size=256" +
                "&obfs-gecko-max-packet-size=1024&bbr-profile=conservative#Fixture"
        )
        val roundTrip = parseHysteria2(original.clone().toUri())
        assertEquals("2001:db8::1", roundTrip.serverAddress)
        assertEquals("user:pass", roundTrip.authPayload)
        val outbound = buildSingBoxOutboundHysteriaBean(roundTrip, false).asMap()
        assertEquals(listOf("443:443", "20000:20032"), outbound["server_ports"])
        assertEquals("15s", outbound["hop_interval"])
        assertEquals("20s", outbound["hop_interval_max"])
        assertEquals("conservative", outbound["bbr_profile"])
        assertEquals("gecko", (outbound["obfs"] as Map<*, *>)["type"])
    }

    @Test
    fun hysteria2CertificatePinSurvivesLinkAndStorageRoundTrip() {
        val formattedPin = List(16) { "AB:12" }.joinToString("%3A")
        val expectedPin = "ab12".repeat(16)
        for (scheme in listOf("hy2", "hysteria2")) {
            val node = parseHysteria2("$scheme://pass@example.test/?insecure=1&pinSHA256=$formattedPin").clone()
            assertEquals(expectedPin, node.pinSHA256)
            assertEquals("", node.certificatePublicKeySha256)
            val shared = node.toUri()
            assertTrue(shared.contains("pinSHA256=$expectedPin"))
            val outbound = buildSingBoxOutboundHysteriaBean(parseHysteria2(shared), false).asMap()
            assertEquals(expectedPin, outbound["pin_sha256"])
            val tls = outbound["tls"] as Map<*, *>
            assertEquals(true, tls["insecure"])
            assertNull(tls["certificate_public_key_sha256"])
        }
    }

    @Test
    fun hysteria2ManualCertificatePinKeepsCertificateVerification() {
        val pin = "cd34".repeat(16)
        val node = HysteriaBean().applyDefaultValues().apply {
            serverAddress = "example.test"
            authPayload = "pass"
            pinSHA256 = List(16) { "CD-34" }.joinToString("-")
            caText = "fixture CA"
        }.clone()
        val outbound = buildSingBoxOutboundHysteriaBean(node, false).asMap()
        assertEquals(pin, outbound["pin_sha256"])
        val tls = outbound["tls"] as Map<*, *>
        assertEquals(false, tls["insecure"])
        assertEquals("fixture CA", tls["certificate"])
        assertEquals(pin, parseHysteria2(node.toUri()).pinSHA256)
        node.pinSHA256 = ""
        assertNull(buildSingBoxOutboundHysteriaBean(node, false).asMap()["pin_sha256"])
    }

    @Test(expected = IllegalArgumentException::class)
    fun hysteria2RejectsMalformedCertificatePin() {
        parseHysteria2("hy2://pass@example.test/?insecure=1&pinSHA256=0123456789abcdef")
    }

    @Test
    fun wireGuardAllowedIpsAndKeepaliveReachEndpoint() {
        val node = parseClashWireGuard(mapOf(
            "type" to "wireguard", "name" to "test", "server" to "192.0.2.1",
            "port" to 51820, "ip" to "172.16.0.2", "ipv6" to "2001:db8::2",
            "private-key" to "fixture-key", "public-key" to "fixture-peer-key",
            "allowed-ips" to listOf("10.20.0.0/16", "2001:db8::/64"),
            "reserved" to listOf(1, 2, 255), "persistent-keepalive" to 25
        )) as WireGuardBean
        val endpoint = JSONObject(moe.matsuri.nb4a.utils.JavaUtil.gson.toJson(
            buildSingBoxOutboundWireguardBean(node.clone()).asMap()
        ))
        assertEquals("172.16.0.2/32", endpoint.getJSONArray("address").getString(0))
        val peer = endpoint.getJSONArray("peers").getJSONObject(0)
        assertEquals("10.20.0.0/16", peer.getJSONArray("allowed_ips").getString(0))
        assertEquals(25, peer.getInt("persistent_keepalive_interval"))
        assertEquals(255, peer.getJSONArray("reserved").getInt(2))
    }

    @Test
    fun xrayEditorRetainsNestedAndUnexposedSettings() {
        val original = """{"type":"xray","outbound":{"protocol":"vless","settings":{
            "vnext":[{"address":"example.test","port":443,"users":[{"id":"$uuid","encryption":"none","level":8}]}]},
            "streamSettings":{"network":"xhttp","security":"tls",
            "tlsSettings":{"serverName":"peer.example","fingerprint":"chrome"},
            "xhttpSettings":{"path":"/a","extra":{"futureOption":9007199254740993}}},
            "mux":{"enabled":false}}}"""
        val form = checkNotNull(XrayProfileForm.open(original))
        assertEquals(uuid, form.fields()["credential"])
        val json = JSONObject(form.update(mapOf("path" to "/b", "address" to "new.example.test")))
        val outbound = json.getJSONObject("outbound")
        val server = outbound.getJSONObject("settings").getJSONArray("vnext").getJSONObject(0)
        assertEquals("new.example.test", server.getString("address"))
        assertEquals(8, server.getJSONArray("users").getJSONObject(0).getInt("level"))
        val transport = outbound.getJSONObject("streamSettings").getJSONObject("xhttpSettings")
        assertEquals("/b", transport.getString("path"))
        assertEquals(9007199254740993L, transport.getJSONObject("extra").getLong("futureOption"))
        assertTrue(outbound.has("mux"))
        assertNotNull(XrayProfileForm.open(XrayProfileForm.newConfig()))
    }

    @Test
    fun mihomoXhttpImportsToEditableXrayProfile() {
        val node = checkNotNull(parseMihomoXrayProfile(mapOf(
            "type" to "vless", "network" to "xhttp", "server" to "example.test",
            "port" to 443, "uuid" to uuid, "tls" to true, "servername" to "peer.example",
            "xhttp-opts" to mapOf(
                "host" to "cdn.example", "path" to "/x", "mode" to "packet-up",
                "no-grpc-header" to true, "reuse-settings" to mapOf("max-connections" to 2)
            )
        ), "chrome"))
        val fields = checkNotNull(XrayProfileForm.open(node.config)).fields()
        assertEquals("peer.example", fields["sni"])
        assertEquals("/x", fields["path"])
        assertEquals("packet-up", fields["mode"])
        val extra = JSONObject(fields.getValue("extra"))
        assertTrue(extra.getBoolean("noGRPCHeader"))
        assertEquals(2, extra.getJSONObject("xmux").getInt("maxConnections"))
    }

    @Test
    fun trustTunnelShareEditAndStorageRoundTrip() {
        val link = "trusttunnel://alice:s%3Aecret@tt.example.test:8443?sni=edge.example" +
            "&quic=1&cc=bbr&cwnd=32&alpn=h3&fp=chrome&insecure=1&health-check=1#TT-Node"
        val node = checkNotNull(parseMihomoShareLink(link)).clone()
        assertEquals("TrustTunnel (Mihomo)", node.displayType())
        assertEquals("TT-Node", node.name)
        val form = checkNotNull(MihomoProfileForm.open(node.config))
        assertEquals("alice", form.fields()["username"])
        assertEquals("s:ecret", form.fields()["password"])
        assertEquals("true", form.fields()["quic"])
        val editedJson = form.update(mapOf("sni" to "updated.example", "port" to "9443"), "TT-Edited")
        node.config = editedJson
        node.name = "TT-Edited"
        val reshared = checkNotNull(node.mihomoShareLink())
        val reimported = checkNotNull(parseMihomoShareLink(reshared))
        val reFields = checkNotNull(MihomoProfileForm.open(reimported.config)).fields()
        assertEquals("TT-Edited", reimported.name)
        assertEquals("updated.example", reFields["sni"])
        assertEquals("9443", reFields["port"])
        assertEquals("bbr", reFields["cc"])
        assertEquals("true", reFields["quic"])
    }

    @Test
    fun sudokuUriShortLinkAndEditorRoundTrip() {
        val uri = "sudoku://my-secret-key@sudoku.example:443?aead=chacha20-poly1305" +
            "&table=prefer_entropy&pmin=8&pmax=20&http_mask=1&http_mask_mode=auto" +
            "&http_mask_tls=1&http_mask_host=cdn.example&path_root=api&mux=on#Sudoku-1"
        val node = checkNotNull(parseMihomoShareLink(uri)).clone()
        assertEquals("Sudoku (Mihomo)", node.displayType())
        val form = checkNotNull(MihomoProfileForm.open(node.config))
        assertEquals("my-secret-key", form.fields()["key"])
        assertEquals("chacha20-poly1305", form.fields()["aeadMethod"])
        assertEquals("true", form.fields()["httpMask"])
        val updated = form.update(mapOf("paddingRate" to "0.25"), "Sudoku-1")
        node.config = updated
        val reimported = checkNotNull(parseMihomoShareLink(checkNotNull(node.mihomoShareLink())))
        val reFields = checkNotNull(MihomoProfileForm.open(reimported.config)).fields()
        assertEquals("0.25", reFields["paddingRate"])
        assertEquals("auto", reFields["httpMaskMode"])
        assertEquals("on", reFields["multiplex"])

        val shortJson = """{"h":"short.sudoku.test","p":8443,"k":"short-key","a":"aes-128-gcm","t":"prefer_ascii","m":true,"hm":"stream","n":"ShortSudoku"}"""
        val shortB64 = okio.ByteString.of(*shortJson.toByteArray(Charsets.UTF_8)).base64Url().trimEnd('=')
        val shortNode = checkNotNull(parseMihomoShareLink("sudoku://$shortB64"))
        assertEquals("ShortSudoku", shortNode.name)
        val shortFields = checkNotNull(MihomoProfileForm.open(shortNode.config)).fields()
        assertEquals("short.sudoku.test", shortFields["server"])
        assertEquals("8443", shortFields["port"])
        assertEquals("short-key", shortFields["key"])
        assertEquals("true", shortFields["httpMask"])
        assertEquals("stream", shortFields["httpMaskMode"])
    }

    @Test
    fun shadowQuicMasqueAndSnellImportEditAndReshare() {
        val sq = checkNotNull(
            parseMihomoShareLink(
                "shadowquic://u1:p1@sq.example:443?sni=sq.example&alpn=h3&cc=bbr&zero_rtt=1&udp_over_stream=1#SQ"
            )
        ).clone()
        assertEquals("ShadowQUIC (Mihomo)", sq.displayType())
        val sqRoundTrip = checkNotNull(parseMihomoShareLink(checkNotNull(sq.mihomoShareLink())))
        val sqFields = checkNotNull(MihomoProfileForm.open(sqRoundTrip.config)).fields()
        assertEquals("true", sqFields["zeroRtt"])
        assertEquals("true", sqFields["udpOverStream"])

        val masque = checkNotNull(
            parseMihomoShareLink(
                "masque://162.159.198.1:443?private_key=PRIVKEY&public_key=PUBKEY&ip=172.16.0.2&mtu=1280&insecure=1#WARP"
            )
        ).clone()
        assertEquals("MASQUE (Mihomo)", masque.displayType())
        val masqueRoundTrip = checkNotNull(parseMihomoShareLink(checkNotNull(masque.mihomoShareLink())))
        val masqueFields = checkNotNull(MihomoProfileForm.open(masqueRoundTrip.config)).fields()
        assertEquals("PRIVKEY", masqueFields["privateKey"])
        assertEquals("PUBKEY", masqueFields["publicKey"])
        assertEquals("1280", masqueFields["mtu"])

        val snell = checkNotNull(
            parseClashMihomoProxy(
                mapOf(
                    "name" to "Snell-HK", "type" to "snell", "server" to "snell.example",
                    "port" to 6160, "psk" to "snell-secret", "version" to 4, "udp" to true,
                    "obfs-opts" to mapOf("mode" to "http", "host" to "bing.com")
                )
            )
        ).clone()
        assertEquals("Snell (Mihomo)", snell.displayType())
        val snellLink = checkNotNull(snell.mihomoShareLink())
        val snellRoundTrip = checkNotNull(parseMihomoShareLink(snellLink))
        val snellFields = checkNotNull(MihomoProfileForm.open(snellRoundTrip.config)).fields()
        assertEquals("snell-secret", snellFields["psk"])
        assertEquals("4", snellFields["snellVersion"])
        assertEquals("http", snellFields["snellObfs"])
        assertEquals("bing.com", snellFields["snellObfsHost"])
    }

    @Test
    fun mieruNativeMihomoOutboundAndShareLinkRoundTrip() {
        val fromLink = parseMieru("mieru://alice:pass123@mieru.example:10000?transport=UDP&mtu=1350#Mieru-UDP").clone()
        val roundTrip = parseMieru(fromLink.toUri())
        assertEquals("alice", roundTrip.username)
        assertEquals("pass123", roundTrip.password)
        assertEquals("UDP", roundTrip.protocol)
        assertEquals(1350, roundTrip.mtu)
        val outbound = JSONObject(buildSingBoxOutboundMieruBean(roundTrip).config)
        assertEquals("mihomo", outbound.getString("type"))
        val proxy = outbound.getJSONObject("proxy")
        assertEquals("mieru", proxy.getString("type"))
        assertEquals("UDP", proxy.getString("transport"))
        assertEquals(10000, proxy.getInt("port"))

        val fromClash = parseClashMieru(
            mapOf(
                "name" to "Mieru-Clash", "type" to "mieru", "server" to "1.2.3.4",
                "port" to 20000, "transport" to "TCP", "username" to "u", "password" to "p"
            )
        )
        assertEquals("TCP", fromClash.protocol)
        assertEquals(20000, fromClash.serverPort)
    }

    @Test
    fun amneziaWgConfClashLinkAndInPlaceEditorRoundTrip() {
        val conf = """
            [Interface]
            PrivateKey = PRIVKEY_BASE64==
            Address = 10.8.0.2/32, fd00::2/128
            DNS = 1.1.1.1, 8.8.8.8
            MTU = 1280
            Jc = 4
            Jmin = 40
            Jmax = 70
            S1 = 20
            S2 = 30
            H1 = 100001
            H2 = 200002
            H3 = 300003
            H4 = 400004
            I1 = <b 0x1234>

            [Peer]
            PublicKey = PUBKEY_BASE64==
            PresharedKey = PSK_BASE64==
            Endpoint = [2001:db8::10]:51820
            AllowedIPs = 0.0.0.0/0, ::/0
            PersistentKeepalive = 25
        """.trimIndent()
        assertTrue(isAmneziaWgConf(conf))
        val confNodes = parseAmneziaWgConf(conf, "AWG-Conf")
        assertEquals(1, confNodes.size)
        val node = confNodes[0].clone()
        assertEquals("AmneziaWG (Mihomo)", node.displayType())
        assertEquals("2001:db8::10", node.serverAddress)
        assertEquals(51820, node.serverPort)

        val form = checkNotNull(MihomoProfileForm.open(node.config))
        assertEquals("4", form.fields()["awgJc"])
        assertEquals("100001", form.fields()["awgH1"])
        assertEquals("PSK_BASE64==", form.fields()["awgPsk"])
        // Editing an exposed field must preserve unexposed AmneziaWG v1.5 fields (I1).
        val editedJson = form.update(mapOf("awgJc" to "6", "awgH1" to "100001-199999"), "AWG-Edited")
        val editedAwg = JSONObject(editedJson).getJSONObject("proxy").getJSONObject("amnezia-wg-option")
        assertEquals(6, editedAwg.getInt("jc"))
        assertEquals("100001-199999", editedAwg.getString("h1"))
        assertEquals("<b 0x1234>", editedAwg.getString("i1"))

        node.config = editedJson
        node.name = "AWG-Edited"
        val shareLink = checkNotNull(node.mihomoShareLink())
        assertTrue(shareLink.startsWith("amneziawg://"))
        val reimported = checkNotNull(parseMihomoShareLink(shareLink))
        val reAwg = JSONObject(reimported.config).getJSONObject("proxy").getJSONObject("amnezia-wg-option")
        assertEquals("AWG-Edited", reimported.name)
        assertEquals(6, reAwg.getInt("jc"))
        assertEquals("100001-199999", reAwg.getString("h1"))
        assertEquals("<b 0x1234>", reAwg.getString("i1"))

        // Clash YAML wireguard without amnezia-wg-option must NOT be intercepted by Mihomo parser.
        assertNull(
            parseClashMihomoProxy(
                mapOf("type" to "wireguard", "server" to "1.2.3.4", "port" to 51820)
            )
        )
        // Clash YAML wireguard WITH amnezia-wg-option IS routed to Mihomo.
        val fromClashAwg = checkNotNull(
            parseClashMihomoProxy(
                mapOf(
                    "name" to "Clash-AWG",
                    "type" to "wireguard",
                    "server" to "1.2.3.4",
                    "port" to 51820,
                    "private-key" to "PRIV",
                    "public-key" to "PUB",
                    "amnezia-wg-option" to mapOf("jc" to 5, "h1" to 123456)
                )
            )
        )
        assertEquals("AmneziaWG (Mihomo)", fromClashAwg.displayType())
        assertEquals(
            "123456",
            JSONObject(fromClashAwg.config).getJSONObject("proxy")
                .getJSONObject("amnezia-wg-option").getString("h1")
        )
    }

    @Test
    fun shadowsocksRShareEditAndClashOverlayProtocols() {
        fun b64Url(s: String) =
            okio.ByteString.of(*s.toByteArray(Charsets.UTF_8)).base64Url().trimEnd('=')

        val rawPayload = "2001:db8::5:8388:auth_aes128_md5:aes-256-cfb:tls1.2_ticket_auth:${b64Url("p@ss:word")}" +
            "/?obfsparam=${b64Url("cdn.example.com")}&protoparam=${b64Url("1001:abc")}&remarks=${b64Url("SSR-Node")}"
        val ssrNode = checkNotNull(parseMihomoShareLink("ssr://${b64Url(rawPayload)}")).clone()
        assertEquals("ShadowsocksR (Mihomo)", ssrNode.displayType())
        assertEquals("SSR-Node", ssrNode.name)
        assertEquals("2001:db8::5", ssrNode.serverAddress)
        assertEquals(8388, ssrNode.serverPort)

        val form = checkNotNull(MihomoProfileForm.open(ssrNode.config))
        assertEquals("p@ss:word", form.fields()["password"])
        assertEquals("aes-256-cfb", form.fields()["ssrCipher"])
        assertEquals("auth_aes128_md5", form.fields()["ssrProtocol"])
        assertEquals("1001:abc", form.fields()["ssrProtocolParam"])
        assertEquals("tls1.2_ticket_auth", form.fields()["ssrObfs"])
        assertEquals("cdn.example.com", form.fields()["ssrObfsParam"])

        ssrNode.config = form.update(mapOf("ssrObfsParam" to "edge.example.com"), "SSR-Edited")
        ssrNode.name = "SSR-Edited"
        val reshared = checkNotNull(ssrNode.mihomoShareLink())
        assertTrue(reshared.startsWith("ssr://"))
        val reimported = checkNotNull(parseMihomoShareLink(reshared))
        val reFields = checkNotNull(MihomoProfileForm.open(reimported.config)).fields()
        assertEquals("SSR-Edited", reimported.name)
        assertEquals("2001:db8::5", reFields["server"])
        assertEquals("edge.example.com", reFields["ssrObfsParam"])
        assertEquals("p@ss:word", reFields["password"])

        val clashSsh = checkNotNull(
            parseClashMihomoProxy(
                mapOf("name" to "SSH-1", "type" to "ssh", "server" to "ssh.example", "port" to 22, "username" to "root")
            )
        )
        assertEquals("SSH (Mihomo)", clashSsh.displayType())

        val clashTs = checkNotNull(
            parseClashMihomoProxy(
                mapOf("name" to "TS-1", "type" to "tailscale", "state-directory" to "/tmp/ts")
            )
        )
        assertEquals("Tailscale (Mihomo)", clashTs.displayType())
    }

    @Test
    fun masqueLinksUsqueSingBoxAndFormRoundTrip() {
        val link = "masque://PRIV_IN_USER@162.159.198.1:443?pub=PUB_KEY&network=h2" +
            "&sni=consumer-masque.cloudflareclient.com&bbr-profile=standard&cwnd=32&insecure=1#WARP-MASQUE"
        val node = checkNotNull(parseMihomoShareLink(link)).clone()
        assertEquals("MASQUE (Mihomo)", node.displayType())
        assertEquals("WARP-MASQUE", node.name)
        val form = checkNotNull(MihomoProfileForm.open(node.config))
        assertEquals("PRIV_IN_USER", form.fields()["privateKey"])
        assertEquals("PUB_KEY", form.fields()["publicKey"])
        assertEquals("h2", form.fields()["masqueNetwork"])
        assertEquals("172.16.0.2/32", form.fields()["ip"])
        assertEquals("standard", form.fields()["bbrProfile"])
        assertEquals("32", form.fields()["cwnd"])

        val reshared = checkNotNull(node.mihomoShareLink())
        val reimported = checkNotNull(parseMihomoShareLink(reshared))
        val reFields = checkNotNull(MihomoProfileForm.open(reimported.config)).fields()
        assertEquals("h2", reFields["masqueNetwork"])
        assertEquals("standard", reFields["bbrProfile"])
        assertEquals("32", reFields["cwnd"])

        val usque = checkNotNull(
            parseUsqueMasqueJson(
                JSONObject(
                    """{
                        "private_key": "USQUE_PRIV",
                        "endpoint_pub_key": "USQUE_PUB",
                        "endpoint_v4": "162.159.198.1",
                        "ipv4": "172.16.0.2",
                        "ipv6": "2606:4700:110::2",
                        "sni": "consumer-masque.cloudflareclient.com"
                    }"""
                )
            )
        )
        assertEquals("MASQUE (Mihomo)", usque.displayType())
        assertEquals("162.159.198.1", usque.serverAddress)
        assertEquals(443, usque.serverPort)
        val usqueProxy = JSONObject(usque.config).getJSONObject("proxy")
        assertEquals("USQUE_PRIV", usqueProxy.getString("private-key"))
        assertEquals("USQUE_PUB", usqueProxy.getString("public-key"))
        assertEquals("172.16.0.2", usqueProxy.getString("ip"))
        assertEquals("2606:4700:110::2", usqueProxy.getString("ipv6"))

        val singMasque = checkNotNull(
            parseSingBoxMasqueJson(
                JSONObject(
                    """{
                        "type": "masque",
                        "tag": "SB-MASQUE",
                        "server": "162.159.198.2",
                        "server_port": 443,
                        "private_key": "SB_PRIV",
                        "peer_public_key": "SB_PUB",
                        "local_address": ["172.16.0.5/32", "2606:4700:110::5/128"],
                        "tls": {"server_name": "masque.example", "insecure": true}
                    }"""
                )
            )
        )
        assertEquals("SB-MASQUE", singMasque.name)
        val sbProxy = JSONObject(singMasque.config).getJSONObject("proxy")
        assertEquals("172.16.0.5/32", sbProxy.getString("ip"))
        assertEquals("masque.example", sbProxy.getString("sni"))
        assertEquals(true, sbProxy.getBoolean("skip-cert-verify"))

        val freshMasque = checkNotNull(MihomoProfileForm.open(MihomoProfileForm.newConfig("masque")))
        assertEquals("172.16.0.2/32", freshMasque.fields()["ip"])
    }

    @Test
    fun sanitizeFullConfigForTestStripsInboundsAndClashApi() {
        val raw = """{
            "inbounds":[{"type":"tun","tag":"tun-in"},{"type":"mixed","tag":"mixed-in","listen_port":2080}],
            "outbounds":[{"type":"socks","tag":"proxy","server":"1.2.3.4","server_port":1080}],
            "route":{"final":"proxy","rules":[{"inbound":["tun-in"],"outbound":"proxy"}],"rule_set":[{"tag":"cn"}]},
            "experimental":{"clash_api":{"external_controller":"127.0.0.1:9090"},"cache_file":{"enabled":true}}
        }"""
        val sanitized = JSONObject(sanitizeFullConfigForTest(raw))
        assertEquals(0, sanitized.getJSONArray("inbounds").length())
        assertEquals("proxy", sanitized.getJSONObject("route").getString("final"))
        assertTrue(!sanitized.getJSONObject("route").has("rules"))
        assertTrue(!sanitized.getJSONObject("route").has("rule_set"))
        assertTrue(!sanitized.getJSONObject("experimental").has("clash_api"))
    }
}
