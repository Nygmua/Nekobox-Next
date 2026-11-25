package io.nekohasekai.sagernet.utils

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import libcore.Libcore
import org.json.JSONObject

internal object CoreUpdates {
    private val tagPattern = Regex("[A-Za-z0-9._-]{1,100}")
    private val versionPattern = Regex("v?(\\d+)\\.(\\d+)\\.(\\d+)")
    private val libraryXrayVersion = Regex("v1\\.(\\d{6})\\.\\d+")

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
                val release = latest(AppUpdater.APP_REPO)
                val tag = release.getString("tag_name")
                require(tagPattern.matches(tag) && !release.optBoolean("draft") && !release.optBoolean("prerelease"))
                val module = AppUpdater.getText(
                    "https://raw.githubusercontent.com/${AppUpdater.APP_REPO}/$tag/libcore/go.mod",
                    accept = ""
                )
                release to moduleVersions(module)
            }.getOrNull()
        }
        val official = upstream.awaitAll()
        val (release, bundled) = released.await() ?: (null to emptyMap())
        val rows = Core.entries.mapIndexed { index, core ->
            CoreVersion(core.title, installed[core.title], official[index], bundled[core.title])
        }
        val comparisons = rows.map { row -> compareVersions(row.release, row.installed) }
        val abiOrder = (listOfNotNull(AppUpdater.runtimeAbi(runtime)) + Build.SUPPORTED_ABIS).distinct()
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

    private suspend fun latest(repo: String): JSONObject =
        JSONObject(AppUpdater.getText("https://api.github.com/repos/$repo/releases/latest"))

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

    internal fun findApk(release: JSONObject, abis: List<String>): String? =
        AppUpdater.selectApkAsset(release, abis)?.url
}
