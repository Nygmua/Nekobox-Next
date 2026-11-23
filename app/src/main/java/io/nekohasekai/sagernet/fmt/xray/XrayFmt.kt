// SPDX-License-Identifier: GPL-3.0-or-later
package io.nekohasekai.sagernet.fmt.xray

import io.nekohasekai.sagernet.ktx.applyDefaultValues
import libcore.Libcore
import moe.matsuri.nb4a.proxy.config.ConfigBean
import org.json.JSONObject

private val xrayShareSchemes = setOf("vless", "vmess", "trojan", "ss", "socks", "hy2", "hysteria2")

fun parseXrayShareLink(link: String): ConfigBean? {
    if (link.substringBefore("://") !in xrayShareSchemes) return null
    val config = Libcore.parseXrayShareLink(link)
    return config.takeIf(String::isNotEmpty)?.let(::xrayProfile)
}

fun parseXrayOutbound(outbound: JSONObject): ConfigBean? {
    val config = runCatching { Libcore.wrapXrayOutbound(outbound.toString()) }.getOrNull()
    return config?.let(::xrayProfile)
}

internal fun xrayProfile(json: String): ConfigBean {
    val outbound = JSONObject(json).getJSONObject("outbound")
    val settings = outbound.optJSONObject("settings")
    val server = settings?.optJSONArray("vnext")?.optJSONObject(0)
        ?: settings?.optJSONArray("servers")?.optJSONObject(0)
        ?: settings
    return ConfigBean().apply {
        type = 1
        config = JSONObject(json).toString(2)
        name = outbound.optString("tag")
        serverAddress = server?.optString("address")
        serverPort = server?.optInt("port")?.takeIf { it in 1..65535 }
        applyDefaultValues()
    }
}

fun ConfigBean.xrayShareLink(): String? {
    if (type != 1 || runCatching { JSONObject(config).optString("type") }.getOrNull() != "xray") {
        return null
    }
    return runCatching { Libcore.xrayShareLink(config, name) }.getOrNull()?.takeIf(String::isNotBlank)
}
