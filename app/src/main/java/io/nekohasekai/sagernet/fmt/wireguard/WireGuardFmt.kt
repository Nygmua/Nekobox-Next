package io.nekohasekai.sagernet.fmt.wireguard

import io.nekohasekai.sagernet.fmt.AbstractBean
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import moe.matsuri.nb4a.SingBoxOptions.CustomSingBoxOption
import moe.matsuri.nb4a.proxy.config.ConfigBean
import moe.matsuri.nb4a.utils.listByLineOrComma
import okio.ByteString.Companion.decodeBase64
import org.json.JSONArray
import org.json.JSONObject

fun buildSingBoxOutboundWireguardBean(bean: WireGuardBean): CustomSingBoxOption =
    CustomSingBoxOption(wireGuardEndpoint(bean, listOf(bean)).toString())

private fun wireGuardEndpoint(interfaceBean: WireGuardBean, peers: List<WireGuardBean>): JSONObject {
    require(interfaceBean.listenPort in 0..65535) { "Invalid WireGuard listen port" }
    val addresses = interfaceBean.localAddress.listByLineOrComma()
    require(addresses.isNotEmpty()) { "WireGuard local address is required" }
    require(interfaceBean.privateKey.isNotBlank()) { "WireGuard private key is required" }
    return JSONObject().apply {
        put("type", "wireguard")
        put("address", JSONArray(addresses))
        put("private_key", interfaceBean.privateKey.trim())
        if (interfaceBean.mtu > 0) put("mtu", interfaceBean.mtu)
        if (interfaceBean.listenPort > 0) put("listen_port", interfaceBean.listenPort)
        put("peers", JSONArray(peers.map(::wireGuardPeer)))
    }
}

private fun wireGuardPeer(bean: WireGuardBean): JSONObject {
    val allowed = bean.allowedIPs.listByLineOrComma()
    require(allowed.isNotEmpty()) { "WireGuard peer needs at least one allowed IP range" }
    require(bean.persistentKeepalive in 0..65535) { "Invalid WireGuard keepalive interval" }
    require(bean.serverPort in 1..65535 && bean.peerPublicKey.isNotBlank()) {
        "WireGuard peer needs an endpoint port and public key"
    }
    return JSONObject().apply {
        put("address", bean.serverAddress)
        put("port", bean.serverPort)
        put("public_key", bean.peerPublicKey.trim())
        put("allowed_ips", JSONArray(allowed))
        if (bean.peerPreSharedKey.isNotBlank()) put("pre_shared_key", bean.peerPreSharedKey.trim())
        if (bean.persistentKeepalive > 0) put("persistent_keepalive_interval", bean.persistentKeepalive)
        if (bean.reserved.isNotBlank()) put("reserved", JSONArray(reservedBytes(bean.reserved)))
    }
}

private fun reservedBytes(value: String): List<Int> {
    val parts = value.trim().removeSurrounding("[", "]").listByLineOrComma()
    if (parts.size == 3) {
        return parts.map { part ->
            part.toIntOrNull()?.takeIf { it in 0..255 } ?: error("Invalid WireGuard reserved byte")
        }
    }
    val decoded = value.trim().decodeBase64()
    require(decoded?.size == 3) { "WireGuard reserved data must contain three bytes" }
    return decoded.toByteArray().map { it.toInt() and 0xff }
}

fun parseClashWireGuard(proxy: Map<String, Any?>): AbstractBean {
    val base = WireGuardBean().apply {
        name = proxy["name"]?.toString()
        privateKey = proxy["private-key"]?.toString()
        localAddress = listOfNotNull(proxy["ip"], proxy["ipv6"]).joinToString(",") {
            val ip = it.toString().trim()
            if ('/' in ip) ip else if (':' in ip) "$ip/128" else "$ip/32"
        }
        mtu = proxy["mtu"]?.toString()?.toIntOrNull()
        listenPort = proxy["listen-port"]?.toString()?.toIntOrNull()
        applyDefaultValues()
    }
    val peers = (proxy["peers"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
        .ifEmpty { listOf(proxy) }.map { peer ->
            fun value(key: String): String? = when (val field = peer[key]) {
                is Iterable<*> -> field.joinToString(",")
                else -> field?.toString()
            }
            base.clone().apply {
                serverAddress = requireNotNull(value("server")) { "WireGuard peer server is required" }
                serverPort = value("port")?.toIntOrNull() ?: 51820
                peerPublicKey = value("public-key")
                peerPreSharedKey = value("pre-shared-key")
                persistentKeepalive = value("persistent-keepalive")?.toIntOrNull()
                allowedIPs = value("allowed-ips")
                reserved = value("reserved") ?: proxy["reserved"]?.let {
                    if (it is Iterable<*>) it.joinToString(",") else it.toString()
                }
                applyDefaultValues()
            }
        }
    if (peers.size == 1) return peers.single()
    return ConfigBean().apply {
        type = 1
        name = base.name
        serverAddress = peers.first().serverAddress
        serverPort = peers.first().serverPort
        config = wireGuardEndpoint(base, peers).toString(2)
        applyDefaultValues()
    }
}
