package io.nekohasekai.sagernet.utils

import android.content.pm.ApplicationInfo
import android.os.Process
import io.nekohasekai.sagernet.database.DataStore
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

    fun autoSelectPackages(bypass: Boolean): Set<String> {
        val installed = installedWithUid()
        return if (bypass) {
            selectBypassChinaPackages(installed, Process.myUid(), directPackages, proxyPackages)
        } else {
            selectProxyPackages(installed, Process.myUid(), proxyPackages)
        }
    }

    @Synchronized
    fun ensureDefaultBypassInitialized(): Boolean {
        if (DataStore.proxyAppsInitialized) return false
        if (!DataStore.proxyApps || !DataStore.bypass || DataStore.individual.isNotBlank()) {
            DataStore.proxyAppsInitialized = true
            return false
        }
        val selected = autoSelectPackages(bypass = true)
        if (selected.isNotEmpty()) {
            DataStore.individual = selected.sorted().joinToString("\n")
        }
        DataStore.proxyAppsInitialized = true
        return selected.isNotEmpty()
    }
}
