package io.nekohasekai.sagernet.fmt.hysteria

import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.LOCALHOST
import io.nekohasekai.sagernet.fmt.echConfigBase64
import io.nekohasekai.sagernet.fmt.spkiPins
import io.nekohasekai.sagernet.ktx.*
import moe.matsuri.nb4a.SingBoxOptions
import moe.matsuri.nb4a.utils.listByLineOrComma
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.File


// hysteria://host:port?auth=123456&peer=sni.domain&insecure=1|0&upmbps=100&downmbps=100&alpn=hysteria&obfs=xplus&obfsParam=123456#remarks
fun parseHysteria1(url: String): HysteriaBean {
    val link = url.replace("hysteria://", "https://").toHttpUrlOrNull() ?: error(
        "Invalid Hysteria link"
    )
    return HysteriaBean().apply {
        protocolVersion = 1
        serverAddress = link.host
        serverPorts = link.port.toString()
        name = link.fragment

        link.queryParameter("mport")?.also {
            serverPorts = it
        }
        link.queryParameter("peer")?.also {
            sni = it
        }
        link.queryParameter("auth")?.takeIf { it.isNotBlank() }?.also {
            authPayloadType = HysteriaBean.TYPE_STRING
            authPayload = it
        }
        link.queryParameter("insecure")?.also {
            allowInsecure = it == "1" || it == "true"
        }
        link.queryParameter("upmbps")?.also {
            uploadMbps = it.toIntOrNull() ?: uploadMbps
        }
        link.queryParameter("downmbps")?.also {
            downloadMbps = it.toIntOrNull() ?: downloadMbps
        }
        link.queryParameter("alpn")?.also {
            alpn = it
        }
        link.queryParameter("obfsParam")?.also {
            obfuscation = it
        }
        link.queryParameter("protocol")?.also {
            when (it) {
                "faketcp" -> {
                    protocol = HysteriaBean.PROTOCOL_FAKETCP
                }

                "wechat-video" -> {
                    protocol = HysteriaBean.PROTOCOL_WECHAT_VIDEO
                }
            }
        }
    }
}

fun HysteriaBean.toUri(): String {
    var un = ""
    var pw = ""
    if (protocolVersion == 2) {
        if (authPayload.contains(":")) {
            un = authPayload.substringBefore(":")
            pw = authPayload.substringAfter(":")
        } else {
            un = authPayload
        }
    }
    //
    val builder = linkBuilder()
        .host(serverAddress)
        .port(getFirstPort(serverPorts))
        .username(un)
        .password(pw)
    if (serverPorts.trim().toIntOrNull() == null) {
        builder.addQueryParameter("mport", serverPorts)
    }
    if (name.isNotBlank()) {
        builder.fragment(name)
    }
    if (allowInsecure) {
        builder.addQueryParameter("insecure", "1")
    }
    if (protocolVersion == 1) {
        if (sni.isNotBlank()) {
            builder.addQueryParameter("peer", sni)
        }
        if (authPayload.isNotBlank()) {
            builder.addQueryParameter("auth", authPayload)
        }
        builder.addQueryParameter("upmbps", "$uploadMbps")
        builder.addQueryParameter("downmbps", "$downloadMbps")
        if (alpn.isNotBlank()) {
            builder.addQueryParameter("alpn", alpn)
        }
        if (obfuscation.isNotBlank()) {
            builder.addQueryParameter("obfs", "xplus")
            builder.addQueryParameter("obfsParam", obfuscation)
        }
        when (protocol) {
            HysteriaBean.PROTOCOL_FAKETCP -> {
                builder.addQueryParameter("protocol", "faketcp")
            }

            HysteriaBean.PROTOCOL_WECHAT_VIDEO -> {
                builder.addQueryParameter("protocol", "wechat-video")
            }
        }
    } else {
        if (sni.isNotBlank()) {
            builder.addQueryParameter("sni", sni)
        }
        if (obfsType.isNotBlank() && obfuscation.isNotBlank()) {
            builder.addQueryParameter("obfs", obfsType)
            builder.addQueryParameter("obfs-password", obfuscation)
            if (obfsType == "gecko") {
                if (geckoMinPacketSize > 0) builder.addQueryParameter("obfs-gecko-min-packet-size", "$geckoMinPacketSize")
                if (geckoMaxPacketSize > 0) builder.addQueryParameter("obfs-gecko-max-packet-size", "$geckoMaxPacketSize")
            }
        }
        if (alpn.isNotBlank()) builder.addQueryParameter("alpn", alpn)
        if (caText.isNotBlank()) builder.addQueryParameter("cert", caText)
        if (uploadMbps > 0) builder.addQueryParameter("upmbps", "$uploadMbps")
        if (downloadMbps > 0) builder.addQueryParameter("downmbps", "$downloadMbps")
        if (hopInterval > 0 && serverPorts.trim().toIntOrNull() == null) {
            builder.addQueryParameter("hop-interval", "${hopInterval}s")
        }
        if (hopIntervalMax > 0) builder.addQueryParameter("hop-interval-max", "${hopIntervalMax}s")
        if (bbrProfile.isNotBlank()) builder.addQueryParameter("bbr-profile", bbrProfile)
        if (network.isNotBlank()) builder.addQueryParameter("network", network)
        if (certificatePublicKeySha256.isNotBlank()) {
            builder.addQueryParameter("spki-sha256", certificatePublicKeySha256.spkiPins().joinToString(","))
        }
        pinSHA256.normalizedHysteria2Pin().takeIf(String::isNotEmpty)?.let {
            builder.addQueryParameter("pinSHA256", it)
        }
        if (echConfig.isNotBlank()) builder.addQueryParameter("ech", echConfig.echConfigBase64())
        if (disableMtuDiscovery) builder.addQueryParameter("disable-path-mtu-discovery", "1")
        if (streamReceiveWindow > 0) builder.addQueryParameter("stream-receive-window", "$streamReceiveWindow")
        if (connectionReceiveWindow > 0) builder.addQueryParameter("connection-receive-window", "$connectionReceiveWindow")
    }
    return builder.toLink(if (protocolVersion == 2) "hy2" else "hysteria")
}

fun JSONObject.parseHysteria1Json(): HysteriaBean {
    // TODO parse HY2 JSON+YAML
    return HysteriaBean().apply {
        protocolVersion = 1
        serverAddress = optString("server").substringBeforeLast(":").trim().removeSurrounding("[", "]")
        serverPorts = optString("server").substringAfterLast(":")
        uploadMbps = getIntNya("up_mbps")
        downloadMbps = getIntNya("down_mbps")
        obfuscation = getStr("obfs")
        getStr("auth")?.also {
            authPayloadType = HysteriaBean.TYPE_BASE64
            authPayload = it
        }
        getStr("auth_str")?.also {
            authPayloadType = HysteriaBean.TYPE_STRING
            authPayload = it
        }
        getStr("protocol")?.also {
            when (it) {
                "faketcp" -> {
                    protocol = HysteriaBean.PROTOCOL_FAKETCP
                }

                "wechat-video" -> {
                    protocol = HysteriaBean.PROTOCOL_WECHAT_VIDEO
                }
            }
        }
        sni = getStr("server_name")
        alpn = getStr("alpn")
        allowInsecure = getBool("insecure")

        streamReceiveWindow = getIntNya("recv_window_conn")
        connectionReceiveWindow = getIntNya("recv_window")
        disableMtuDiscovery = getBool("disable_mtu_discovery")
    }
}

fun HysteriaBean.buildHysteria1Config(port: Int, cacheFile: (() -> File)?): String {
    if (protocolVersion != 1) {
        throw Exception("error version: $protocolVersion")
    }
    return JSONObject().apply {
        put("server", displayAddress())
        when (protocol) {
            HysteriaBean.PROTOCOL_FAKETCP -> {
                put("protocol", "faketcp")
            }

            HysteriaBean.PROTOCOL_WECHAT_VIDEO -> {
                put("protocol", "wechat-video")
            }
        }
        put("up_mbps", uploadMbps)
        put("down_mbps", downloadMbps)
        put(
            "socks5", JSONObject(
                mapOf(
                    "listen" to "$LOCALHOST:$port",
                )
            )
        )
        put("retry", 5)
        put("fast_open", true)
        put("lazy_start", true)
        put("obfs", obfuscation)
        when (authPayloadType) {
            HysteriaBean.TYPE_BASE64 -> put("auth", authPayload)
            HysteriaBean.TYPE_STRING -> put("auth_str", authPayload)
        }
        if (sni.isBlank() && finalAddress == LOCALHOST && !serverAddress.isIpAddress()) {
            sni = serverAddress
        }
        if (sni.isNotBlank()) {
            put("server_name", sni)
        }
        if (alpn.isNotBlank()) put("alpn", alpn)
        if (caText.isNotBlank() && cacheFile != null) {
            val caFile = cacheFile()
            caFile.writeText(caText)
            put("ca", caFile.absolutePath)
        }

        if (allowInsecure) put("insecure", true)
        if (streamReceiveWindow > 0) put("recv_window_conn", streamReceiveWindow)
        if (connectionReceiveWindow > 0) put("recv_window", connectionReceiveWindow)
        if (disableMtuDiscovery) put("disable_mtu_discovery", true)

        put("hop_interval", hopInterval)
    }.toStringPretty()
}

fun isMultiPort(hyAddr: String): Boolean {
    if (!hyAddr.contains(":")) return false
    val p = hyAddr.substringAfterLast(":")
    if (p.contains("-") || p.contains(",")) return true
    return false
}

fun getFirstPort(portStr: String): Int {
    return portStr.substringBefore(',').substringBefore(':').substringBefore('-')
        .trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: 443
}

fun HysteriaBean.canUseSingBox(): Boolean {
    return protocolVersion == 2 || protocol == HysteriaBean.PROTOCOL_UDP
}

fun buildSingBoxOutboundHysteriaBean(
    bean: HysteriaBean, globalAllowInsecure: Boolean = DataStore.globalAllowInsecure
): SingBoxOptions.SingBoxOption {
    return when (bean.protocolVersion) {
        1 -> SingBoxOptions.Outbound_HysteriaOptions().apply {
            type = "hysteria"
            server = bean.serverAddress
            val port = bean.serverPorts.trim().toIntOrNull()
            if (port != null) {
                server_port = port
            } else {
                server_ports = normalizedHysteriaPortRanges(bean.serverPorts)
            }
            hop_interval = "${bean.hopInterval}s"
            up_mbps = bean.uploadMbps
            down_mbps = bean.downloadMbps
            obfs = bean.obfuscation
            disable_mtu_discovery = bean.disableMtuDiscovery
            when (bean.authPayloadType) {
                HysteriaBean.TYPE_BASE64 -> auth = bean.authPayload
                HysteriaBean.TYPE_STRING -> auth_str = bean.authPayload
            }
            if (bean.streamReceiveWindow > 0) {
                recv_window = bean.streamReceiveWindow.toLong()
            }
            if (bean.connectionReceiveWindow > 0) {
                recv_window_conn = bean.connectionReceiveWindow.toLong()
            }
            tls = SingBoxOptions.OutboundTLSOptions().apply {
                if (bean.sni.isNotBlank()) {
                    server_name = bean.sni
                }
                if (bean.alpn.isNotBlank()) {
                    alpn = bean.alpn.listByLineOrComma()
                }
                if (bean.caText.isNotBlank()) {
                    certificate = bean.caText
                }
                insecure = bean.allowInsecure || globalAllowInsecure
                enabled = true
            }
        }

        2 -> SingBoxOptions.Outbound_Hysteria2Options().apply {
            type = "hysteria2"
            server = bean.serverAddress
            val port = bean.serverPorts.trim().toIntOrNull()
            if (port != null) {
                require(port in 1..65535) { "Invalid Hysteria 2 port" }
                server_port = port
            } else {
                server_ports = normalizedHysteriaPortRanges(bean.serverPorts)
                hop_interval = "${bean.hopInterval}s"
                if (bean.hopIntervalMax > 0) {
                    require(bean.hopIntervalMax >= bean.hopInterval) { "Maximum hop interval is below the minimum" }
                    hop_interval_max = "${bean.hopIntervalMax}s"
                }
            }
            up_mbps = bean.uploadMbps
            down_mbps = bean.downloadMbps
            network = bean.network.takeIf(String::isNotBlank)
            bbr_profile = bean.bbrProfile.takeIf(String::isNotBlank)
            if (bean.obfsType.isNotBlank()) {
                require(bean.obfuscation.isNotBlank()) { "Hysteria 2 obfuscation needs a password" }
                obfs = SingBoxOptions.Hysteria2Obfs().apply {
                    type = bean.obfsType
                    password = bean.obfuscation
                    if (type == "gecko") {
                        min_packet_size = bean.geckoMinPacketSize.takeIf { it > 0 }
                        max_packet_size = bean.geckoMaxPacketSize.takeIf { it > 0 }
                    }
                }
            }
            password = bean.authPayload
            pin_sha256 = bean.pinSHA256.normalizedHysteria2Pin().takeIf(String::isNotEmpty)
            disable_path_mtu_discovery = bean.disableMtuDiscovery.takeIf { it }
            stream_receive_window = bean.streamReceiveWindow.takeIf { it > 0 }?.toLong()
            connection_receive_window = bean.connectionReceiveWindow.takeIf { it > 0 }?.toLong()
            tls = SingBoxOptions.OutboundTLSOptions().apply {
                if (bean.sni.isNotBlank()) {
                    server_name = bean.sni
                }
                alpn = bean.alpn.listByLineOrComma().ifEmpty { listOf("h3") }
                if (bean.caText.isNotBlank()) {
                    certificate = bean.caText
                }
                certificate_public_key_sha256 = bean.certificatePublicKeySha256.spkiPins().takeIf(List<String>::isNotEmpty)
                if (bean.echConfig.isNotBlank()) {
                    val configBase64 = bean.echConfig.echConfigBase64()
                    ech = SingBoxOptions.OutboundECHOptions().apply {
                        enabled = true
                        config = listOf("-----BEGIN ECH CONFIGS-----\n$configBase64\n-----END ECH CONFIGS-----\n")
                    }
                }
                insecure = bean.allowInsecure || globalAllowInsecure
                enabled = true
            }
        }

        else -> error("error_version $bean.protocolVersion")
    }
}
