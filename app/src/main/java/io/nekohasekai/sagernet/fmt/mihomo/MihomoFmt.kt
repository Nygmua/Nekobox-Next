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
    "trusttunnel", "tt", "sudoku", "shadowquic", "masque", "snell"
)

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
    val scheme = link.substringBefore("://").lowercase()
    if (scheme !in mihomoShareSchemes) return null
    return when (scheme) {
        "trusttunnel", "tt" -> parseTrustTunnelLink(link)
        "sudoku" -> parseSudokuLink(link)
        "shadowquic" -> parseShadowQuicLink(link)
        "masque" -> parseMasqueLink(link)
        "snell" -> parseSnellLink(link)
        else -> null
    }
}

fun parseClashMihomoProxy(proxy: Map<String, Any?>, globalFingerprint: String = ""): ConfigBean? {
    val proxyType = proxy["type"]?.toString()?.trim()?.lowercase() ?: return null
    val supported = setOf(
        "trusttunnel", "sudoku", "shadowquic", "masque", "snell", "ssr", "gost-relay", "openvpn"
    )
    if (proxyType !in supported) return null

    val json = mapToJsonObject(proxy)
    json.put("type", proxyType)
    if (globalFingerprint.isNotBlank() && !json.has("client-fingerprint") &&
        proxyType in setOf("trusttunnel", "snell")
    ) {
        json.put("client-fingerprint", globalFingerprint)
    }
    return mihomoProfile(json, proxy["name"]?.toString())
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
                if (obj.has("m") || obj.has("http-mask")) {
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
    val url = ("https://" + link.substringAfter("://")).toHttpUrlOrNull()
        ?: error("Invalid MASQUE link")
    val privateKey = url.option("private_key", "private-key").orEmpty()
    val publicKey = url.option("public_key", "public-key").orEmpty()
    require(privateKey.isNotBlank() && publicKey.isNotBlank()) {
        "MASQUE link requires private_key and public_key"
    }
    val proxy = JSONObject().apply {
        put("type", "masque")
        put("server", url.host)
        put("port", url.port)
        put("private-key", privateKey)
        put("public-key", publicKey)
        url.option("ip")?.takeIf(String::isNotBlank)?.let { put("ip", it) }
        url.option("ipv6")?.takeIf(String::isNotBlank)?.let { put("ipv6", it) }
        url.option("uri")?.takeIf(String::isNotBlank)?.let { put("uri", it) }
        url.option("sni", "servername")?.takeIf(String::isNotBlank)?.let { put("sni", it) }
        url.option("mtu")?.toIntOrNull()?.takeIf { it > 0 }?.let { put("mtu", it) }
        url.option("insecure", "skip-cert-verify").proxyBoolean()
            ?.let { if (it) put("skip-cert-verify", true) }
        url.option("cc", "congestion-controller")?.takeIf(String::isNotBlank)
            ?.let { put("congestion-controller", it) }
        url.option("remote_dns", "remote-dns-resolve").proxyBoolean()
            ?.let { if (it) put("remote-dns-resolve", true) }
        url.option("dns")?.split(',')?.map(String::trim)?.filter(String::isNotEmpty)
            ?.takeIf { it.isNotEmpty() }?.let { put("dns", JSONArray(it)) }
        put("udp", url.option("udp").proxyBoolean() ?: true)
    }
    return mihomoProfile(proxy, url.fragment)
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

fun ConfigBean.mihomoShareLink(): String? {
    if (type != 1 || config.isNullOrBlank()) return null
    val root = runCatching { JSONObject(config) }.getOrNull() ?: return null
    if (root.optString("type") != "mihomo") return null
    val proxy = root.optJSONObject("proxy") ?: return null
    val protocol = proxy.optString("type").lowercase()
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
            if (proxy.optBoolean("http-mask", false)) addQueryParameter("http_mask", "1")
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
            proxy.optInt("mtu", 0).takeIf { it > 0 }?.let { addQueryParameter("mtu", it.toString()) }
            if (proxy.optBoolean("skip-cert-verify", false)) addQueryParameter("insecure", "1")
            proxy.optString("congestion-controller").takeIf(String::isNotBlank)
                ?.let { addQueryParameter("cc", it) }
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
