package io.nekohasekai.sagernet.utils

import android.content.pm.ApplicationInfo
import android.os.Process
import io.nekohasekai.sagernet.database.DataStore
import org.json.JSONObject
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.app

internal fun parsePackageAsset(text: String): Set<String> = text.removePrefix("\uFEFF")
    .lineSequence()
    .map { it.substringBefore('#').trim() }
    .filter { it.isNotEmpty() }
    .toSet()

internal fun selectBypassChinaPackages(
    installed: Map<String, Int>,
    ownUid: Int,
    direct: Set<String>,
    proxy: Set<String>,
): Set<String> = installed.entries.groupBy { it.value }.flatMapTo(mutableSetOf()) { (uid, apps) ->
    val names = apps.map { it.key }
    val shouldBypass = uid != ownUid && names.all { it in direct && it !in proxy }
    if (shouldBypass) names else emptyList()
}

internal fun selectProxyPackages(
    installed: Map<String, Int>,
    ownUid: Int,
    proxy: Set<String>,
): Set<String> = installed.entries.groupBy { it.value }.flatMapTo(mutableSetOf()) { (uid, apps) ->
    val names = apps.map { it.key }
    val shouldProxy = uid != ownUid && names.any { it in proxy }
    if (shouldProxy) names else emptyList()
}

internal object DefaultAppRouting {
    private val directPackages by lazy {
        runCatching {
            app.assets.open("direct_packagename.txt").bufferedReader().use { parsePackageAsset(it.readText()) }
        }.onFailure { Logs.w("Failed to load direct_packagename.txt", it) }.getOrDefault(emptySet())
    }

    private val proxyPackages by lazy {
        runCatching {
            app.assets.open("proxy_packagename.txt").bufferedReader().use { parsePackageAsset(it.readText()) }
        }.onFailure { Logs.w("Failed to load proxy_packagename.txt", it) }.getOrDefault(emptySet())
    }

    private fun installedWithUid(): Map<String, Int> {
        PackageCache.awaitLoadSync()
        val internetUids = PackageCache.installedPackages.values
            .mapNotNullTo(mutableSetOf()) { it.applicationInfo?.uid }
        return PackageCache.installedApps.mapNotNull { (name, info) ->
            name.takeIf { info.uid in internetUids && (info.flags and ApplicationInfo.FLAG_INSTALLED) != 0 }
                ?.let { it to info.uid }
        }.toMap()
    }

    private fun legacyFeed(name: String): Set<String>? {
        val cache = DataStore.configurationStore.getString("automaticAppRules.$name") ?: return null
        return runCatching { parsePackageAsset(JSONObject(cache).getString("packages")) }
            .getOrNull()?.takeIf { it.isNotEmpty() }
    }

    fun autoSelectPackages(bypass: Boolean, legacyFeeds: Boolean = false): Set<String> {
        val installed = installedWithUid()
        val proxy = if (legacyFeeds) (legacyFeed("PROXY") ?: proxyPackages) +
            setOf("com.openai.chatgpt", "com.anthropic.claude") else proxyPackages
        if (!bypass) return selectProxyPackages(installed, Process.myUid(), proxy)
        val direct = if (legacyFeeds) {
            val oldBundled = setOf("com.tencent.mm", "com.tencent.mobileqq", "com.eg.android.AlipayGphone",
                "com.taobao.taobao", "com.jingdong.app.mall", "com.xingin.xhs", "com.sina.weibo",
                "com.ss.android.ugc.aweme", "com.bilibili.app.in", "com.autonavi.minimap",
                "com.baidu.BaiduMap", "com.xunmeng.pinduoduo", "com.sankuai.meituan")
            (legacyFeed("APPS") ?: oldBundled) + legacyFeed("GAMES").orEmpty()
        } else directPackages
        return selectBypassChinaPackages(installed, Process.myUid(), direct, proxy)
    }
}
