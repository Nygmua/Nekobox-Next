// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.fmt.mihomo

import io.nekohasekai.sagernet.fmt.option
import io.nekohasekai.sagernet.fmt.proxyBoolean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import io.nekohasekai.sagernet.ktx.linkBuilder
import io.nekohasekai.sagernet.ktx.toLink
import io.nekohasekai.sagernet.ktx.urlSafe
import moe.matsuri.nb4a.proxy.config.ConfigBean
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okio.ByteString.Companion.decodeBase64
import org.json.JSONArray
import org.json.JSONObject

private val mihomoShareSchemes = setOf(
    "tsubasa", "trusttunnel", "tt", "sudoku", "shadowquic", "masque", "snell",
    "amneziawg", "awg", "ssr"
)

fun isMihomoShareLink(link: String): Boolean {
    val scheme = link.substringBefore("://", "").lowercase()
    return scheme in mihomoShareSchemes
}

internal fun mihomoProfile(proxy: JSONObject, displayName: String? = null): ConfigBean {
    val cleanProxy = JSONObject(proxy.toString())
    val resolvedName = displayName?.takeIf(String::isNotBlank)
        ?: cleanProxy.optString("name").takeIf(String::isNotBlank)
        ?: ""
    if (resolvedName.isNotBlank()) {
        cleanProxy.put("name", resolvedName)
    } else if (!cleanProxy.has("name")) {
        cleanProxy.put("name", cleanProxy.optString("type", "mihomo"))
    }
    val root = JSONObject().put("type", "mihomo").put("proxy", cleanProxy)
    return ConfigBean().apply {
        type = 1
        config = root.toString(2)
        name = resolvedName
        serverAddress = cleanProxy.optString("server")
        serverPort = cleanProxy.optInt("port").takeIf { it in 1..65535 } ?: 443
        applyDefaultValues()
    }
}

fun parseMihomoShareLink(link: String): ConfigBean? {
    val scheme = link.substringBefore("://", "").lowercase()
    if (scheme !in mihomoShareSchemes) return null
    return when (scheme) {
        "tsubasa" -> parseTsubasaLink(link)
        "trusttunnel", "tt" -> parseTrustTunnelLink(link)
        "sudoku" -> parseSudokuLink(link)
        "shadowquic" -> parseShadowQuicLink(link)
        "masque" -> parseMasqueLink(link)
        "snell" -> parseSnellLink(link)
        "amneziawg", "awg" -> parseAmneziaWgLink(link)
        "ssr" -> parseSsrLink(link)
        else -> null
    }
}

fun parseClashMihomoProxy(proxy: Map<String, Any?>, globalFingerprint: String = ""): ConfigBean? {
    val rawType = proxy["type"]?.toString()?.trim()?.lowercase() ?: return null
    val hasAwgOption = proxy["amnezia-wg-option"] != null || proxy["amnezia_wg_option"] != null
    val isAwg = (rawType == "wireguard" && hasAwgOption) || rawType == "amneziawg" || rawType == "awg"
    val supported = setOf(
        "tsubasa", "trusttunnel", "sudoku", "shadowquic", "masque", "snell",
        "ssr", "gost-relay", "openvpn", "ssh", "tailscale", "zerotier", "easytier"
    )
    if (!isAwg && rawType !in supported) return null
    if (rawType == "tsubasa" || rawType == "sudoku") {
        val credential = if (rawType == "tsubasa") "password" else "key"
        val port = proxy["port"]?.toString()?.toIntOrNull()
        if (proxy["server"]?.toString().isNullOrBlank() || port == null || port !in 1..65535 ||
            proxy[credential]?.toString().isNullOrBlank()) return null
    }

    val proxyType = if (isAwg) "wireguard" else rawType
    val json = mapToJsonObject(proxy)
    json.put("type", proxyType)
    if (isAwg) {
        if (!json.has("amnezia-wg-option") && json.has("amnezia_wg_option")) {
            json.put("amnezia-wg-option", json.remove("amnezia_wg_option"))
        }
        json.optJSONObject("amnezia-wg-option")?.let(::normalizeAmneziaWgOptionJson)
    }
    if (globalFingerprint.isNotBlank() && !json.has("client-fingerprint") &&
        proxyType in setOf("trusttunnel", "snell")
    ) {
        json.put("client-fingerprint", globalFingerprint)
    }
    return mihomoProfile(json, proxy["name"]?.toString())
}

private fun parseTsubasaLink(link: String): ConfigBean {
    val url = ("https://" + link.substringAfter("://")).toHttpUrlOrNull()
        ?: error("Invalid Tsubasa link")
    val authority = link.substringAfter("://").substringBefore('?').substringBefore('#').removeSuffix("/")
    require('/' !in authority && '\\' !in authority) { "Unsupported Tsubasa path" }
    val hostPort = authority.substringAfterLast('@')
    val explicitPort = hostPort.substringAfterLast(':', "").toIntOrNull()
    require(explicitPort == url.port && url.port in 1..65535) {
        "Tsubasa link requires an explicit port"
    }
    val password = url.username + if (':' in authority.substringBeforeLast('@', "")) ":${url.password}" else ""
    require(password.isNotBlank()) { "Tsubasa password is required" }
    val allowed = setOf("ip", "transport", "obfs", "look", "sni", "hello", "also")
    require(url.queryParameterNames.all { it in allowed }) { "Unsupported Tsubasa link option" }
    require(url.queryParameterNames.all { url.queryParameterValues(it).distinct().size == 1 }) {
        "Conflicting Tsubasa link options"
    }
    val transport = url.queryParameter("transport").orEmpty().lowercase()
    require(transport in setOf("", "udp", "faketcp-auto", "tcp")) { "Unsupported Tsubasa transport" }
    var look = url.queryParameter("look").orEmpty().lowercase()
    if (transport == "tcp" && look == "tls") look = "quic"
    require(look in setOf("", "quic")) { "Unsupported Tsubasa look" }
    val obfs = url.queryParameter("obfs").orEmpty().lowercase()
    require(obfs in setOf("", "none", "tls") && !(obfs == "tls" && look.isNotEmpty())) {
        "Unsupported or conflicting Tsubasa obfuscation"
    }
    val hello = url.queryParameter("hello").orEmpty().lowercase()
    require(hello.isEmpty() || (hello == "browser" && look == "quic")) { "Invalid Tsubasa hello" }
    val proxy = JSONObject().put("type", "tsubasa").put("server", url.host)
        .put("port", url.port).put("password", password).put("udp", true)
    // The link's ip is a standalone TUN address; Android uses its own VPN interface.
    if (obfs == "tls") proxy.put("obfs", true)
    if (look.isNotEmpty()) {
        proxy.put("look", look)
        url.queryParameter("sni")?.takeIf(String::isNotBlank)?.let { proxy.put("look-name", it) }
        if (hello.isNotEmpty()) proxy.put("hello", hello)
    }
    url.queryParameter("also")?.let {
        val addresses = it.split(',')
        require(addresses.all(String::isNotBlank)) { "Invalid Tsubasa additional addresses" }
        proxy.put("also", JSONArray(addresses))
    }
    return mihomoProfile(proxy, url.fragment)
}

private fun parseTrustTunnelLink(link: String): ConfigBean {
    val normalized = "https://" + link.substringAfter("://")
    val url = normalized.toHttpUrlOrNull() ?: error("Invalid TrustTunnel link")
    val proxy = JSONObject().apply {
        put("type", "trusttunnel")
        put("server", url.host)
        put("port", url.port)
        if (url.username.isNotBlank()) put("username", url.username)
        if (url.password.isNotBlank()) put("password", url.password)
        url.option("sni", "servername")?.takeIf(String::isNotBlank)?.let { put("sni", it) }
        url.option("alpn")?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
            ?.takeIf { it.isNotEmpty() }?.let { put("alpn", JSONArray(it)) }
        url.option("fp", "client-fingerprint", "client_fingerprint")?.takeIf(String::isNotBlank)
            ?.let { put("client-fingerprint", it) }
        url.option("insecure", "skip-cert-verify", "allowInsecure").proxyBoolean()
            ?.let { if (it) put("skip-cert-verify", true) }
        url.option("quic").proxyBoolean()?.let { if (it) put("quic", true) }
        url.option("cc", "congestion-controller", "congestion_control")?.takeIf(String::isNotBlank)
            ?.let { put("congestion-controller", it) }
        url.option("cwnd")?.toIntOrNull()?.takeIf { it > 0 }?.let { put("cwnd", it) }
        url.option("bbr-profile", "bbr_profile")?.takeIf(String::isNotBlank)
            ?.let { put("bbr-profile", it) }
        url.option("health-check", "health_check").proxyBoolean()
            ?.let { if (it) put("health-check", true) }
        url.option("fingerprint", "pin")?.takeIf(String::isNotBlank)?.let { put("fingerprint", it) }
        url.option("ech")?.takeIf(String::isNotBlank)?.let {
            put("ech-opts", JSONObject().put("enable", true).put("config", it))
        }
        val udp = url.option("udp").proxyBoolean() ?: true
        put("udp", udp)
    }
    return mihomoProfile(proxy, url.fragment)
}

private fun JSONObject.readSudokuOptions(option: (String) -> String?) {
    option("padding-rate")?.let {
        val rate = it.toDouble()
        require(rate.isFinite() && rate in 0.0..1.0) { "Padding rate must be 0..1" }
        put("padding-rate", rate)
    }
    option("server-key")?.let {
        require(it.isNotBlank()) { "Empty Sudoku server-key" }
        put("server-key", it)
    }
    option("udp-mode")?.let {
        require(has("server-key") && it in setOf("on", "off", "force")) { "Invalid Sudoku v2 udp-mode" }
        put("udp-mode", it)
    }
    option("conns")?.let {
        val count = it.toInt()
        require(has("server-key") && count > 0) { "Invalid Sudoku v2 conns" }
        put("conns", count)
    }
    if (has("server-key") && (has("http-mask") || has("http-mask-host") || has("http-mask-tls"))) {
        require(!has("httpmask")) { "Conflicting Sudoku HTTP mask options" }
        val mask = JSONObject().put("disable", !optBoolean("http-mask", false))
        remove("http-mask")
        remove("http-mask-host")?.let { mask.put("host", it) }
        remove("http-mask-tls")?.let { mask.put("tls", it) }
        put("httpmask", mask)
    }
}

private fun parseSudokuLink(link: String): ConfigBean {
    val body = link.substringAfter("://")
    val fragment = body.substringAfter("#", "").takeIf { "#" in body }?.let {
        runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
    }
    val beforeFrag = body.substringBefore("#")

    // Official Sudoku short link: sudoku://<base64url(json)>
    if (!beforeFrag.contains("@") && !beforeFrag.contains(":")) {
        val normalizedB64 = beforeFrag.replace('-', '+').replace('_', '/')
        val padded = normalizedB64 + "=".repeat((4 - normalizedB64.length % 4) % 4)
        val decoded = runCatching { padded.decodeBase64()?.utf8() }.getOrNull()
        if (!decoded.isNullOrBlank() && decoded.trimStart().startsWith("{")) {
            val obj = JSONObject(decoded)
            val proxy = JSONObject().apply {
                put("type", "sudoku")
                put("server", obj.optString("h", obj.optString("server")))
                put("port", obj.optInt("p", obj.optInt("port", 443)))
                put("key", obj.optString("k", obj.optString("key")))
                obj.optString("a", obj.optString("aead-method")).takeIf(String::isNotBlank)
                    ?.let { put("aead-method", it) }
                val table = obj.optString("t", obj.optString("table-type"))
                if (table.isNotBlank()) put("table-type", table)
                obj.optString("ct", obj.optString("custom-table")).takeIf(String::isNotBlank)
                    ?.let { put("custom-table", it) }
                if (obj.has("mp") || obj.has("padding-min")) {
                    put("padding-min", obj.optInt("mp", obj.optInt("padding-min", 5)))
                }
                if (obj.has("xp") || obj.has("padding-max")) {
                    put("padding-max", obj.optInt("xp", obj.optInt("padding-max", 15)))
                }
                if (obj.has("pd") || obj.has("enable-pure-downlink")) {
                    put("enable-pure-downlink", obj.optBoolean("pd", obj.optBoolean("enable-pure-downlink", true)))
                }
                if (obj.has("m") || obj.has("http-mask") || obj.optBoolean("hd")) {
                    val maskDisabled = obj.optBoolean("hd", false)
                    put("http-mask", !maskDisabled && obj.optBoolean("m", obj.optBoolean("http-mask", false)))
                }
                obj.optString("hm", obj.optString("http-mask-mode")).takeIf(String::isNotBlank)
                    ?.let { put("http-mask-mode", it) }
                if (obj.optBoolean("ht", obj.optBoolean("http-mask-tls", false))) {
                    put("http-mask-tls", true)
                }
                obj.optString("hh", obj.optString("http-mask-host")).takeIf(String::isNotBlank)
                    ?.let { put("http-mask-host", it) }
                obj.optString("pr", obj.optString("path-root")).takeIf(String::isNotBlank)
                    ?.let { put("path-root", it) }
                obj.optString("mx", obj.optString("multiplex")).takeIf(String::isNotBlank)
                    ?.let { put("multiplex", it) }
                if (obj.has("httpmask")) put("httpmask", obj.getJSONObject("httpmask"))
                readSudokuOptions { key ->
                    val field = if (obj.has(key)) key else key.replace('-', '_')
                    if (obj.has(field)) {
                        require(!obj.isNull(field)) { "Empty Sudoku $field" }
                        obj.get(field).toString()
                    } else null
                }
            }
            require(proxy.optString("server").isNotBlank() && proxy.optString("key").isNotBlank()) {
                "Sudoku link requires server and key"
            }
            return mihomoProfile(proxy, obj.optString("n").ifBlank { fragment.orEmpty() })
        }
    }

    val url = ("https://$body").toHttpUrlOrNull() ?: error("Invalid Sudoku link")
    val key = url.username.ifBlank { url.option("key").orEmpty() }
    require(key.isNotBlank()) { "Sudoku link requires a key" }
    val proxy = JSONObject().apply {
        put("type", "sudoku")
        put("server", url.host)
        put("port", url.port)
        put("key", key)
        url.option("aead", "aead-method", "aead_method")?.takeIf(String::isNotBlank)
            ?.let { put("aead-method", it) }
        url.option("table", "table-type", "table_type")?.takeIf(String::isNotBlank)
            ?.let { put("table-type", it) }
        url.option("custom-table", "custom_table")?.takeIf(String::isNotBlank)
            ?.let { put("custom-table", it) }
        url.option("pmin", "padding-min", "padding_min")?.toIntOrNull()
            ?.let { put("padding-min", it) }
        url.option("pmax", "padding-max", "padding_max")?.toIntOrNull()
            ?.let { put("padding-max", it) }
        url.option("pure_downlink", "enable-pure-downlink", "enable_pure_downlink").proxyBoolean()
            ?.let { put("enable-pure-downlink", it) }
        url.option("http_mask", "http-mask").proxyBoolean()
            ?.let { put("http-mask", it) }
        url.option("http_mask_mode", "http-mask-mode")?.takeIf(String::isNotBlank)
            ?.let { put("http-mask-mode", it) }
        url.option("http_mask_tls", "http-mask-tls").proxyBoolean()
            ?.let { if (it) put("http-mask-tls", true) }
        url.option("http_mask_host", "http-mask-host")?.takeIf(String::isNotBlank)
            ?.let { put("http-mask-host", it) }
        url.option("path_root", "path-root")?.takeIf(String::isNotBlank)
            ?.let { put("path-root", it) }
        url.option("mux", "multiplex")?.takeIf(String::isNotBlank)
            ?.let { put("multiplex", it) }
        require("httpmask" !in url.queryParameterNames) { "Use a Clash configuration for nested httpmask" }
        readSudokuOptions { url.option(it, it.replace('-', '_')) }
    }
    return mihomoProfile(proxy, url.fragment)
}

private fun parseShadowQuicLink(link: String): ConfigBean {
    val url = ("https://" + link.substringAfter("://")).toHttpUrlOrNull()
        ?: error("Invalid ShadowQUIC link")
    val proxy = JSONObject().apply {
        put("type", "shadowquic")
        put("server", url.host)
        put("port", url.port)
        if (url.username.isNotBlank()) put("username", url.username)
        if (url.password.isNotBlank()) put("password", url.password)
        url.option("sni", "servername")?.takeIf(String::isNotBlank)?.let { put("sni", it) }
        url.option("alpn")?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
            ?.takeIf { it.isNotEmpty() }?.let { put("alpn", JSONArray(it)) }
        url.option("cc", "congestion-controller", "congestion_control")?.takeIf(String::isNotBlank)
            ?.let { put("congestion-controller", it) }
        url.option("bbr-profile", "bbr_profile")?.takeIf(String::isNotBlank)
            ?.let { put("bbr-profile", it) }
        url.option("zero_rtt", "zero-rtt", "reduce-rtt").proxyBoolean()
            ?.let { if (it) put("zero-rtt", true) }
        url.option("udp_over_stream", "udp-over-stream", "uos").proxyBoolean()
            ?.let { if (it) put("udp-over-stream", true) }
        url.option("keep-alive-interval", "keep_alive_interval")?.toIntOrNull()
            ?.takeIf { it > 0 }?.let { put("keep-alive-interval", it) }
        url.option("disable-mtu-discovery", "disable_mtu_discovery").proxyBoolean()
            ?.let { if (it) put("disable-mtu-discovery", true) }
    }
    return mihomoProfile(proxy, url.fragment)
}

private fun parseMasqueLink(link: String): ConfigBean {
    val body = link.substringAfter("://")
    val fragment = body.substringAfter("#", "").takeIf { "#" in body }?.let {
        runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
    }
    val beforeFrag = body.substringBefore("#")

    // Support base64(json) MASQUE links such as usque/clash JSON payloads.
    if (!beforeFrag.contains("@") && !beforeFrag.contains(":")) {
        val decoded = decodeBase64UrlText(beforeFrag)
        if (!decoded.isNullOrBlank() && decoded.trimStart().startsWith("{")) {
            val obj = JSONObject(decoded)
            parseUsqueMasqueJson(obj, fragment)?.let { return it }
            parseSingBoxMasqueJson(obj, fragment)?.let { return it }
            if (obj.optString("type").equals("masque", ignoreCase = true) ||
                obj.has("private-key") || obj.has("private_key")
            ) {
                if (!obj.has("type")) obj.put("type", "masque")
                ensureMasqueDefaults(obj)
                return mihomoProfile(obj, fragment ?: obj.optString("name"))
            }
        }
    }

    val url = ("https://$body").toHttpUrlOrNull()
        ?: error("Invalid MASQUE link")
    val privateKey = url.option("private_key", "private-key", "priv", "privkey", "secret")
        ?.takeIf(String::isNotBlank)
        ?: url.username.takeIf(String::isNotBlank)
        ?: ""
    val publicKey = url.option(
        "public_key", "public-key", "pub", "pubkey", "endpoint_pub_key", "peer_public_key"
    ).orEmpty()
    require(privateKey.isNotBlank() && publicKey.isNotBlank()) {
        "MASQUE link requires private_key and public_key"
    }
    val network = url.option("network", "net", "mode")?.trim()?.lowercase()
        ?.takeIf(String::isNotBlank)
    val proxy = JSONObject().apply {
        put("type", "masque")
        put("server", url.host)
        put("port", url.port)
        put("private-key", privateKey)
        put("public-key", publicKey)
        val rawAddr = url.option("ip", "ipv4", "address", "local_address")
        if (!rawAddr.isNullOrBlank()) {
            val parts = rawAddr.split(',').map(String::trim).filter(String::isNotEmpty)
            parts.firstOrNull { !it.contains(':') }?.let { put("ip", it) }
            parts.firstOrNull { it.contains(':') }?.let { put("ipv6", it) }
        }
        url.option("ipv6")?.takeIf(String::isNotBlank)?.let { put("ipv6", it) }
        url.option("uri", "connect_uri")?.takeIf(String::isNotBlank)?.let { put("uri", it) }
        url.option("sni", "servername")?.takeIf(String::isNotBlank)?.let { put("sni", it) }
        if (network != null) put("network", network)
        url.option("mtu")?.toIntOrNull()?.takeIf { it > 0 }?.let { put("mtu", it) }
        url.option("insecure", "skip-cert-verify", "skip_cert_verify", "allowInsecure").proxyBoolean()
            ?.let { if (it) put("skip-cert-verify", true) }
        url.option("cc", "congestion-controller", "congestion_control")?.takeIf(String::isNotBlank)
            ?.let { put("congestion-controller", it) }
        url.option("cwnd")?.toIntOrNull()?.takeIf { it > 0 }?.let { put("cwnd", it) }
        url.option("bbr-profile", "bbr_profile")?.takeIf(String::isNotBlank)
            ?.let { put("bbr-profile", it) }
        url.option("handshake-timeout", "handshake_timeout")?.toIntOrNull()?.takeIf { it > 0 }
            ?.let { put("handshake-timeout", it) }
        url.option("remote_dns", "remote-dns-resolve", "remote_dns_resolve").proxyBoolean()
            ?.let { if (it) put("remote-dns-resolve", true) }
        url.option("dns")?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
            ?.takeIf { it.isNotEmpty() }?.let { put("dns", JSONArray(it)) }
        val defaultUdp = network != "h3-l4proxy"
        put("udp", url.option("udp").proxyBoolean() ?: defaultUdp)
        ensureMasqueDefaults(this)
    }
    return mihomoProfile(proxy, url.fragment)
}

fun parseUsqueMasqueJson(json: JSONObject, displayName: String? = null): ConfigBean? {
    val privateKey = json.optString("private_key").trim()
    val publicKey = json.optString("endpoint_pub_key").trim()
    if (privateKey.isBlank() || publicKey.isBlank()) return null

    val useIpv6 = json.optBoolean("use_ipv6", false)
    val rawEndpoint = if (useIpv6) {
        json.optString("endpoint_v6").ifBlank { json.optString("endpoint_v4") }
    } else {
        json.optString("endpoint_v4").ifBlank { json.optString("endpoint_v6") }
    }.ifBlank { json.optString("server") }.trim()
    if (rawEndpoint.isBlank()) return null

    val (server, parsedPort) = splitHostPort(rawEndpoint)
        ?: (rawEndpoint.removeSurrounding("[", "]") to 443)
    val port = json.optInt("endpoint_port", json.optInt("port", parsedPort))
        .takeIf { it in 1..65535 } ?: parsedPort

    val proxy = JSONObject().apply {
        put("type", "masque")
        put("server", server)
        put("port", port)
        put("private-key", privateKey)
        put("public-key", publicKey)
        json.optString("ipv4").trim().takeIf(String::isNotEmpty)?.let { put("ip", it) }
        json.optString("ipv6").trim().takeIf(String::isNotEmpty)?.let { put("ipv6", it) }
        json.optString("connect_uri", json.optString("uri")).trim()
            .takeIf(String::isNotEmpty)?.let { put("uri", it) }
        json.optString("sni").trim().takeIf(String::isNotEmpty)?.let { put("sni", it) }
        json.optString("network").trim().lowercase().takeIf(String::isNotEmpty)?.let { put("network", it) }
        put("mtu", json.optInt("mtu", 1280).takeIf { it > 0 } ?: 1280)
        put("udp", true)
        if (json.optBoolean("skip_cert_verify", false) || json.optBoolean("insecure", false)) {
            put("skip-cert-verify", true)
        }
        ensureMasqueDefaults(this)
    }
    val label = displayName?.takeIf(String::isNotBlank)
        ?: json.optString("name").takeIf(String::isNotBlank)
        ?: "MASQUE ($server)"
    return mihomoProfile(proxy, label)
}

fun parseSingBoxMasqueJson(entry: JSONObject, displayName: String? = null): ConfigBean? {
    if (!entry.optString("type").equals("masque", ignoreCase = true)) return null
    val server = entry.optString("server").trim()
    if (server.isBlank()) return null
    val port = entry.optInt("server_port", entry.optInt("port", 443))
        .takeIf { it in 1..65535 } ?: 443
    val privateKey = entry.optString("private_key", entry.optString("private-key")).trim()
    val publicKey = entry.optString(
        "peer_public_key",
        entry.optString("public_key", entry.optString("public-key", entry.optString("endpoint_pub_key")))
    ).trim()
    if (privateKey.isBlank() || publicKey.isBlank()) return null

    val proxy = JSONObject().apply {
        put("type", "masque")
        put("server", server)
        put("port", port)
        put("private-key", privateKey)
        put("public-key", publicKey)
        val localAddrs = mutableListOf<String>()
        entry.optJSONArray("local_address")?.let { arr ->
            for (i in 0 until arr.length()) {
                arr.optString(i).trim().takeIf(String::isNotEmpty)?.let(localAddrs::add)
            }
        }
        entry.optString("local_address").takeIf { it.isNotBlank() && !it.startsWith("[") }?.let {
            it.split(',').map(String::trim).filter(String::isNotEmpty).forEach(localAddrs::add)
        }
        localAddrs.firstOrNull { !it.contains(':') }?.let { put("ip", it) }
        localAddrs.firstOrNull { it.contains(':') }?.let { put("ipv6", it) }
        entry.optString("ip", entry.optString("ipv4")).trim().takeIf(String::isNotEmpty)
            ?.let { if (!has("ip")) put("ip", it) }
        entry.optString("ipv6").trim().takeIf(String::isNotEmpty)
            ?.let { if (!has("ipv6")) put("ipv6", it) }
        entry.optString("uri", entry.optString("connect_uri")).trim()
            .takeIf(String::isNotEmpty)?.let { put("uri", it) }
        val tls = entry.optJSONObject("tls")
        val sni = entry.optString("sni").ifBlank { tls?.optString("server_name").orEmpty() }.trim()
        if (sni.isNotEmpty()) put("sni", sni)
        if (entry.optBoolean("skip-cert-verify", false) ||
            entry.optBoolean("skip_cert_verify", false) ||
            entry.optBoolean("insecure", false) ||
            tls?.optBoolean("insecure", false) == true
        ) {
            put("skip-cert-verify", true)
        }
        entry.optString("network").trim().lowercase().takeIf(String::isNotEmpty)?.let { put("network", it) }
        entry.optInt("mtu", 0).takeIf { it > 0 }?.let { put("mtu", it) }
        entry.optString("congestion_control", entry.optString("congestion-controller")).trim()
            .takeIf(String::isNotEmpty)?.let { put("congestion-controller", it) }
        entry.optString("bbr_profile", entry.optString("bbr-profile")).trim()
            .takeIf(String::isNotEmpty)?.let { put("bbr-profile", it) }
        put("udp", entry.optBoolean("udp", optString("network") != "h3-l4proxy"))
        ensureMasqueDefaults(this)
    }
    val label = displayName?.takeIf(String::isNotBlank)
        ?: entry.optString("tag").takeIf(String::isNotBlank)
        ?: entry.optString("name").takeIf(String::isNotBlank)
        ?: "MASQUE ($server)"
    return mihomoProfile(proxy, label)
}

private fun ensureMasqueDefaults(proxy: JSONObject) {
    val network = proxy.optString("network").trim().lowercase()
    if (network != "h3-l4proxy" &&
        proxy.optString("ip").isBlank() &&
        proxy.optString("ipv6").isBlank()
    ) {
        proxy.put("ip", "172.16.0.2/32")
    }
    if (proxy.optInt("mtu", 0) <= 0) {
        proxy.put("mtu", 1280)
    }
}

private fun parseSnellLink(link: String): ConfigBean {
    val url = ("https://" + link.substringAfter("://")).toHttpUrlOrNull()
        ?: error("Invalid Snell link")
    val psk = url.username.ifBlank { url.option("psk").orEmpty() }
    require(psk.isNotBlank()) { "Snell link requires a PSK" }
    val proxy = JSONObject().apply {
        put("type", "snell")
        put("server", url.host)
        put("port", url.port)
        put("psk", psk)
        put("version", url.option("version", "v")?.toIntOrNull()?.takeIf { it in 1..6 } ?: 4)
        url.option("mode")?.takeIf(String::isNotBlank)?.let { put("mode", it) }
        val obfs = url.option("obfs")?.takeIf(String::isNotBlank)
        val obfsHost = url.option("obfs-host", "obfs_host")?.takeIf(String::isNotBlank)
        if (obfs != null || obfsHost != null) {
            put("obfs-opts", JSONObject().apply {
                if (obfs != null) put("mode", obfs)
                if (obfsHost != null) put("host", obfsHost)
            })
        }
        url.option("udp").proxyBoolean()?.let { if (it) put("udp", true) }
        url.option("reuse").proxyBoolean()?.let { if (it) put("reuse", true) }
    }
    return mihomoProfile(proxy, url.fragment)
}

private val amneziaConfKeys = setOf(
    "jc", "jmin", "jmax", "s1", "s2", "s3", "s4",
    "h1", "h2", "h3", "h4", "i1", "i2", "i3", "i4", "i5",
    "j1", "j2", "j3", "itime"
)

fun isAmneziaWgConf(conf: String): Boolean {
    if (!conf.contains("[Interface]", ignoreCase = true)) return false
    var inInterface = false
    for (rawLine in conf.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
        if (line.startsWith("[") && line.endsWith("]")) {
            inInterface = line.equals("[Interface]", ignoreCase = true)
            continue
        }
        if (inInterface && '=' in line) {
            val key = line.substringBefore('=').trim().lowercase()
            if (key in amneziaConfKeys) return true
        }
    }
    return false
}

fun parseAmneziaWgConf(conf: String, defaultName: String = ""): List<ConfigBean> {
    val iface = LinkedHashMap<String, MutableList<String>>()
    val peers = mutableListOf<LinkedHashMap<String, MutableList<String>>>()
    var current: LinkedHashMap<String, MutableList<String>>? = null

    for (rawLine in conf.lineSequence()) {
        val line = rawLine.trim()
        if (line.isEmpty() || line.startsWith("#") || line.startsWith(";")) continue
        if (line.startsWith("[") && line.endsWith("]")) {
            current = when (line.lowercase()) {
                "[interface]" -> iface
                "[peer]" -> LinkedHashMap<String, MutableList<String>>().also(peers::add)
                else -> null
            }
            continue
        }
        val sep = line.indexOf('=')
        if (sep <= 0 || current == null) continue
        val key = line.substring(0, sep).trim().lowercase()
        val value = line.substring(sep + 1).trim()
        if (value.isNotEmpty()) {
            current.getOrPut(key) { mutableListOf() }.add(value)
        }
    }

    val privateKey = iface["privatekey"]?.firstOrNull().orEmpty()
    require(privateKey.isNotBlank()) { "AmneziaWG config requires PrivateKey" }
    val addresses = iface["address"].orEmpty()
        .flatMap { it.split(',') }
        .map(String::trim)
        .filter(String::isNotEmpty)
    val ipv4 = addresses.firstOrNull { !it.contains(':') }.orEmpty()
    val ipv6 = addresses.firstOrNull { it.contains(':') }.orEmpty()
    val dnsList = iface["dns"].orEmpty()
        .flatMap { it.split(',') }
        .map(String::trim)
        .filter(String::isNotEmpty)
    val mtu = iface["mtu"]?.firstOrNull()?.toIntOrNull()

    val awgOpt = JSONObject().apply {
        iface["jc"]?.firstOrNull()?.toIntOrNull()?.let { put("jc", it) }
        iface["jmin"]?.firstOrNull()?.toIntOrNull()?.let { put("jmin", it) }
        iface["jmax"]?.firstOrNull()?.toIntOrNull()?.let { put("jmax", it) }
        iface["s1"]?.firstOrNull()?.toIntOrNull()?.let { put("s1", it) }
        iface["s2"]?.firstOrNull()?.toIntOrNull()?.let { put("s2", it) }
        iface["s3"]?.firstOrNull()?.toIntOrNull()?.let { put("s3", it) }
        iface["s4"]?.firstOrNull()?.toIntOrNull()?.let { put("s4", it) }
        for (hKey in listOf("h1", "h2", "h3", "h4")) {
            iface[hKey]?.firstOrNull()?.takeIf(String::isNotBlank)?.let { put(hKey, it) }
        }
        for (sKey in listOf("i1", "i2", "i3", "i4", "i5", "j1", "j2", "j3")) {
            iface[sKey]?.firstOrNull()?.takeIf(String::isNotBlank)?.let { put(sKey, it) }
        }
        iface["itime"]?.firstOrNull()?.toLongOrNull()?.let { put("itime", it) }
    }

    val beans = mutableListOf<ConfigBean>()
    peers.forEachIndexed { index, peer ->
        val endpoint = peer["endpoint"]?.firstOrNull().orEmpty().trim()
        val publicKey = peer["publickey"]?.firstOrNull().orEmpty().trim()
        if (endpoint.isBlank() || publicKey.isBlank()) return@forEachIndexed
        val (host, port) = splitHostPort(endpoint) ?: return@forEachIndexed
        val proxy = JSONObject().apply {
            put("type", "wireguard")
            put("server", host)
            put("port", port)
            put("private-key", privateKey)
            put("public-key", publicKey)
            if (ipv4.isNotBlank()) put("ip", ipv4)
            if (ipv6.isNotBlank()) put("ipv6", ipv6)
            if (mtu != null && mtu > 0) put("mtu", mtu)
            put("udp", true)
            if (dnsList.isNotEmpty()) {
                put("remote-dns-resolve", true)
                put("dns", JSONArray(dnsList))
            }
            peer["presharedkey"]?.firstOrNull()?.takeIf(String::isNotBlank)
                ?.let { put("pre-shared-key", it) }
            peer["persistentkeepalive"]?.firstOrNull()?.toIntOrNull()?.takeIf { it > 0 }
                ?.let { put("persistent-keepalive", it) }
            val allowedIps = peer["allowedips"].orEmpty()
                .flatMap { it.split(',') }
                .map(String::trim)
                .filter(String::isNotEmpty)
            if (allowedIps.isNotEmpty()) put("allowed-ips", JSONArray(allowedIps))
            peer["reserved"]?.firstOrNull()?.let(::parseReservedBytes)
                ?.takeIf { it.isNotEmpty() }?.let { put("reserved", JSONArray(it)) }
            if (awgOpt.length() > 0) put("amnezia-wg-option", JSONObject(awgOpt.toString()))
        }
        val label = when {
            defaultName.isBlank() -> "AmneziaWG-${index + 1}"
            peers.size > 1 -> "$defaultName-${index + 1}"
            else -> defaultName
        }
        beans.add(mihomoProfile(proxy, label))
    }
    require(beans.isNotEmpty()) { "No valid Peer entries found in AmneziaWG config" }
    return beans
}

private fun parseAmneziaWgLink(link: String): ConfigBean {
    val url = ("https://" + link.substringAfter("://")).toHttpUrlOrNull()
        ?: error("Invalid AmneziaWG link")
    val privateKey = url.username.ifBlank { url.option("private_key", "private-key", "priv").orEmpty() }
    val publicKey = url.option("public_key", "public-key", "pub").orEmpty()
    require(privateKey.isNotBlank() && publicKey.isNotBlank()) {
        "AmneziaWG link requires private_key and public_key"
    }
    val awgOpt = JSONObject().apply {
        url.option("version")?.toIntOrNull()?.takeIf { it > 0 }?.let { put("version", it) }
        for (intKey in listOf("jc", "jmin", "jmax", "s1", "s2", "s3", "s4")) {
            url.option(intKey)?.toIntOrNull()?.let { put(intKey, it) }
        }
        for (strKey in listOf("h1", "h2", "h3", "h4", "i1", "i2", "i3", "i4", "i5", "j1", "j2", "j3")) {
            url.option(strKey)?.takeIf(String::isNotBlank)?.let { put(strKey, it) }
        }
        url.option("itime")?.toLongOrNull()?.let { put("itime", it) }
    }
    val proxy = JSONObject().apply {
        put("type", "wireguard")
        put("server", url.host)
        put("port", url.port)
        put("private-key", privateKey)
        put("public-key", publicKey)
        url.option("psk", "pre-shared-key", "pre_shared_key", "preshared_key")
            ?.takeIf(String::isNotBlank)?.let { put("pre-shared-key", it) }
        url.option("ip", "address")?.takeIf(String::isNotBlank)?.let { put("ip", it) }
        url.option("ipv6")?.takeIf(String::isNotBlank)?.let { put("ipv6", it) }
        url.option("mtu")?.toIntOrNull()?.takeIf { it > 0 }?.let { put("mtu", it) }
        url.option("keepalive", "persistent-keepalive", "persistent_keepalive")
            ?.toIntOrNull()?.takeIf { it > 0 }?.let { put("persistent-keepalive", it) }
        url.option("reserved")?.let(::parseReservedBytes)?.takeIf { it.isNotEmpty() }
            ?.let { put("reserved", JSONArray(it)) }
        url.option("allowed_ips", "allowed-ips")?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
            ?.takeIf { it.isNotEmpty() }?.let { put("allowed-ips", JSONArray(it)) }
        url.option("remote_dns", "remote-dns-resolve").proxyBoolean()
            ?.let { if (it) put("remote-dns-resolve", true) }
        url.option("dns")?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
            ?.takeIf { it.isNotEmpty() }?.let { put("dns", JSONArray(it)) }
        put("udp", url.option("udp").proxyBoolean() ?: true)
        if (awgOpt.length() > 0) put("amnezia-wg-option", awgOpt)
    }
    return mihomoProfile(proxy, url.fragment)
}

private fun parseSsrLink(link: String): ConfigBean {
    val encoded = link.substringAfter("://").trim()
    val decoded = decodeBase64UrlText(encoded)
        ?: error("Invalid ShadowsocksR base64 link")
    val queryStart = decoded.indexOf("/?").takeIf { it >= 0 } ?: decoded.indexOf('?')
    val mainPart = if (queryStart >= 0) decoded.substring(0, queryStart) else decoded
    val queryPart = when {
        queryStart < 0 -> ""
        decoded.startsWith("/?", queryStart) -> decoded.substring(queryStart + 2)
        else -> decoded.substring(queryStart + 1)
    }

    val parts = mainPart.split(':')
    require(parts.size >= 6) { "Malformed ShadowsocksR link" }
    val passwordB64 = parts[parts.size - 1]
    val obfs = parts[parts.size - 2].ifBlank { "plain" }
    val cipher = parts[parts.size - 3].ifBlank { "aes-256-cfb" }
    val protocol = parts[parts.size - 4].ifBlank { "origin" }
    val port = parts[parts.size - 5].toIntOrNull()
        ?.takeIf { it in 1..65535 } ?: error("Invalid ShadowsocksR port")
    val server = parts.subList(0, parts.size - 5).joinToString(":")
        .removePrefix("[").removeSuffix("]").trim()
    require(server.isNotBlank()) { "ShadowsocksR server is required" }
    val password = decodeBase64UrlText(passwordB64) ?: error("Invalid ShadowsocksR password encoding")

    val queryParams = LinkedHashMap<String, String>()
    if (queryPart.isNotBlank()) {
        for (pair in queryPart.split('&')) {
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val k = pair.substring(0, eq).lowercase()
            val v = pair.substring(eq + 1)
            if (v.isNotEmpty()) {
                decodeBase64UrlText(v)?.let { queryParams[k] = it }
            }
        }
    }

    val proxy = JSONObject().apply {
        put("type", "ssr")
        put("server", server)
        put("port", port)
        put("password", password)
        put("cipher", cipher)
        put("protocol", protocol)
        put("obfs", obfs)
        queryParams["protoparam"]?.takeIf(String::isNotBlank)?.let { put("protocol-param", it) }
        queryParams["obfsparam"]?.takeIf(String::isNotBlank)?.let { put("obfs-param", it) }
        put("udp", true)
    }
    return mihomoProfile(proxy, queryParams["remarks"])
}

private fun decodeBase64UrlText(input: String): String? {
    val clean = input.trim().replace('-', '+').replace('_', '/')
    if (clean.isEmpty()) return ""
    val padded = clean + "=".repeat((4 - clean.length % 4) % 4)
    return runCatching { padded.decodeBase64()?.utf8() }.getOrNull()
}

private fun encodeBase64UrlText(input: String): String =
    okio.ByteString.of(*input.toByteArray(Charsets.UTF_8)).base64Url().trimEnd('=')

private fun splitHostPort(endpoint: String): Pair<String, Int>? {
    val trimmed = endpoint.trim()
    return if (trimmed.startsWith("[")) {
        val close = trimmed.indexOf(']')
        if (close <= 1 || close + 2 >= trimmed.length || trimmed[close + 1] != ':') return null
        val host = trimmed.substring(1, close)
        val port = trimmed.substring(close + 2).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        host to port
    } else {
        val sep = trimmed.lastIndexOf(':')
        if (sep <= 0) return null
        val host = trimmed.substring(0, sep)
        val port = trimmed.substring(sep + 1).toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
        host to port
    }
}

private fun parseReservedBytes(raw: String): List<Int>? {
    val trimmed = raw.trim().removePrefix("[").removeSuffix("]")
    if (trimmed.isEmpty()) return null
    val nums = trimmed.split(',').mapNotNull { it.trim().toIntOrNull() }
    if (nums.size == 3 && nums.all { it in 0..255 }) return nums
    val decoded = runCatching {
        val norm = trimmed.replace('-', '+').replace('_', '/')
        (norm + "=".repeat((4 - norm.length % 4) % 4)).decodeBase64()?.toByteArray()
    }.getOrNull()
    return decoded?.map { it.toInt() and 0xFF }?.takeIf { it.size == 3 }
}

private fun normalizeAmneziaWgOptionJson(awg: JSONObject) {
    for (hKey in listOf("h1", "h2", "h3", "h4")) {
        if (awg.has(hKey) && !awg.isNull(hKey)) {
            val v = awg.opt(hKey)
            if (v !is String) awg.put(hKey, v.toString())
        }
    }
}

fun ConfigBean.mihomoShareLink(): String? {
    if (type != 1 || config.isNullOrBlank()) return null
    val root = runCatching { JSONObject(config) }.getOrNull() ?: return null
    if (root.optString("type") != "mihomo") return null
    val proxy = root.optJSONObject("proxy") ?: return null
    val protocol = proxy.optString("type").lowercase()
    // The legacy URI cannot represent v2 or nested HTTP mask settings losslessly.
    if (protocol == "sudoku" && (proxy.has("server-key") || proxy.has("httpmask"))) return null
    val server = proxy.optString("server").takeIf(String::isNotBlank) ?: return null
    val port = proxy.optInt("port", 443).takeIf { it in 1..65535 } ?: return null
    val label = name?.takeIf(String::isNotBlank) ?: proxy.optString("name")

    fun build(scheme: String, configure: okhttp3.HttpUrl.Builder.() -> Unit): String {
        val builder = linkBuilder().host(server).port(port)
        builder.configure()
        if (label.isNotBlank()) builder.encodedFragment(label.urlSafe())
        return builder.toLink(scheme)
    }

    return when (protocol) {
        "trusttunnel" -> build("trusttunnel") {
            proxy.optString("username").takeIf(String::isNotBlank)?.let(::username)
            proxy.optString("password").takeIf(String::isNotBlank)?.let(::password)
            proxy.optString("sni").takeIf(String::isNotBlank)?.let { addQueryParameter("sni", it) }
            proxy.optJSONArray("alpn")?.toStringList()?.takeIf { it.isNotEmpty() }
                ?.let { addQueryParameter("alpn", it.joinToString(",")) }
            proxy.optString("client-fingerprint").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("fp", it) }
            if (proxy.optBoolean("skip-cert-verify", false)) addQueryParameter("insecure", "1")
            if (proxy.optBoolean("quic", false)) addQueryParameter("quic", "1")
            proxy.optString("congestion-controller").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("cc", it) }
            proxy.optInt("cwnd", 0).takeIf { it > 0 }?.let { addQueryParameter("cwnd", it.toString()) }
            proxy.optString("bbr-profile").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("bbr-profile", it) }
            if (proxy.optBoolean("health-check", false)) addQueryParameter("health-check", "1")
            proxy.optString("fingerprint").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("fingerprint", it) }
            proxy.optJSONObject("ech-opts")?.optString("config")?.takeIf(String::isNotBlank)
                ?.let { addQueryParameter("ech", it) }
            if (!proxy.optBoolean("udp", true)) addQueryParameter("udp", "0")
        }

        "sudoku" -> build("sudoku") {
            proxy.optString("key").takeIf(String::isNotBlank)?.let(::username)
            if (proxy.has("padding-rate")) addQueryParameter("padding-rate", proxy.optString("padding-rate"))
            proxy.optString("aead-method").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("aead", it) }
            proxy.optString("table-type").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("table", it) }
            proxy.optString("custom-table").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("custom-table", it) }
            if (proxy.has("padding-min")) addQueryParameter("pmin", proxy.optInt("padding-min").toString())
            if (proxy.has("padding-max")) addQueryParameter("pmax", proxy.optInt("padding-max").toString())
            if (proxy.has("enable-pure-downlink")) {
                addQueryParameter("pure_downlink", if (proxy.optBoolean("enable-pure-downlink", true)) "1" else "0")
            }
            proxy.optString("http-mask").proxyBoolean()?.let { addQueryParameter("http_mask", if (it) "1" else "0") }
            proxy.optString("http-mask-mode").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("http_mask_mode", it) }
            if (proxy.optBoolean("http-mask-tls", false)) addQueryParameter("http_mask_tls", "1")
            proxy.optString("http-mask-host").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("http_mask_host", it) }
            proxy.optString("path-root").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("path_root", it) }
            proxy.optString("multiplex").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("mux", it) }
        }

        "shadowquic" -> build("shadowquic") {
            proxy.optString("username").takeIf(String::isNotBlank)?.let(::username)
            proxy.optString("password").takeIf(String::isNotBlank)?.let(::password)
            proxy.optString("sni").takeIf(String::isNotBlank)?.let { addQueryParameter("sni", it) }
            proxy.optJSONArray("alpn")?.toStringList()?.takeIf { it.isNotEmpty() }
                ?.let { addQueryParameter("alpn", it.joinToString(",")) }
            proxy.optString("congestion-controller").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("cc", it) }
            proxy.optString("bbr-profile").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("bbr-profile", it) }
            if (proxy.optBoolean("zero-rtt", false)) addQueryParameter("zero_rtt", "1")
            if (proxy.optBoolean("udp-over-stream", false)) addQueryParameter("udp_over_stream", "1")
            proxy.optInt("keep-alive-interval", 0).takeIf { it > 0 }
                ?.let { addQueryParameter("keep-alive-interval", it.toString()) }
            if (proxy.optBoolean("disable-mtu-discovery", false)) addQueryParameter("disable-mtu-discovery", "1")
        }

        "masque" -> build("masque") {
            proxy.optString("private-key").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("private_key", it) }
            proxy.optString("public-key").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("public_key", it) }
            proxy.optString("ip").takeIf(String::isNotBlank)?.let { addQueryParameter("ip", it) }
            proxy.optString("ipv6").takeIf(String::isNotBlank)?.let { addQueryParameter("ipv6", it) }
            proxy.optString("uri").takeIf(String::isNotBlank)?.let { addQueryParameter("uri", it) }
            proxy.optString("sni").takeIf(String::isNotBlank)?.let { addQueryParameter("sni", it) }
            proxy.optString("network").takeIf(String::isNotBlank)?.let { addQueryParameter("network", it) }
            proxy.optInt("mtu", 0).takeIf { it > 0 }?.let { addQueryParameter("mtu", it.toString()) }
            if (proxy.optBoolean("skip-cert-verify", false)) addQueryParameter("insecure", "1")
            proxy.optString("congestion-controller").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("cc", it) }
            proxy.optInt("cwnd", 0).takeIf { it > 0 }?.let { addQueryParameter("cwnd", it.toString()) }
            proxy.optString("bbr-profile").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("bbr-profile", it) }
            proxy.optInt("handshake-timeout", 0).takeIf { it > 0 }
                ?.let { addQueryParameter("handshake-timeout", it.toString()) }
            if (proxy.optBoolean("remote-dns-resolve", false)) addQueryParameter("remote_dns", "1")
            proxy.optJSONArray("dns")?.toStringList()?.takeIf { it.isNotEmpty() }
                ?.let { addQueryParameter("dns", it.joinToString(",")) }
            if (!proxy.optBoolean("udp", true)) addQueryParameter("udp", "0")
        }

        "snell" -> build("snell") {
            proxy.optString("psk").takeIf(String::isNotBlank)?.let(::username)
            addQueryParameter("version", proxy.optInt("version", 4).toString())
            proxy.optString("mode").takeIf(String::isNotBlank)?.let { addQueryParameter("mode", it) }
            proxy.optJSONObject("obfs-opts")?.let { obfs ->
                obfs.optString("mode").takeIf(String::isNotBlank)?.let { addQueryParameter("obfs", it) }
                obfs.optString("host").takeIf(String::isNotBlank)?.let { addQueryParameter("obfs-host", it) }
            }
            if (proxy.optBoolean("udp", false)) addQueryParameter("udp", "1")
            if (proxy.optBoolean("reuse", false)) addQueryParameter("reuse", "1")
        }

        "wireguard" -> {
            val awg = proxy.optJSONObject("amnezia-wg-option") ?: return null
            build("amneziawg") {
                proxy.optString("private-key").takeIf(String::isNotBlank)
                    ?.let { addQueryParameter("private_key", it) }
                proxy.optString("public-key").takeIf(String::isNotBlank)
                    ?.let { addQueryParameter("public_key", it) }
                proxy.optString("pre-shared-key").takeIf(String::isNotBlank)
                    ?.let { addQueryParameter("psk", it) }
                proxy.optString("ip").takeIf(String::isNotBlank)?.let { addQueryParameter("ip", it) }
                proxy.optString("ipv6").takeIf(String::isNotBlank)?.let { addQueryParameter("ipv6", it) }
                proxy.optInt("mtu", 0).takeIf { it > 0 }?.let { addQueryParameter("mtu", it.toString()) }
                proxy.optInt("persistent-keepalive", 0).takeIf { it > 0 }
                    ?.let { addQueryParameter("keepalive", it.toString()) }
                proxy.optJSONArray("reserved")?.let { arr ->
                    val bytes = (0 until arr.length()).map { arr.optInt(it) }
                    if (bytes.size == 3) addQueryParameter("reserved", bytes.joinToString(","))
                }
                proxy.optJSONArray("allowed-ips")?.toStringList()?.takeIf { it.isNotEmpty() }
                    ?.let { addQueryParameter("allowed_ips", it.joinToString(",")) }
                if (proxy.optBoolean("remote-dns-resolve", false)) addQueryParameter("remote_dns", "1")
                proxy.optJSONArray("dns")?.toStringList()?.takeIf { it.isNotEmpty() }
                    ?.let { addQueryParameter("dns", it.joinToString(",")) }
                if (!proxy.optBoolean("udp", true)) addQueryParameter("udp", "0")
                if (awg.has("version") && awg.optInt("version", 0) > 0) {
                    addQueryParameter("version", awg.optInt("version").toString())
                }
                for (intKey in listOf("jc", "jmin", "jmax", "s1", "s2", "s3", "s4")) {
                    if (awg.has(intKey) && !awg.isNull(intKey)) {
                        addQueryParameter(intKey, awg.optInt(intKey).toString())
                    }
                }
                for (strKey in listOf("h1", "h2", "h3", "h4", "i1", "i2", "i3", "i4", "i5", "j1", "j2", "j3")) {
                    val v = awg.opt(strKey)?.takeUnless { it == JSONObject.NULL }?.toString().orEmpty()
                    if (v.isNotBlank()) addQueryParameter(strKey, v)
                }
                if (awg.has("itime") && !awg.isNull("itime")) {
                    addQueryParameter("itime", awg.optLong("itime").toString())
                }
            }
        }

        "ssr" -> {
            val hostPart = if (server.contains(":") && !server.startsWith("[")) "[$server]" else server
            val protocolName = proxy.optString("protocol").ifBlank { "origin" }
            val cipher = proxy.optString("cipher").ifBlank { "aes-256-cfb" }
            val obfs = proxy.optString("obfs").ifBlank { "plain" }
            val passwordB64 = encodeBase64UrlText(proxy.optString("password"))
            val params = mutableListOf<String>()
            proxy.optString("obfs-param").takeIf(String::isNotBlank)?.let {
                params.add("obfsparam=${encodeBase64UrlText(it)}")
            }
            proxy.optString("protocol-param").takeIf(String::isNotBlank)?.let {
                params.add("protoparam=${encodeBase64UrlText(it)}")
            }
            if (label.isNotBlank()) {
                params.add("remarks=${encodeBase64UrlText(label)}")
            }
            val raw = buildString {
                append(hostPart).append(':')
                append(port).append(':')
                append(protocolName).append(':')
                append(cipher).append(':')
                append(obfs).append(':')
                append(passwordB64)
                if (params.isNotEmpty()) {
                    append("/?").append(params.joinToString("&"))
                }
            }
            "ssr://${encodeBase64UrlText(raw)}"
        }

        else -> null
    }
}

private fun JSONArray.toStringList(): List<String> =
    (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }

internal fun mapToJsonObject(map: Map<*, *>): JSONObject = JSONObject().apply {
    for ((k, v) in map) {
        val key = k?.toString() ?: continue
        if (v == null) continue
        put(key, toJsonValue(v))
    }
}

private fun toJsonValue(value: Any?): Any? = when (value) {
    null -> JSONObject.NULL
    is Map<*, *> -> mapToJsonObject(value)
    is List<*> -> JSONArray().apply { value.forEach { put(toJsonValue(it)) } }
    else -> value
}
