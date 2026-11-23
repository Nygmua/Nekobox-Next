package io.nekohasekai.sagernet.fmt.xray

import io.nekohasekai.sagernet.fmt.proxyBoolean
import moe.matsuri.nb4a.proxy.config.ConfigBean
import org.json.JSONArray
import org.json.JSONObject

private val xhttpFields = mapOf(
    "path" to "path", "host" to "host", "mode" to "mode", "headers" to "headers",
    "no-grpc-header" to "noGRPCHeader", "x-padding-bytes" to "xPaddingBytes",
    "x-padding-obfs-mode" to "xPaddingObfsMode", "x-padding-key" to "xPaddingKey",
    "x-padding-header" to "xPaddingHeader", "x-padding-placement" to "xPaddingPlacement",
    "x-padding-method" to "xPaddingMethod", "uplink-http-method" to "uplinkHTTPMethod",
    "session-placement" to "sessionIDPlacement", "session-key" to "sessionIDKey",
    "session-table" to "sessionIDTable", "session-length" to "sessionIDLength",
    "seq-placement" to "seqPlacement", "seq-key" to "seqKey",
    "uplink-data-placement" to "uplinkDataPlacement", "uplink-data-key" to "uplinkDataKey",
    "uplink-chunk-size" to "uplinkChunkSize", "sc-max-each-post-bytes" to "scMaxEachPostBytes",
    "sc-min-posts-interval-ms" to "scMinPostsIntervalMs"
)

private val xmuxFields = mapOf(
    "max-concurrency" to "maxConcurrency", "max-connections" to "maxConnections",
    "c-max-reuse-times" to "cMaxReuseTimes", "h-max-request-times" to "hMaxRequestTimes",
    "h-max-reusable-secs" to "hMaxReusableSecs", "h-keep-alive-period" to "hKeepAlivePeriod"
)

internal fun parseMihomoXrayProfile(proxy: Map<String, Any?>, fingerprint: String): ConfigBean? {
    if (proxy["type"] != "vless") return null
    val network = proxy["network"]?.toString()?.lowercase().orEmpty()
    val encryption = proxy["encryption"]?.toString()?.ifBlank { "none" } ?: "none"
    if (network != "xhttp" && encryption == "none") return null

    val host = proxy["server"]?.toString()?.takeIf(String::isNotBlank) ?: error("Missing VLESS server")
    val port = proxy["port"]?.toString()?.toIntOrNull()?.takeIf { it in 1..65535 } ?: error("Invalid VLESS port")
    val id = proxy["uuid"]?.toString()?.takeIf(String::isNotBlank) ?: error("Missing VLESS UUID")
    val stream = mihomoStream(proxy, network.ifBlank { "tcp" }, fingerprint)
    val settings = JSONObject().put("address", host).put("port", port).put("id", id).put("encryption", encryption)
    proxy["flow"]?.toString()?.takeIf(String::isNotBlank)?.let { settings.put("flow", it) }
    val outbound = JSONObject().put("protocol", "vless").put("settings", settings).put("streamSettings", stream)
    proxy["name"]?.toString()?.let { outbound.put("tag", it) }
    return xrayProfile(JSONObject().put("type", "xray").put("outbound", outbound).toString())
}

private fun mihomoStream(
    proxy: Map<*, *>, transport: String, fallbackFingerprint: String, allowDownload: Boolean = true,
): JSONObject {
    val stream = JSONObject().put("network", transport)
    val reality = proxy["reality-opts"] as? Map<*, *>
    val serverName = proxy["servername"] ?: proxy["sni"]
    val fingerprint = proxy["client-fingerprint"]?.toString()?.ifBlank { fallbackFingerprint } ?: fallbackFingerprint
    if (reality?.get("public-key") != null) {
        stream.put("security", "reality")
        stream.put("realitySettings", JSONObject().apply {
            put("password", reality["public-key"])
            put("shortId", reality["short-id"])
            put("serverName", serverName)
            put("fingerprint", fingerprint.ifBlank { "chrome" })
        })
    } else if (proxy["tls"]?.toString().proxyBoolean() == true) {
        stream.put("security", "tls")
        stream.put("tlsSettings", JSONObject().apply {
            put("serverName", serverName)
            if (fingerprint.isNotBlank()) put("fingerprint", fingerprint)
            (proxy["alpn"] as? List<*>)?.let { put("alpn", JSONArray(it)) }
            (proxy["ech-opts"] as? Map<*, *>)?.get("config")?.let { put("echConfigList", it) }
        })
    }
    when (transport) {
        "xhttp" -> {
            val options = proxy["xhttp-opts"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val xhttp = options.mappedFields(xhttpFields.filterKeys { it in setOf("host", "path", "mode") })
            val advanced = options.mappedFields(xhttpFields.filterKeys { it !in setOf("host", "path", "mode") })
            (options["reuse-settings"] as? Map<*, *>)?.let { advanced.put("xmux", it.mappedFields(xmuxFields)) }
            if (allowDownload) {
                (options["download-settings"] as? Map<*, *>)?.let { download ->
                    val child = mihomoStream(download, "xhttp", fallbackFingerprint, allowDownload = false)
                    child.put("address", download["server"])
                    child.put("port", download["port"])
                    advanced.put("downloadSettings", child)
                }
            }
            if (advanced.length() != 0) xhttp.put("extra", advanced)
            stream.put("xhttpSettings", xhttp)
        }
        "ws", "httpupgrade" -> {
            val options = proxy["ws-opts"] as? Map<*, *> ?: emptyMap<Any, Any>()
            val ws = options.mappedFields(mapOf("path" to "path", "headers" to "headers"))
            stream.put("${transport}Settings", ws)
        }
        "grpc" -> {
            val options = proxy["grpc-opts"] as? Map<*, *>
            stream.put("grpcSettings", JSONObject().put("serviceName", options?.get("grpc-service-name")))
        }
        "raw", "tcp" -> Unit
        else -> error("Unsupported transport for encrypted VLESS")
    }
    return stream
}

private fun Map<*, *>.mappedFields(mapping: Map<String, String>): JSONObject =
    JSONObject().apply {
        for ((source, target) in mapping) {
            this@mappedFields[source]?.let { put(target, JSONObject.wrap(it)) }
        }
    }
