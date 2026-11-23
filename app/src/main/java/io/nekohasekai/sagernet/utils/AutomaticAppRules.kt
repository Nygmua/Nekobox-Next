package io.nekohasekai.sagernet.utils

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Process
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkerParameters
import androidx.work.multiprocess.RemoteWorkManager
import io.nekohasekai.sagernet.Action
import io.nekohasekai.sagernet.database.AppRoutingMode
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.app
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

private val packageNamePattern = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+")

internal enum class AppRuleFeed(val url: String, private val minimumEntries: Int) {
    PROXY("https://raw.githubusercontent.com/2dust/androidpackagenamelist/master/proxy.txt", 50),
    APPS("https://raw.githubusercontent.com/mnixry/direct-android-ruleset/rules/@Merged/APP.mutated.yaml", 100),
    GAMES("https://raw.githubusercontent.com/mnixry/direct-android-ruleset/rules/@Merged/GAME.mutated.yaml", 100);

    fun parse(text: String): Set<String> {
        val payload = text.removePrefix("\uFEFF")
        if (this != PROXY && payload.lineSequence().firstOrNull { it.isNotBlank() }?.trim() != "payload:") {
            throw IOException("Invalid app rule set header")
        }
        val packages = payload.lineSequence().mapNotNull { line ->
            val rule = line.substringBefore('#').trim()
            val name = if (this == PROXY) rule else {
                if (!rule.startsWith("- PROCESS-NAME,")) return@mapNotNull null
                rule.removePrefix("- PROCESS-NAME,").trim()
            }
            name.takeIf { it == "android" || packageNamePattern.matches(it) }
        }.toSet()
        if (packages.size !in minimumEntries..20_000) throw IOException("Unexpected app rule count")
        return packages
    }
}

internal fun selectAutomaticPackages(
    mode: AppRoutingMode,
    installed: Map<String, Int>,
    ownUid: Int,
    proxy: Set<String>,
    direct: Set<String>,
): Set<String> = installed.entries.groupBy { it.value }.flatMapTo(mutableSetOf()) { (uid, apps) ->
    val names = apps.map { it.key }
    val selected = uid != ownUid && when (mode) {
        AppRoutingMode.AUTO_PROXY -> names.any { it in proxy }
        AppRoutingMode.AUTO_BYPASS -> names.all { it in direct && it !in proxy }
        else -> false
    }
    if (selected) names else emptyList()
}

internal object AutomaticAppRules {
    private const val WORK_NAME = "AutomaticAppRuleUpdater"
    private const val CHECK_INTERVAL_MS = 60 * 60 * 1000L
    private const val MAX_RESPONSE_BYTES = 524_288L
    private val updateLock = Mutex()
    private val client = OkHttpClient.Builder()
        .callTimeout(15, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()
    private val bundledProxy by lazy {
        app.assets.open("proxy_packagename.txt").bufferedReader().use {
            AppRuleFeed.PROXY.parse(it.readText())
        }
    }
    private val bundledDirect = setOf(
        "com.tencent.mm", "com.tencent.mobileqq", "com.eg.android.AlipayGphone",
        "com.taobao.taobao", "com.jingdong.app.mall", "com.xingin.xhs", "com.sina.weibo",
        "com.ss.android.ugc.aweme", "com.bilibili.app.in", "com.autonavi.minimap",
        "com.baidu.BaiduMap", "com.xunmeng.pinduoduo", "com.sankuai.meituan",
    )
    private val verifiedProxyApps = setOf("com.openai.chatgpt", "com.anthropic.claude")

    private data class Cache(
        val names: Set<String>,
        val etag: String,
        val checkedAt: Long,
        val updatedAt: Long,
    )

    private fun cacheKey(feed: AppRuleFeed) = "automaticAppRules.${feed.name}"

    private fun cached(feed: AppRuleFeed): Cache? {
        val text = DataStore.configurationStore.getString(cacheKey(feed)) ?: return null
        return runCatching {
            val json = JSONObject(text)
            val names = json.getString("packages").lineSequence()
                .filter { it == "android" || packageNamePattern.matches(it) }
                .toSet()
            require(names.isNotEmpty())
            Cache(names, json.optString("etag"), json.getLong("checkedAt"), json.getLong("updatedAt"))
        }.getOrNull()
    }

    fun selectedPackages(mode: AppRoutingMode): Set<String> {
        if (!mode.isAutomatic) return emptySet()
        PackageCache.awaitLoadSync()
        val internetUids = PackageCache.installedPackages.values
            .mapNotNullTo(mutableSetOf()) { it.applicationInfo?.uid }
        val installed = PackageCache.installedApps.mapNotNull { (name, info) ->
            name.takeIf { info.uid in internetUids && (info.flags and ApplicationInfo.FLAG_INSTALLED) != 0 }
                ?.let { it to info.uid }
        }.toMap()
        val proxy = (cached(AppRuleFeed.PROXY)?.names ?: bundledProxy) + verifiedProxyApps
        val direct = if (mode == AppRoutingMode.AUTO_BYPASS) {
            (cached(AppRuleFeed.APPS)?.names ?: bundledDirect) + cached(AppRuleFeed.GAMES)?.names.orEmpty()
        } else emptySet()
        return selectAutomaticPackages(mode, installed, Process.myUid(), proxy, direct)
    }

    fun lastUpdatedAt(mode: AppRoutingMode): Long =
        if (mode == AppRoutingMode.AUTO_PROXY) cached(AppRuleFeed.PROXY)?.updatedAt ?: 0L
        else AppRuleFeed.entries.maxOf { cached(it)?.updatedAt ?: 0L }

    fun schedule(enabled: Boolean) {
        runCatching {
            val work = RemoteWorkManager.getInstance(app)
            if (enabled) {
                val request = PeriodicWorkRequest.Builder(AutomaticAppRuleUpdater::class.java, 1, TimeUnit.HOURS)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
                work.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
            } else {
                work.cancelUniqueWork(WORK_NAME)
            }
        }.onFailure { Logs.w("Could not schedule app rule updates", it) }
    }

    suspend fun refresh(force: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        updateLock.withLock {
            var allSucceeded = true
            var changed = false
            for (feed in AppRuleFeed.entries) {
                val old = cached(feed)
                val now = System.currentTimeMillis()
                if (!force && old != null && now - old.checkedAt in 0 until CHECK_INTERVAL_MS) continue
                try {
                    val next = fetch(feed, old, now)
                    DataStore.configurationStore.putString(
                        cacheKey(feed),
                        JSONObject()
                            .put("packages", next.names.joinToString("\n"))
                            .put("etag", next.etag)
                            .put("checkedAt", next.checkedAt)
                            .put("updatedAt", next.updatedAt)
                            .toString()
                    )
                    changed = changed || next.names != old?.names
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    allSucceeded = false
                    Logs.w("Could not update app rules for ${feed.name}", e)
                }
            }
            if (changed) app.sendBroadcast(Intent(Action.APP_RULES_CHANGED).setPackage(app.packageName))
            allSucceeded
        }
    }

    private fun fetch(feed: AppRuleFeed, old: Cache?, now: Long): Cache {
        val request = Request.Builder().url(feed.url).apply {
            old?.etag?.takeIf { it.isNotEmpty() }?.let { header("If-None-Match", it) }
        }.build()
        return client.newCall(request).execute().use { response ->
            if (response.code == 304 && old != null) return@use old.copy(checkedAt = now)
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val source = requireNotNull(response.body).source()
            if (source.request(MAX_RESPONSE_BYTES + 1L)) throw IOException("App rule list too large")
            val packages = feed.parse(source.readUtf8())
            val updatedAt = old?.takeIf { it.names == packages }?.updatedAt ?: now
            Cache(packages, response.header("ETag").orEmpty(), now, updatedAt)
        }
    }
}

class AutomaticAppRuleUpdater(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        if (DataStore.appRoutingMode.isAutomatic) AutomaticAppRules.refresh()
        return Result.success()
    }
}
