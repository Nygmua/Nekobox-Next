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
        val protocols = arrayOf("trusttunnel", "sudoku", "shadowquic", "masque", "snell")
        val congestionControls = arrayOf("", "bbr", "cubic", "new_reno")
        val sudokuAeadMethods = arrayOf("aes-128-gcm", "chacha20-poly1305", "none")
        val sudokuTableTypes = arrayOf("prefer_ascii", "prefer_entropy")
        val sudokuMaskModes = arrayOf("legacy", "stream", "poll", "auto", "ws")
        val sudokuMuxModes = arrayOf("off", "auto", "on")
        val snellVersions = arrayOf("4", "5", "6", "3", "2", "1")
        val snellObfsModes = arrayOf("", "http", "tls")

        fun newConfig(protocol: String = "trusttunnel"): String {
            require(protocol in protocols)
            val proxy = JSONObject().put("type", protocol).put("port", 443)
            when (protocol) {
                "trusttunnel" -> proxy.put("udp", true)
                "sudoku" -> proxy.put("aead-method", "aes-128-gcm")
                    .put("table-type", "prefer_ascii")
                    .put("padding-min", 5)
                    .put("padding-max", 15)
                    .put("enable-pure-downlink", true)
                "shadowquic" -> proxy.put("alpn", JSONArray(listOf("h3")))
                "masque" -> proxy.put("mtu", 1280).put("udp", true)
                "snell" -> proxy.put("version", 4).put("udp", true)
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
        return mapOf(
            "protocol" to protocol,
            "server" to proxy.optString("server"),
            "port" to proxy.optInt("port", 443).toString(),
            "username" to proxy.optString("username"),
            "password" to proxy.optString("password"),
            "key" to proxy.optString("key"),
            "psk" to proxy.optString("psk"),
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
            "paddingMin" to if (proxy.has("padding-min")) proxy.optInt("padding-min", 5).toString() else "5",
            "paddingMax" to if (proxy.has("padding-max")) proxy.optInt("padding-max", 15).toString() else "15",
            "pureDownlink" to proxy.optBoolean("enable-pure-downlink", true).toString(),
            "httpMask" to proxy.optBoolean("http-mask", false).toString(),
            "httpMaskMode" to proxy.optString("http-mask-mode", "legacy").ifBlank { "legacy" },
            "httpMaskTls" to proxy.optBoolean("http-mask-tls", false).toString(),
            "httpMaskHost" to proxy.optString("http-mask-host"),
            "pathRoot" to proxy.optString("path-root"),
            "multiplex" to proxy.optString("multiplex", "off").ifBlank { "off" },
            "ip" to proxy.optString("ip"),
            "ipv6" to proxy.optString("ipv6"),
            "uri" to proxy.optString("uri"),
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
                writeInt("padding-min", "paddingMin", allowZero = true)
                writeInt("padding-max", "paddingMax", allowZero = true)
                writeBool("enable-pure-downlink", "pureDownlink", keepFalse = true)
                writeBool("http-mask", "httpMask")
                writeStr("http-mask-mode", "httpMaskMode")
                writeBool("http-mask-tls", "httpMaskTls")
                writeStr("http-mask-host", "httpMaskHost")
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
                writeStr("ip", "ip")
                writeStr("ipv6", "ipv6")
                writeStr("uri", "uri")
                writeStr("sni", "sni")
                writeInt("mtu", "mtu")
                writeBool("skip-cert-verify", "skipCertVerify")
                writeBool("udp", "udp", keepFalse = true)
                writeStr("congestion-controller", "cc")
                writeBool("remote-dns-resolve", "remoteDns")
                writeList("dns", "dns")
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
        }
        return root.toString(2)
    }
}
