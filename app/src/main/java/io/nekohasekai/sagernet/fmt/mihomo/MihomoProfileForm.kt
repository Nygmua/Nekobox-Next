// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.fmt.mihomo

import org.json.JSONArray
import org.json.JSONObject

/** Edits one Mihomo proxy outbound in place so unexposed JSON fields survive. */
internal class MihomoProfileForm private constructor(
    private val root: JSONObject,
    private val proxy: JSONObject,
) {
    companion object {
        val protocols = arrayOf(
            "tsubasa", "trusttunnel", "sudoku", "shadowquic", "masque", "snell", "wireguard", "ssr"
        )
        val congestionControls = arrayOf("", "bbr", "cubic", "new_reno")
        val masqueNetworks = arrayOf("", "h3", "h2", "h3-l4proxy")
        val sudokuAeadMethods = arrayOf("aes-128-gcm", "chacha20-poly1305", "none")
        val sudokuTableTypes = arrayOf("prefer_ascii", "prefer_entropy")
        val sudokuMaskModes = arrayOf("legacy", "stream", "poll", "auto", "ws")
        val sudokuMuxModes = arrayOf("off", "auto", "on")
        val snellVersions = arrayOf("4", "5", "6", "3", "2", "1")
        val snellObfsModes = arrayOf("", "http", "tls")
        val ssrCiphers = arrayOf(
            "aes-256-cfb", "aes-192-cfb", "aes-128-cfb",
            "aes-256-ctr", "aes-192-ctr", "aes-128-ctr",
            "chacha20-ietf", "chacha20", "rc4-md5", "none"
        )
        val ssrProtocols = arrayOf(
            "origin", "auth_sha1_v4", "auth_aes128_md5",
            "auth_aes128_sha1", "auth_chain_a", "auth_chain_b"
        )
        val ssrObfsList = arrayOf(
            "plain", "http_simple", "http_post",
            "random_head", "tls1.2_ticket_auth", "tls1.2_ticket_fastauth"
        )

        fun newConfig(protocol: String = "trusttunnel"): String {
            require(protocol in protocols)
            val proxy = JSONObject().put("type", protocol).put("port", 443)
            when (protocol) {
                "tsubasa", "trusttunnel" -> proxy.put("udp", true)
                "sudoku" -> proxy.put("aead-method", "aes-128-gcm")
                    .put("table-type", "prefer_ascii")
                    .put("padding-rate", 0.1)
                    .put("enable-pure-downlink", true)
                "shadowquic" -> proxy.put("alpn", JSONArray(listOf("h3")))
                "masque" -> proxy.put("ip", "172.16.0.2/32").put("mtu", 1280).put("udp", true)
                "snell" -> proxy.put("version", 4).put("udp", true)
                "wireguard" -> proxy.put("port", 51820)
                    .put("ip", "10.8.0.2/32")
                    .put("mtu", 1280)
                    .put("udp", true)
                    .put(
                        "amnezia-wg-option",
                        JSONObject()
                            .put("jc", 4)
                            .put("jmin", 40)
                            .put("jmax", 70)
                            .put("s1", 0)
                            .put("s2", 0)
                            .put("h1", "1")
                            .put("h2", "2")
                            .put("h3", "3")
                            .put("h4", "4")
                    )
                "ssr" -> proxy.put("port", 8388)
                    .put("cipher", "aes-256-cfb")
                    .put("protocol", "origin")
                    .put("obfs", "plain")
                    .put("udp", true)
            }
            return JSONObject().put("type", "mihomo").put("proxy", proxy).toString(2)
        }

        fun open(config: String): MihomoProfileForm? = runCatching {
            val root = JSONObject(config)
            require(root.optString("type") == "mihomo")
            val proxy = root.getJSONObject("proxy")
            val protocol = proxy.getString("type").lowercase()
            require(protocol in protocols)
            MihomoProfileForm(root, proxy)
        }.getOrNull()
    }

    val protocol: String get() = proxy.getString("type").lowercase()

    fun fields(): Map<String, String> {
        val obfs = proxy.optJSONObject("obfs-opts") ?: JSONObject()
        val ech = proxy.optJSONObject("ech-opts") ?: JSONObject()
        val awg = proxy.optJSONObject("amnezia-wg-option") ?: JSONObject()
        val mask = proxy.optJSONObject("httpmask")
        val v2 = proxy.optString("server-key").isNotBlank()
        fun awgStr(k: String): String =
            awg.opt(k)?.takeUnless { it == JSONObject.NULL }?.toString().orEmpty()
        return mapOf(
            "protocol" to protocol,
            "server" to proxy.optString("server"),
            "port" to proxy.optInt("port", 443).toString(),
            "username" to proxy.optString("username"),
            "password" to proxy.optString("password"),
            "key" to proxy.optString("key"),
            "psk" to proxy.optString("psk"),
            "awgPsk" to proxy.optString("pre-shared-key"),
            "privateKey" to proxy.optString("private-key"),
            "publicKey" to proxy.optString("public-key"),
            "sni" to proxy.optString("sni"),
            "alpn" to (proxy.optJSONArray("alpn")?.let { arr ->
                (0 until arr.length()).joinToString(",") { arr.optString(it) }
            } ?: ""),
            "fingerprint" to proxy.optString("client-fingerprint"),
            "certFingerprint" to proxy.optString("fingerprint"),
            "ech" to ech.optString("config"),
            "skipCertVerify" to proxy.optBoolean("skip-cert-verify", false).toString(),
            "udp" to proxy.optBoolean("udp", protocol != "snell").toString(),
            "quic" to proxy.optBoolean("quic", false).toString(),
            "healthCheck" to proxy.optBoolean("health-check", false).toString(),
            "cc" to proxy.optString("congestion-controller"),
            "cwnd" to proxy.optInt("cwnd", 0).takeIf { it > 0 }?.toString().orEmpty(),
            "bbrProfile" to proxy.optString("bbr-profile"),
            "zeroRtt" to proxy.optBoolean("zero-rtt", false).toString(),
            "udpOverStream" to proxy.optBoolean("udp-over-stream", false).toString(),
            "disableMtuDiscovery" to proxy.optBoolean("disable-mtu-discovery", false).toString(),
            "aeadMethod" to proxy.optString("aead-method", "aes-128-gcm").ifBlank { "aes-128-gcm" },
            "tableType" to proxy.optString("table-type", "prefer_ascii").ifBlank { "prefer_ascii" },
            "customTable" to proxy.optString("custom-table"),
            "paddingRate" to proxy.optString("padding-rate"),
            "serverKey" to proxy.optString("server-key"),
            "pureDownlink" to proxy.optBoolean("enable-pure-downlink", true).toString(),
            "httpMask" to (mask?.let { !it.optBoolean("disable") }
                ?: (!v2 && proxy.optBoolean("http-mask", true))).toString(),
            "httpMaskMode" to proxy.optString("http-mask-mode", "legacy").ifBlank { "legacy" },
            "httpMaskTls" to (mask?.optBoolean("tls") ?: proxy.optBoolean("http-mask-tls")).toString(),
            "httpMaskHost" to (mask?.optString("host") ?: proxy.optString("http-mask-host")),
            "pathRoot" to proxy.optString("path-root"),
            "multiplex" to proxy.optString("multiplex", "off").ifBlank { "off" },
            "ip" to proxy.optString("ip"),
            "ipv6" to proxy.optString("ipv6"),
            "uri" to proxy.optString("uri"),
            "masqueNetwork" to proxy.optString("network"),
            "mtu" to proxy.optInt("mtu", 0).takeIf { it > 0 }?.toString().orEmpty(),
            "remoteDns" to proxy.optBoolean("remote-dns-resolve", false).toString(),
            "dns" to (proxy.optJSONArray("dns")?.let { arr ->
                (0 until arr.length()).joinToString(",") { arr.optString(it) }
            } ?: ""),
            "snellVersion" to proxy.optInt("version", 4).toString(),
            "snellMode" to proxy.optString("mode"),
            "snellObfs" to obfs.optString("mode"),
            "snellObfsHost" to obfs.optString("host"),
            "reuse" to proxy.optBoolean("reuse", false).toString(),
            "awgJc" to awgStr("jc"),
            "awgJmin" to awgStr("jmin"),
            "awgJmax" to awgStr("jmax"),
            "awgS1" to awgStr("s1"),
            "awgS2" to awgStr("s2"),
            "awgH1" to awgStr("h1"),
            "awgH2" to awgStr("h2"),
            "awgH3" to awgStr("h3"),
            "awgH4" to awgStr("h4"),
            "ssrCipher" to proxy.optString("cipher", "aes-256-cfb").ifBlank { "aes-256-cfb" },
            "ssrProtocol" to proxy.optString("protocol", "origin").ifBlank { "origin" },
            "ssrProtocolParam" to proxy.optString("protocol-param"),
            "ssrObfs" to proxy.optString("obfs", "plain").ifBlank { "plain" },
            "ssrObfsParam" to proxy.optString("obfs-param"),
        )
    }

    fun update(values: Map<String, String>, profileName: String = ""): String {
        val old = fields()
        fun value(key: String) = values[key] ?: old.getValue(key)
        fun boolValue(key: String) = value(key).equals("true", ignoreCase = true)

        val nextProtocol = value("protocol").lowercase()
        require(nextProtocol in protocols)
        val server = value("server").trim()
        require(server.isNotBlank()) { "Server address is required" }
        val port = value("port").trim().toIntOrNull()
        require(port != null && port in 1..65535) { "Server port must be 1..65535" }

        val switched = nextProtocol != protocol
        if (switched) {
            proxy.keys().asSequence().toList().forEach(proxy::remove)
            proxy.put("type", nextProtocol)
        }
        proxy.put("name", profileName.ifBlank { proxy.optString("name").ifBlank { nextProtocol } })
        proxy.put("server", server)
        proxy.put("port", port)

        fun writeStr(key: String, field: String) {
            val text = value(field).trim()
            if (!switched && text == old[field]) return
            if (text.isEmpty()) proxy.remove(key) else proxy.put(key, text)
        }
        fun writeBool(key: String, field: String, keepFalse: Boolean = false) {
            val b = boolValue(field)
            if (!switched && b.toString() == old[field]) return
            if (!b && !keepFalse) proxy.remove(key) else proxy.put(key, b)
        }
        fun writeInt(key: String, field: String, allowZero: Boolean = false) {
            val text = value(field).trim()
            if (!switched && text == old[field]) return
            if (text.isEmpty()) {
                proxy.remove(key)
            } else {
                val n = text.toInt()
                if (n == 0 && !allowZero) proxy.remove(key) else proxy.put(key, n)
            }
        }
        fun writeList(key: String, field: String) {
            if (!switched && value(field) == old[field]) return
            val items = value(field).split(',', '\n').map(String::trim).filter(String::isNotEmpty)
            if (items.isEmpty()) proxy.remove(key) else proxy.put(key, JSONArray(items))
        }

        when (nextProtocol) {
            "tsubasa" -> {
                require(value("password").isNotBlank()) { "Tsubasa password is required" }
                writeStr("password", "password")
                writeBool("udp", "udp", keepFalse = true)
                writeInt("mtu", "mtu")
            }

            "trusttunnel" -> {
                writeStr("username", "username")
                writeStr("password", "password")
                writeStr("sni", "sni")
                writeList("alpn", "alpn")
                writeStr("client-fingerprint", "fingerprint")
                writeStr("fingerprint", "certFingerprint")
                writeBool("skip-cert-verify", "skipCertVerify")
                writeBool("udp", "udp", keepFalse = true)
                writeBool("quic", "quic")
                writeBool("health-check", "healthCheck")
                writeStr("congestion-controller", "cc")
                writeInt("cwnd", "cwnd")
                writeStr("bbr-profile", "bbrProfile")
                if (switched || value("ech") != old["ech"]) {
                    val echVal = value("ech").trim()
                    if (echVal.isEmpty()) {
                        proxy.remove("ech-opts")
                    } else {
                        proxy.put("ech-opts", JSONObject().put("enable", true).put("config", echVal))
                    }
                }
            }

            "sudoku" -> {
                require(value("key").trim().isNotEmpty()) { "Sudoku key is required" }
                writeStr("key", "key")
                writeStr("aead-method", "aeadMethod")
                writeStr("table-type", "tableType")
                writeStr("custom-table", "customTable")
                val paddingRate = value("paddingRate").trim()
                if (paddingRate.isNotEmpty()) {
                    val rate = paddingRate.toDouble()
                    require(rate.isFinite() && rate in 0.0..1.0) { "Padding rate must be 0..1" }
                    proxy.put("padding-rate", rate)
                } else {
                    proxy.remove("padding-rate")
                }
                proxy.remove("padding-min")
                proxy.remove("padding-max")
                writeStr("server-key", "serverKey")
                writeBool("enable-pure-downlink", "pureDownlink", keepFalse = true)
                val v2 = proxy.optString("server-key").isNotBlank()
                val mask = proxy.optJSONObject("httpmask")
                if (v2 || mask != null) {
                    if (listOf("httpMask", "httpMaskTls", "httpMaskHost").any { value(it) != old[it] }) {
                        val nested = mask ?: JSONObject()
                        nested.put("disable", !boolValue("httpMask"))
                        nested.put("tls", boolValue("httpMaskTls"))
                        nested.put("host", value("httpMaskHost").trim())
                        proxy.put("httpmask", nested)
                    }
                } else {
                    writeBool("http-mask", "httpMask", keepFalse = true)
                    writeBool("http-mask-tls", "httpMaskTls")
                    writeStr("http-mask-host", "httpMaskHost")
                }
                writeStr("http-mask-mode", "httpMaskMode")
                writeStr("path-root", "pathRoot")
                writeStr("multiplex", "multiplex")
            }

            "shadowquic" -> {
                writeStr("username", "username")
                writeStr("password", "password")
                writeStr("sni", "sni")
                writeList("alpn", "alpn")
                writeStr("congestion-controller", "cc")
                writeStr("bbr-profile", "bbrProfile")
                writeBool("zero-rtt", "zeroRtt")
                writeBool("udp-over-stream", "udpOverStream")
                writeBool("disable-mtu-discovery", "disableMtuDiscovery")
            }

            "masque" -> {
                require(value("privateKey").trim().isNotEmpty() && value("publicKey").trim().isNotEmpty()) {
                    "MASQUE private key and public key are required"
                }
                writeStr("private-key", "privateKey")
                writeStr("public-key", "publicKey")
                writeStr("network", "masqueNetwork")
                writeStr("ip", "ip")
                writeStr("ipv6", "ipv6")
                writeStr("uri", "uri")
                writeStr("sni", "sni")
                writeInt("mtu", "mtu")
                writeBool("skip-cert-verify", "skipCertVerify")
                writeBool("udp", "udp", keepFalse = true)
                writeStr("congestion-controller", "cc")
                writeInt("cwnd", "cwnd")
                writeStr("bbr-profile", "bbrProfile")
                writeBool("remote-dns-resolve", "remoteDns")
                writeList("dns", "dns")
                val networkVal = proxy.optString("network").trim().lowercase()
                if (networkVal != "h3-l4proxy" &&
                    proxy.optString("ip").isBlank() &&
                    proxy.optString("ipv6").isBlank()
                ) {
                    proxy.put("ip", "172.16.0.2/32")
                }
            }

            "snell" -> {
                require(value("psk").trim().isNotEmpty()) { "Snell PSK is required" }
                writeStr("psk", "psk")
                writeInt("version", "snellVersion")
                writeStr("mode", "snellMode")
                writeBool("udp", "udp")
                writeBool("reuse", "reuse")
                if (switched || value("snellObfs") != old["snellObfs"] || value("snellObfsHost") != old["snellObfsHost"]) {
                    val obfsMode = value("snellObfs").trim()
                    val obfsHost = value("snellObfsHost").trim()
                    if (obfsMode.isEmpty() && obfsHost.isEmpty()) {
                        proxy.remove("obfs-opts")
                    } else {
                        proxy.put("obfs-opts", JSONObject().apply {
                            if (obfsMode.isNotEmpty()) put("mode", obfsMode)
                            if (obfsHost.isNotEmpty()) put("host", obfsHost)
                        })
                    }
                }
            }

            "wireguard" -> {
                require(value("privateKey").trim().isNotEmpty() && value("publicKey").trim().isNotEmpty()) {
                    "AmneziaWG private key and public key are required"
                }
                writeStr("private-key", "privateKey")
                writeStr("public-key", "publicKey")
                writeStr("pre-shared-key", "awgPsk")
                writeStr("ip", "ip")
                writeStr("ipv6", "ipv6")
                writeInt("mtu", "mtu")
                writeBool("udp", "udp", keepFalse = true)
                writeBool("remote-dns-resolve", "remoteDns")
                writeList("dns", "dns")

                val awg = proxy.optJSONObject("amnezia-wg-option") ?: JSONObject()
                var awgTouched = switched
                fun writeAwgInt(k: String, field: String) {
                    val text = value(field).trim()
                    if (!switched && text == old[field]) return
                    awgTouched = true
                    if (text.isEmpty()) awg.remove(k) else awg.put(k, text.toInt())
                }
                fun writeAwgStr(k: String, field: String) {
                    val text = value(field).trim()
                    if (!switched && text == old[field]) return
                    awgTouched = true
                    if (text.isEmpty()) awg.remove(k) else awg.put(k, text)
                }
                writeAwgInt("jc", "awgJc")
                writeAwgInt("jmin", "awgJmin")
                writeAwgInt("jmax", "awgJmax")
                writeAwgInt("s1", "awgS1")
                writeAwgInt("s2", "awgS2")
                writeAwgStr("h1", "awgH1")
                writeAwgStr("h2", "awgH2")
                writeAwgStr("h3", "awgH3")
                writeAwgStr("h4", "awgH4")
                if (awgTouched) {
                    if (awg.length() == 0) proxy.remove("amnezia-wg-option")
                    else proxy.put("amnezia-wg-option", awg)
                }
            }

            "ssr" -> {
                require(value("password").trim().isNotEmpty()) { "ShadowsocksR password is required" }
                writeStr("password", "password")
                writeStr("cipher", "ssrCipher")
                writeStr("protocol", "ssrProtocol")
                writeStr("protocol-param", "ssrProtocolParam")
                writeStr("obfs", "ssrObfs")
                writeStr("obfs-param", "ssrObfsParam")
                writeBool("udp", "udp", keepFalse = true)
            }
        }
        return root.toString(2)
    }
}
