package io.nekohasekai.sagernet.utils

import android.os.Build
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.LOCALHOST
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import libcore.Libcore
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

internal object CoreUpdates {
    private const val APP_REPO = "shixiaoheia/Nekobox-Next"
    private val tagPattern = Regex("[A-Za-z0-9._-]{1,100}")
    private val versionPattern = Regex("v?(\\d+)\\.(\\d+)\\.(\\d+)")
    private val libraryXrayVersion = Regex("v1\\.(\\d{6})\\.\\d+")
    private val client = OkHttpClient.Builder()
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    private enum class Core(val title: String, val repo: String, val module: String) {
        SING_BOX("sing-box", "SagerNet/sing-box", "github.com/sagernet/sing-box"),
        XRAY("Xray", "XTLS/Xray-core", "github.com/xtls/libxray"),
        MIHOMO("Mihomo", "MetaCubeX/mihomo", "github.com/metacubex/mihomo"),
    }

    data class CoreVersion(val name: String, val installed: String?, val upstream: String?, val release: String?)
    data class Report(val cores: List<CoreVersion>, val apkUrl: String?, val releaseInfo: AppReleaseInfo? = null)

    suspend fun check(): Report = coroutineScope {
        val runtime = Libcore.versionBox()
        val installed = runtime.lineSequence().mapNotNull { line ->
            val separator = line.indexOf(": ")
            if (separator < 0) null else line.substring(0, separator) to line.substring(separator + 2).trim()
        }.toMap()
        val upstream = Core.entries.map { core ->
            async(Dispatchers.IO) {
                runCatching { latest(core.repo).getString("tag_name") }.getOrNull()
            }
        }
        val released = async(Dispatchers.IO) {
            runCatching {
                val release = latest(APP_REPO)
                val tag = release.getString("tag_name")
                require(tagPattern.matches(tag) && !release.optBoolean("draft") && !release.optBoolean("prerelease"))
                val module = get("https://raw.githubusercontent.com/$APP_REPO/$tag/libcore/go.mod")
                release to moduleVersions(module)
            }.getOrNull()
        }
        val official = upstream.awaitAll()
        val (release, bundled) = released.await() ?: (null to emptyMap())
        val rows = Core.entries.mapIndexed { index, core ->
            CoreVersion(core.title, installed[core.title], official[index], bundled[core.title])
        }
        val comparisons = rows.map { row -> compareVersions(row.release, row.installed) }
        val abiOrder = (listOfNotNull(runtimeAbi(runtime)) + Build.SUPPORTED_ABIS).distinct()
        val hasCoreUpdate = release != null && comparisons.all { it != null && it >= 0 } &&
            comparisons.any { it != null && it > 0 }
        val releaseInfo = if (hasCoreUpdate && release != null) {
            AppUpdater.buildReleaseInfoFromJson(release, abiOrder, includePrerelease = false)
        } else null
        val apk = if (hasCoreUpdate && release != null) {
            releaseInfo?.apkUrl ?: findApk(release, abiOrder)
        } else null
        Report(rows, apk, releaseInfo)
    }

    private fun latest(repo: String): JSONObject = JSONObject(get("https://api.github.com/repos/$repo/releases/latest"))

    private fun get(url: String): String {
        val request = Request.Builder().url(url).header("User-Agent", "Nekobox-Next").build()
        val activeClient = if (runCatching { DataStore.serviceState.started }.getOrDefault(false)) {
            client.newBuilder()
                .proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress(LOCALHOST, DataStore.mixedPort)))
                .build()
        } else {
            client
        }
        return try {
            execute(activeClient, request)
        } catch (e: IOException) {
            if (activeClient !== client) execute(client, request) else throw e
        }
    }

    private fun execute(httpClient: OkHttpClient, request: Request): String {
        return httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = requireNotNull(response.body)
            val source = body.source()
            if (source.request(1_048_577)) throw IOException("GitHub response exceeds size limit")
            source.readUtf8()
        }
    }

    internal fun moduleVersions(moduleFile: String): Map<String, String> =
        Core.entries.mapNotNull { core ->
            val dependency = Regex("(?m)^\\s*${Regex.escape(core.module)}\\s+(\\S+)")
                .find(moduleFile)?.groupValues?.get(1) ?: return@mapNotNull null
            val version = if (core == Core.XRAY) {
                val date = libraryXrayVersion.matchEntire(dependency)?.groupValues?.get(1)
                    ?: return@mapNotNull null
                "v${date.take(2)}.${date.substring(2, 4).toInt()}.${date.takeLast(2).toInt()}"
            } else dependency
            core.title to version
        }.toMap()

    internal fun compareVersions(candidate: String?, installed: String?): Int? {
        val a = versionPattern.matchEntire(candidate.orEmpty()) ?: return null
        val b = versionPattern.matchEntire(installed.orEmpty()) ?: return null
        for (i in 1..3) {
            val first = a.groupValues[i].toIntOrNull() ?: return null
            val second = b.groupValues[i].toIntOrNull() ?: return null
            if (first != second) return first.compareTo(second)
        }
        return 0
    }

    internal fun findApk(release: JSONObject, abis: List<String>): String? {
        val tag = release.optString("tag_name").takeIf(tagPattern::matches) ?: return null
        val assets = release.optJSONArray("assets") ?: return null
        for (abi in abis) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                val base = name.removeSuffix(".apk").removeSuffix("-debug").removeSuffix("-release")
                if (!name.endsWith(".apk") || !base.endsWith("-$abi") ||
                    asset.optString("state") != "uploaded" || asset.optLong("size") <= 0) continue
                val url = asset.optString("browser_download_url").toHttpUrlOrNull() ?: continue
                if (url.isHttps && url.host == "github.com" && url.port == 443 &&
                    url.pathSegments == APP_REPO.split('/') + listOf("releases", "download", tag, name)) {
                    return url.toString()
                }
            }
        }
        return null
    }

    private fun runtimeAbi(version: String): String? = when (
        Regex("android/(arm64|arm|amd64|386)\\b").find(version)?.groupValues?.get(1)
    ) {
        "arm64" -> "arm64-v8a"
        "arm" -> "armeabi-v7a"
        "amd64" -> "x86_64"
        "386" -> "x86"
        else -> null
    }
}
