package io.nekohasekai.sagernet.fmt.hysteria

import io.nekohasekai.sagernet.fmt.option
import io.nekohasekai.sagernet.fmt.proxyBoolean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private val portRangePattern = Regex("([0-9]+)(?:[-:]([0-9]+))?")
private val pinSHA256Pattern = Regex("[0-9a-f]{64}")

internal fun String.normalizedHysteria2Pin(): String {
    val input = trim()
    if (input.isEmpty()) return ""
    val pin = input.replace(":", "").replace("-", "").lowercase()
    require(pinSHA256Pattern.matches(pin)) { "Hysteria 2 pinSHA256 must contain 64 hexadecimal digits" }
    return pin
}

internal fun normalizedHysteriaPortRanges(ports: String): List<String> =
    ports.split(',', '\n').filter(String::isNotBlank).also {
        require(it.isNotEmpty()) { "At least one Hysteria server port is required" }
    }.map { raw ->
        val range = portRangePattern.matchEntire(raw.trim()) ?: error("Invalid Hysteria port range")
        val first = range.groupValues[1].toIntOrNull() ?: error("Invalid Hysteria port")
        val last = range.groups[2]?.value?.toIntOrNull() ?: first
        require(first in 1..65535 && last in first..65535) { "Invalid Hysteria port range" }
        "$first:$last"
    }

// OkHttp requires a single authority port. Retain the original list for QUIC
// while giving OkHttp one valid port to decode the host and user information.
fun parseHysteria2(url: String): HysteriaBean {
    val rest = url.substringAfter("://", "")
    val end = rest.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) rest.length else it }
    val authority = rest.substring(0, end)
    val hostAndPort = authority.substringAfterLast('@')
    val portSeparator = hostAndPort.lastIndexOf(':')
    val authorityPorts = if (portSeparator > hostAndPort.lastIndexOf(']')) {
        hostAndPort.substring(portSeparator + 1)
    } else ""
    val normalized = if (authorityPorts.contains(',') || authorityPorts.contains('-')) {
        val first = normalizedHysteriaPortRanges(authorityPorts).first().substringBefore(':')
        authority.dropLast(authorityPorts.length) + first + rest.substring(end)
    } else rest
    val link = "https://$normalized".toHttpUrlOrNull() ?: error("Invalid Hysteria 2 link")
    return HysteriaBean().apply {
        protocolVersion = 2
        serverAddress = link.host
        serverPorts = link.option("mport", "ports") ?: authorityPorts.ifBlank { link.port.toString() }
        normalizedHysteriaPortRanges(serverPorts)
        authPayload = if (link.encodedPassword.isNotEmpty()) {
            "${link.username}:${link.password}"
        } else {
            link.username
        }
        name = link.fragment
        readHysteria2Options { names -> link.option(*names) }
        applyDefaultValues()
    }
}

fun parseClashHysteria2(proxy: Map<String, Any?>): HysteriaBean = HysteriaBean().apply {
    val options = proxy.mapKeys { it.key.replace('-', '_') }
    fun value(key: String): String? = when (val entry = options[key.replace('-', '_')]) {
        is Iterable<*> -> entry.joinToString(",")
        else -> entry?.toString()
    }
    protocolVersion = 2
    name = value("name")
    serverAddress = requireNotNull(value("server")) { "Hysteria 2 server is required" }
    serverPorts = value("ports") ?: value("port") ?: "443"
    normalizedHysteriaPortRanges(serverPorts)
    authPayload = value("password")
    readHysteria2Options { names -> names.firstNotNullOfOrNull(::value) }
    applyDefaultValues()
}

private fun HysteriaBean.readHysteria2Options(get: (Array<out String>) -> String?) {
    fun option(vararg names: String) = get(names)
    fun number(vararg names: String) = get(names)?.trim()?.substringBefore(' ')?.removeSuffix("s")?.toIntOrNull()
    sni = option("sni", "peer")
    alpn = option("alpn")
    caText = option("cert", "certificate")
    allowInsecure = option("insecure", "allow_insecure", "allowInsecure", "skip-cert-verify").proxyBoolean()
    uploadMbps = number("upmbps", "up_mbps", "up")
    downloadMbps = number("downmbps", "down_mbps", "down")
    hopInterval = number("hop-interval", "hop_interval")
    hopIntervalMax = number("hop-interval-max", "hop_interval_max")
    obfuscation = option("obfs-password", "obfs_password")
    obfsType = option("obfs")?.lowercase()?.also {
        require(it in listOf("", "salamander", "gecko")) { "Unknown Hysteria 2 obfuscation type" }
    }
    geckoMinPacketSize = number("obfs-gecko-min-packet-size", "gecko_min_packet_size")
    geckoMaxPacketSize = number("obfs-gecko-max-packet-size", "gecko_max_packet_size")
    bbrProfile = option("bbr-profile", "bbr_profile")
    network = option("network")
    certificatePublicKeySha256 = option("spki-sha256", "certificate_public_key_sha256")
    pinSHA256 = option("pinSHA256", "pin-sha256", "pin_sha256").orEmpty().normalizedHysteria2Pin()
    echConfig = option("ech")
    disableMtuDiscovery = option("disable-path-mtu-discovery", "disable_path_mtu_discovery").proxyBoolean()
    streamReceiveWindow = number("stream-receive-window", "stream_receive_window")
    connectionReceiveWindow = number("connection-receive-window", "connection_receive_window")
}
