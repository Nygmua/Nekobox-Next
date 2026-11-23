/******************************************************************************
 * Copyright (C) 2022 by nekohasekai <contact-git@sekai.icu>                  *
 *                                                                            *
 * This program is free software: you can redistribute it and/or modify       *
 * it under the terms of the GNU General Public License as published by       *
 * the Free Software Foundation, either version 3 of the License, or          *
 *  (at your option) any later version.                                       *
 *                                                                            *
 * This program is distributed in the hope that it will be useful,            *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of             *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the              *
 * GNU General Public License for more details.                               *
 *                                                                            *
 * You should have received a copy of the GNU General Public License          *
 * along with this program. If not, see <http://www.gnu.org/licenses/>.       *
 *                                                                            *
 ******************************************************************************/

package io.nekohasekai.sagernet.fmt.mieru

import io.nekohasekai.sagernet.fmt.option
import io.nekohasekai.sagernet.ktx.applyDefaultValues
import io.nekohasekai.sagernet.ktx.linkBuilder
import io.nekohasekai.sagernet.ktx.toLink
import io.nekohasekai.sagernet.ktx.toStringPretty
import io.nekohasekai.sagernet.ktx.urlSafe
import moe.matsuri.nb4a.SingBoxOptions.CustomSingBoxOption
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject

fun buildSingBoxOutboundMieruBean(bean: MieruBean): CustomSingBoxOption {
    val transport = bean.protocol?.trim()?.uppercase()?.takeIf { it == "TCP" || it == "UDP" } ?: "TCP"
    val proxy = JSONObject().apply {
        put("type", "mieru")
        put("name", bean.displayName())
        put("server", bean.serverAddress)
        put("port", bean.serverPort)
        put("transport", transport)
        put("username", bean.username)
        put("password", bean.password)
        put("udp", true)
    }
    return CustomSingBoxOption(JSONObject().put("type", "mihomo").put("proxy", proxy).toString())
}

fun parseMieru(link: String): MieruBean {
    val url = ("https://" + link.substringAfter("://")).toHttpUrlOrNull()
        ?: error("Invalid Mieru link: $link")
    return MieruBean().apply {
        serverAddress = url.host
        serverPort = url.port
        username = url.username
        password = url.password
        protocol = url.option("transport", "protocol")?.trim()?.uppercase()
            ?.takeIf { it == "TCP" || it == "UDP" } ?: "TCP"
        mtu = url.option("mtu")?.toIntOrNull()?.takeIf { it in 576..1500 } ?: 1400
        name = url.fragment
        applyDefaultValues()
    }
}

fun parseClashMieru(proxy: Map<String, Any?>): MieruBean {
    val port = proxy["port"]?.toString()?.toIntOrNull()
        ?: proxy["port-range"]?.toString()?.substringBefore("-")?.toIntOrNull()
        ?: error("Missing Mieru port")
    return MieruBean().apply {
        name = proxy["name"]?.toString()
        serverAddress = proxy["server"]?.toString()?.takeIf(String::isNotBlank)
            ?: error("Missing Mieru server")
        serverPort = port
        protocol = proxy["transport"]?.toString()?.trim()?.uppercase()
            ?.takeIf { it == "TCP" || it == "UDP" } ?: "TCP"
        username = proxy["username"]?.toString().orEmpty()
        password = proxy["password"]?.toString().orEmpty()
        mtu = proxy["mtu"]?.toString()?.toIntOrNull()?.takeIf { it in 576..1500 } ?: 1400
        applyDefaultValues()
    }
}

fun MieruBean.toUri(): String {
    val builder = linkBuilder().host(serverAddress).port(serverPort)
    if (!username.isNullOrBlank()) {
        builder.username(username)
        if (!password.isNullOrBlank()) {
            builder.password(password)
        }
    }
    val transport = protocol?.trim()?.uppercase()?.takeIf { it == "TCP" || it == "UDP" } ?: "TCP"
    builder.addQueryParameter("transport", transport)
    if (transport == "UDP" && mtu != null && mtu != 1400) {
        builder.addQueryParameter("mtu", mtu.toString())
    }
    if (!name.isNullOrBlank()) {
        builder.encodedFragment(name.urlSafe())
    }
    return builder.toLink("mieru")
}

fun MieruBean.buildMieruConfig(port: Int): String {
    val serverInfo = JSONArray().apply {
        put(JSONObject().apply {
            put("ipAddress", finalAddress)
            put("portBindings", JSONArray().apply {
                put(JSONObject().apply {
                    put("port", finalPort)
                    put("protocol", protocol)
                })
            })
        })
    }
    return JSONObject().apply {
        put("activeProfile", "default")
        put("socks5Port", port)
        // TODO: follow NekoBox logging level.
        put("loggingLevel", "INFO")
        put("profiles", JSONArray().apply {
            put(JSONObject().apply {
                put("profileName", "default")
                put("user", JSONObject().apply {
                    put("name", username)
                    put("password", password)
                })
                put("servers", serverInfo)
                put("mtu", mtu)
            })
        })
    }.toStringPretty()
}
