package io.nekohasekai.sagernet.fmt.xray

import org.json.JSONObject

/** Edits one Xray server/account in place so unexposed JSON fields survive. */
internal class XrayProfileForm private constructor(
    private val root: JSONObject,
    private val outbound: JSONObject,
    private val server: JSONObject,
    private val account: JSONObject,
    private val stream: JSONObject,
) {
    companion object {
        val protocols = arrayOf("vless", "vmess", "trojan")
        val networks = arrayOf("raw", "xhttp", "ws", "grpc", "httpupgrade", "kcp")
        val securityModes = arrayOf("tls", "reality", "none")

        fun newConfig(protocol: String = "vless"): String {
            require(protocol in protocols)
            val settings = JSONObject().put("port", 443)
            if (protocol == "vless") settings.put("encryption", "none")
            if (protocol == "vmess") settings.put("security", "auto")
            return JSONObject().put("type", "xray").put(
                "outbound", JSONObject().put("protocol", protocol).put("settings", settings)
                    .put("streamSettings", JSONObject().put("network", "xhttp").put("security", "tls"))
            ).toString()
        }

        fun open(config: String): XrayProfileForm? = runCatching {
            val root = JSONObject(config)
            require(root.optString("type") == "xray")
            val outbound = root.getJSONObject("outbound")
            val protocol = outbound.getString("protocol")
            require(protocol in protocols)
            val settings = outbound.getJSONObject("settings")
            val server = settings.singleEntry("vnext") ?: settings.singleEntry("servers") ?: settings
            val account = server.singleEntry("users") ?: server
            val stream = outbound.optJSONObject("streamSettings") ?: JSONObject()
            require(network(stream.optString("method", stream.optString("network"))) in networks)
            require(stream.optString("security", "none").ifBlank { "none" } in securityModes)
            XrayProfileForm(root, outbound, server, account, stream)
        }.getOrNull()

        private fun JSONObject.singleEntry(key: String): JSONObject? {
            if (!has(key)) return null
            val entries = getJSONArray(key)
            require(entries.length() == 1)
            return entries.getJSONObject(0)
        }

        private fun network(value: String) = when (value) {
            "", "tcp" -> "raw"
            "splithttp" -> "xhttp"
            "websocket" -> "ws"
            "mkcp" -> "kcp"
            else -> value
        }
    }

    val protocol: String get() = outbound.getString("protocol")

    private fun transportOptions(network: String): JSONObject? = when (network) {
        "xhttp" -> stream.optJSONObject("xhttpSettings") ?: stream.optJSONObject("splithttpSettings")
        "ws" -> stream.optJSONObject("wsSettings")
        "grpc" -> stream.optJSONObject("grpcSettings")
        "httpupgrade" -> stream.optJSONObject("httpupgradeSettings")
        "kcp" -> stream.optJSONObject("kcpSettings")
        else -> null
    }

    private fun JSONObject.xhttpExtra(): String {
        optJSONObject("extra")?.let { return it.toString(2) }
        val extra = JSONObject()
        for (key in keys()) {
            if (key !in setOf("host", "path", "mode", "extra")) extra.put(key, get(key))
        }
        return if (extra.length() == 0) "" else extra.toString(2)
    }

    fun fields(): Map<String, String> {
        val transport = network(stream.optString("method", stream.optString("network")))
        val security = stream.optString("security", "none").ifBlank { "none" }
        val transportOptions = transportOptions(transport) ?: JSONObject()
        val tls = stream.optJSONObject("tlsSettings") ?: JSONObject()
        val reality = stream.optJSONObject("realitySettings") ?: JSONObject()
        val securityOptions = if (security == "reality") reality else tls
        return mapOf(
            "protocol" to protocol,
            "address" to server.optString("address"),
            "port" to server.optInt("port", 443).toString(),
            "credential" to account.optString(if (protocol == "trojan") "password" else "id"),
            "flow" to account.optString("flow"),
            "encryption" to account.optString("encryption", "none"),
            "cipher" to account.optString("security", "auto"),
            "network" to transport,
            "security" to security,
            "host" to transportOptions.optString("host", transportOptions.optJSONObject("headers")?.optString("Host").orEmpty()),
            "path" to transportOptions.optString(if (transport == "grpc") "serviceName" else "path"),
            "authority" to transportOptions.optString("authority"),
            "mode" to transportOptions.optString("mode", "auto").ifBlank { "auto" },
            "extra" to if (transport == "xhttp") transportOptions.xhttpExtra() else "",
            "mtu" to transportOptions.optString("mtu"),
            "tti" to transportOptions.optString("tti"),
            "sni" to securityOptions.optString("serverName"),
            "fingerprint" to securityOptions.optString("fingerprint"),
            "alpn" to (tls.optJSONArray("alpn")?.let { values ->
                (0 until values.length()).joinToString(",") { values.getString(it) }
            } ?: tls.optString("alpn")),
            "pins" to tls.optString("pinnedPeerCertSha256"),
            "verifyNames" to tls.optString("verifyPeerCertByName"),
            "ech" to tls.optString("echConfigList"),
            "publicKey" to reality.optString("password", reality.optString("publicKey")),
            "shortId" to reality.optString("shortId"),
            "spiderX" to reality.optString("spiderX"),
            "mldsa" to reality.optString("mldsa65Verify"),
            "finalMask" to stream.optJSONObject("finalmask")?.toString(2).orEmpty(),
        )
    }

    fun update(values: Map<String, String>): String {
        val old = fields()
        fun value(key: String) = values[key] ?: old.getValue(key)
        fun write(target: JSONObject, key: String, field: String, replace: Boolean = false) {
            val text = value(field)
            if (!replace && text == old[field]) return
            if (text.isBlank()) target.remove(key) else target.put(key, text)
        }
        fun number(target: JSONObject, key: String, field: String, replace: Boolean) {
            if (!replace && value(field) == old[field]) return
            val text = value(field).trim()
            if (text.isEmpty()) target.remove(key) else target.put(key, text.toInt())
        }
        fun json(target: JSONObject, key: String, field: String, replace: Boolean = false) {
            if (!replace && value(field) == old[field]) return
            val text = value(field).trim()
            if (text.isEmpty()) target.remove(key) else target.put(key, JSONObject(text))
        }
        require(value("address").isNotBlank() && value("credential").isNotEmpty())
        val port = value("port").toIntOrNull()
        require(port != null && port in 1..65535)
        val nextProtocol = value("protocol")
        require(nextProtocol in protocols)
        if (nextProtocol != protocol) {
            require(server === account && server === outbound.getJSONObject("settings"))
            for (key in listOf("id", "password", "flow", "encryption", "security")) account.remove(key)
            outbound.put("protocol", nextProtocol)
        }
        val switchedProtocol = nextProtocol != old["protocol"]
        write(server, "address", "address")
        if (value("port") != old["port"] || !server.has("port")) server.put("port", port)
        write(account, if (nextProtocol == "trojan") "password" else "id", "credential", switchedProtocol)
        if (nextProtocol == "vless") {
            write(account, "flow", "flow", switchedProtocol)
            account.put("encryption", value("encryption").ifBlank { "none" })
        }
        if (nextProtocol == "vmess") account.put("security", value("cipher").ifBlank { "auto" })

        val nextNetwork = value("network")
        require(nextNetwork in networks)
        val switchedNetwork = nextNetwork != old["network"]
        if (switchedNetwork) {
            stream.remove("method")
            stream.put("network", nextNetwork)
        }
        if (nextNetwork != "raw") {
            val options = transportOptions(nextNetwork) ?: JSONObject().also { stream.put("${nextNetwork}Settings", it) }
            when (nextNetwork) {
                "grpc" -> {
                    write(options, "serviceName", "path", switchedNetwork)
                    write(options, "authority", "authority", switchedNetwork)
                }
                "kcp" -> {
                    number(options, "mtu", "mtu", switchedNetwork)
                    number(options, "tti", "tti", switchedNetwork)
                }
                else -> {
                    if (nextNetwork == "ws" && value("host") != old["host"]) {
                        options.optJSONObject("headers")?.remove("Host")
                    }
                    write(options, "host", "host", switchedNetwork)
                    write(options, "path", "path", switchedNetwork)
                    if (nextNetwork == "xhttp") {
                        write(options, "mode", "mode", switchedNetwork)
                        if (switchedNetwork || value("extra") != old["extra"]) {
                            options.keys().asSequence().filter { it !in setOf("host", "path", "mode", "extra") }
                                .toList().forEach(options::remove)
                        }
                        json(options, "extra", "extra", switchedNetwork)
                    }
                }
            }
        }
        json(stream, "finalmask", "finalMask")

        val security = value("security")
        require(security in securityModes)
        val switchedSecurity = security != old["security"]
        if (switchedSecurity) stream.put("security", security)
        if (security != "none") {
            val key = if (security == "tls") "tlsSettings" else "realitySettings"
            val options = stream.optJSONObject(key) ?: JSONObject().also { stream.put(key, it) }
            write(options, "serverName", "sni", switchedSecurity)
            write(options, "fingerprint", "fingerprint", switchedSecurity)
            if (security == "tls") {
                if (switchedSecurity || value("alpn") != old["alpn"]) {
                    val alpn = value("alpn").split(',', '\n').map(String::trim).filter(String::isNotEmpty)
                    if (alpn.isEmpty()) options.remove("alpn") else options.put("alpn", org.json.JSONArray(alpn))
                }
                write(options, "pinnedPeerCertSha256", "pins", switchedSecurity)
                write(options, "verifyPeerCertByName", "verifyNames", switchedSecurity)
                write(options, "echConfigList", "ech", switchedSecurity)
            } else {
                if (switchedSecurity || value("publicKey") != old["publicKey"]) options.remove("publicKey")
                write(options, "password", "publicKey", switchedSecurity)
                write(options, "shortId", "shortId", switchedSecurity)
                write(options, "spiderX", "spiderX", switchedSecurity)
                write(options, "mldsa65Verify", "mldsa", switchedSecurity)
            }
        }
        outbound.put("streamSettings", stream)
        return root.toString(2)
    }
}
