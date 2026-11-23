package io.nekohasekai.sagernet.fmt.tuic

import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.option
import io.nekohasekai.sagernet.fmt.proxyBoolean
import io.nekohasekai.sagernet.fmt.proxyDuration
import io.nekohasekai.sagernet.fmt.spkiPins
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import io.nekohasekai.sagernet.ktx.isIpAddress
import io.nekohasekai.sagernet.ktx.linkBuilder
import io.nekohasekai.sagernet.ktx.toLink
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.listByLineOrComma
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

fun parseTuic(url: String): TuicBean {
    val link = url.replaceFirst("tuic://", "https://").toHttpUrlOrNull()
        ?: error("Invalid TUIC link")
    return TuicBean().apply {
        name = link.fragment
        serverAddress = link.host
        serverPort = link.port
        if (link.encodedPassword.isEmpty() && ':' in link.username) {
            uuid = link.username.substringBefore(':')
            token = link.username.substringAfter(':')
        } else {
            uuid = link.username
            token = link.password
        }
        require(uuid.isNotBlank() && token.isNotEmpty()) { "TUIC v5 needs a UUID and password" }
        readOptions { names -> link.option(*names) }
        link.option("ip")?.takeIf(String::isNotBlank)?.let { useAddress(it) }
        applyDefaultValues()
    }
}

fun parseClashTuic(proxy: Map<String, Any?>): TuicBean = TuicBean().apply {
    val options = proxy.mapKeys { it.key.replace('-', '_') }
    fun value(key: String): String? = when (val entry = options[key.replace('-', '_')]) {
        is Iterable<*> -> entry.joinToString(",")
        else -> entry?.toString()
    }
    name = value("name")
    serverAddress = requireNotNull(value("server")) { "TUIC server is required" }
    serverPort = value("port")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: error("Invalid TUIC port")
    uuid = value("uuid")
    protocolVersion = if (uuid.isNullOrBlank() && value("token") != null) 4 else 5
    token = value("password") ?: value("token")
    readOptions { names -> names.firstNotNullOfOrNull(::value) }
    value("ip")?.takeIf(String::isNotBlank)?.let { useAddress(it) }
    applyDefaultValues()
}

internal fun parseSingBoxTuic(config: JSONObject): TuicBean? {
    val tls = config.optJSONObject("tls") ?: return null
    val known = setOf(
        "type", "tag", "server", "server_port", "uuid", "password", "congestion_control", "network",
        "udp_relay_mode", "udp_over_stream", "zero_rtt_handshake", "heartbeat", "initial_packet_size",
        "disable_path_mtu_discovery", "tls"
    )
    val knownTls = setOf("enabled", "server_name", "disable_sni", "insecure", "alpn", "certificate", "certificate_public_key_sha256")
    if (!tls.optBoolean("enabled") || config.keys().asSequence().any { it !in known } ||
        tls.keys().asSequence().any { it !in knownTls }) {
        return null
    }
    fun text(source: JSONObject, key: String, separator: String = ","): String? =
        if (!source.has(key) || source.isNull(key)) null else when (val value = source.get(key)) {
            is JSONArray -> (0 until value.length()).joinToString(separator) { value.getString(it) }
            else -> value.toString()
        }
    return TuicBean().apply {
        name = text(config, "tag")
        serverAddress = text(config, "server")
        serverPort = config.optInt("server_port")
        uuid = text(config, "uuid")
        token = text(config, "password")
        readOptions { names ->
            names.firstNotNullOfOrNull { field ->
                text(config, field) ?: text(tls, field, if (field == "certificate") "\n" else ",")
            }
        }
        applyDefaultValues()
    }
}

private fun TuicBean.useAddress(ip: String) {
    if (sni.isNullOrBlank() && !serverAddress.isIpAddress()) sni = serverAddress
    serverAddress = ip
}

private fun TuicBean.readOptions(get: (Array<out String>) -> String?) {
    fun option(vararg names: String) = get(names)
    sni = option("sni", "server_name", "peer")
    alpn = option("alpn")
    caText = option("certificate", "cert")
    congestionController = option("congestion_control", "congestion_controller", "congestion-controller")
        ?.lowercase()?.replace('-', '_')
    udpRelayMode = option("udp_relay_mode", "udp-relay-mode")?.lowercase()
    disableSNI = option("disable_sni", "disable-sni").proxyBoolean()
    allowInsecure = option("allow_insecure", "skip_cert_verify", "skip-cert-verify", "insecure", "allowInsecure").proxyBoolean()
    reduceRTT = option("zero_rtt_handshake", "reduce_rtt", "zero-rtt-handshake", "reduce-rtt").proxyBoolean()
    udpOverStream = option("udp_over_stream", "udp-over-stream").proxyBoolean()
    heartbeat = option("heartbeat")?.proxyDuration("s")
        ?: option("heartbeat_interval", "heartbeat-interval")?.proxyDuration("ms")
    network = option("network")
    initialPacketSize = option("initial_packet_size", "initial-packet-size")?.toIntOrNull()
    disablePathMtuDiscovery = option("disable_path_mtu_discovery", "disable-path-mtu-discovery").proxyBoolean()
    certificatePublicKeySha256 = option("certificate_public_key_sha256", "spki-sha256")
}

fun TuicBean.toUri(): String {
    val builder = linkBuilder().username(uuid).password(token).host(serverAddress).port(serverPort)
    builder.addQueryParameter("congestion_control", congestionController)
    if (udpOverStream) {
        builder.addQueryParameter("udp_over_stream", "1")
    } else {
        builder.addQueryParameter("udp_relay_mode", udpRelayMode)
    }
    if (sni.isNotBlank()) builder.addQueryParameter("sni", sni)
    if (alpn.isNotBlank()) builder.addQueryParameter("alpn", alpn)
    if (caText.isNotBlank()) builder.addQueryParameter("cert", caText)
    if (certificatePublicKeySha256.isNotBlank()) {
        builder.addQueryParameter("spki-sha256", certificatePublicKeySha256.spkiPins().joinToString(","))
    }
    if (allowInsecure) builder.addQueryParameter("allow_insecure", "1")
    if (disableSNI) builder.addQueryParameter("disable_sni", "1")
    if (reduceRTT) builder.addQueryParameter("zero_rtt_handshake", "1")
    if (heartbeat.isNotBlank()) builder.addQueryParameter("heartbeat", heartbeat)
    if (network.isNotBlank()) builder.addQueryParameter("network", network)
    if (initialPacketSize != 0) builder.addQueryParameter("initial_packet_size", initialPacketSize.toString())
    if (disablePathMtuDiscovery) builder.addQueryParameter("disable_path_mtu_discovery", "1")
    if (name.isNotBlank()) builder.fragment(name)
    return builder.toLink("tuic")
}

fun buildSingBoxOutboundTuicBean(
    bean: TuicBean, globalAllowInsecure: Boolean = DataStore.globalAllowInsecure
): SingBoxOptions.Outbound_TUICOptions {
    require(bean.protocolVersion == 5) { "TUIC v4 profiles require a TUIC v5 server and credentials" }
    require(bean.initialPacketSize == 0 || bean.initialPacketSize in 1200..65527) {
        "The QUIC initial packet size must be between 1200 and 65527 bytes"
    }
    return SingBoxOptions.Outbound_TUICOptions().apply {
        type = "tuic"
        server = bean.serverAddress
        server_port = bean.serverPort
        uuid = bean.uuid
        password = bean.token
        congestion_control = bean.congestionController
        udp_over_stream = bean.udpOverStream.takeIf { it }
        if (!bean.udpOverStream) udp_relay_mode = bean.udpRelayMode
        zero_rtt_handshake = bean.reduceRTT
        heartbeat = bean.heartbeat.takeIf(String::isNotBlank)?.proxyDuration("s")
        network = bean.network.takeIf(String::isNotBlank)
        initial_packet_size = bean.initialPacketSize.takeIf { it != 0 }
        disable_path_mtu_discovery = bean.disablePathMtuDiscovery.takeIf { it }
        tls = SingBoxOptions.OutboundTLSOptions().apply {
            server_name = bean.sni.takeIf(String::isNotBlank)
            alpn = bean.alpn.listByLineOrComma().takeIf(List<String>::isNotEmpty)
            certificate = bean.caText.takeIf(String::isNotBlank)
            certificate_public_key_sha256 = bean.certificatePublicKeySha256.spkiPins().takeIf(List<String>::isNotEmpty)
            disable_sni = bean.disableSNI
            insecure = bean.allowInsecure || globalAllowInsecure
            enabled = true
        }
    }
}
