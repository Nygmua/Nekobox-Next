package io.nekohasekai.sagernet.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
import io.nekohasekai.sagernet.BuildConfig
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.fmt.LOCALHOST
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.isPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import libcore.Libcore
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class AppReleaseInfo(
    val tagName: String,
    val displayName: String,
    val versionName: String,
    val versionCode: Long?,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkName: String?,
    val apkUrl: String?,
    val apkSize: Long,
    val expectedSha256: String?,
    val isPrerelease: Boolean,
    val hasUpdate: Boolean,
) {
    val canInstallInApp: Boolean
        get() = apkUrl != null && expectedSha256 != null
}

internal const val AUTO_UPDATE_INTERVAL_MS = 24L * 60 * 60 * 1000

internal fun shouldAutoCheckUpdate(enabled: Boolean, lastCheck: Long, now: Long): Boolean =
    enabled && now > 0 && (lastCheck <= 0 || now - lastCheck > AUTO_UPDATE_INTERVAL_MS)

internal fun shouldPromptAutoUpdate(info: AppReleaseInfo, ignoredTag: String): Boolean =
    info.hasUpdate && !info.isPrerelease && info.tagName.isNotBlank() && info.tagName != ignoredTag

internal object AppUpdater {

    const val APP_REPO = "shixiaoheia/Nekobox-Next"
    private const val API_LATEST = "https://api.github.com/repos/$APP_REPO/releases/latest"
    private const val API_RELEASES = "https://api.github.com/repos/$APP_REPO/releases?per_page=10"
    private const val MANIFEST_NAME = "release-manifest.json"
    internal const val UPDATES_DIR = "updates"

    private val tagPattern = Regex("[A-Za-z0-9._-]{1,100}")
    private val semverPattern = Regex("v?(\\d+)\\.(\\d+)\\.(\\d+)")
    private val sha256Pattern = Regex("[0-9a-fA-F]{64}")

    private val metadataClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    internal data class ApkAsset(
        val name: String,
        val url: String,
        val size: Long,
        val abi: String,
        val sha256: String?,
    )

    internal data class ManifestAsset(
        val abi: String,
        val file: String,
        val sha256: String?,
        val size: Long,
    )

    internal data class ReleaseManifest(
        val versionName: String?,
        val versionCode: Long?,
        val packageName: String?,
        val signerSha256: String?,
        val assets: List<ManifestAsset>,
    )

    suspend fun checkUpdate(includePrerelease: Boolean): AppReleaseInfo? {
        val raw = getText(if (includePrerelease) API_RELEASES else API_LATEST).trim()
        val release = selectReleaseObject(raw, includePrerelease) ?: return null
        val manifest = fetchManifest(release)
        val runtime = runCatching { Libcore.versionBox() }.getOrDefault("")
        val abis = (listOfNotNull(runtimeAbi(runtime)) + Build.SUPPORTED_ABIS).distinct()
        return parseRelease(
            release = release,
            manifest = manifest,
            abis = abis,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentPreVersionName = BuildConfig.PRE_VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            currentIsPreview = isPreview,
            includePrerelease = includePrerelease,
        )
    }

    internal suspend fun buildReleaseInfoFromJson(
        release: JSONObject,
        abis: List<String>,
        includePrerelease: Boolean = false,
    ): AppReleaseInfo? {
        val manifest = fetchManifest(release)
        return parseRelease(
            release = release,
            manifest = manifest,
            abis = abis,
            currentVersionName = BuildConfig.VERSION_NAME,
            currentPreVersionName = BuildConfig.PRE_VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE.toLong(),
            currentIsPreview = isPreview,
            includePrerelease = includePrerelease,
        )
    }

    internal fun selectReleaseObject(raw: String, includePrerelease: Boolean): JSONObject? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return if (trimmed.startsWith("[")) {
            val arr = JSONArray(trimmed)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft")) continue
                if (!includePrerelease && obj.optBoolean("prerelease")) continue
                return obj
            }
            null
        } else {
            val obj = JSONObject(trimmed)
            obj.takeUnless { it.optBoolean("draft") || (!includePrerelease && it.optBoolean("prerelease")) }
        }
    }

    internal fun parseRelease(
        release: JSONObject,
        manifest: ReleaseManifest?,
        abis: List<String>,
        currentVersionName: String,
        currentPreVersionName: String,
        currentVersionCode: Long,
        currentIsPreview: Boolean,
        includePrerelease: Boolean,
    ): AppReleaseInfo? {
        val tag = release.optString("tag_name").trim()
        if (!tagPattern.matches(tag)) return null
        val htmlUrl = release.optString("html_url").trim()
        if (htmlUrl.isEmpty()) return null

        val displayName = release.optString("name").trim().ifBlank { tag }
        val isPrerelease = release.optBoolean("prerelease")
        val versionName = manifest?.versionName?.takeIf { it.isNotBlank() }
            ?: extractVersionName(tag, displayName)
        val versionCode = manifest?.versionCode?.takeIf { it > 0 }
        val apkAsset = selectApkAsset(release, abis)
        val manifestAsset = apkAsset?.let { selected ->
            manifest?.assets?.firstOrNull {
                it.file == selected.name && (it.abi.isEmpty() || it.abi.equals(selected.abi, ignoreCase = true))
            }
        }
        val manifestHash = manifestAsset?.sha256
        val assetHash = apkAsset?.sha256
        val expectedSha256 = when {
            manifestHash != null && assetHash != null && manifestHash != assetHash -> null
            else -> manifestHash ?: assetHash
        }
        val apkSize = apkAsset?.size?.takeIf { it > 0 } ?: manifestAsset?.size ?: 0L

        val hasUpdate = isNewerRelease(
            releaseTag = tag,
            releaseDisplayName = displayName,
            releaseVersionName = versionName,
            releaseVersionCode = versionCode,
            currentVersionName = currentVersionName,
            currentPreVersionName = currentPreVersionName,
            currentVersionCode = currentVersionCode,
            currentIsPreview = currentIsPreview,
            includePrerelease = includePrerelease,
        )

        return AppReleaseInfo(
            tagName = tag,
            displayName = displayName,
            versionName = versionName,
            versionCode = versionCode,
            releaseNotes = formatReleaseNotes(release.optString("body")),
            htmlUrl = htmlUrl,
            apkName = apkAsset?.name,
            apkUrl = apkAsset?.url,
            apkSize = apkSize,
            expectedSha256 = expectedSha256,
            isPrerelease = isPrerelease,
            hasUpdate = hasUpdate,
        )
    }

    internal fun parseManifest(raw: String): ReleaseManifest? = runCatching {
        val json = JSONObject(raw)
        val assets = mutableListOf<ManifestAsset>()
        // Official verify_github_apks.py schema: "apks": { "<abi>": { "name", "size", "sha256" } }
        val apksObj = json.optJSONObject("apks")
        if (apksObj != null) {
            val keys = apksObj.keys()
            while (keys.hasNext()) {
                val abi = keys.next().trim()
                val item = apksObj.optJSONObject(abi) ?: continue
                val file = item.optString("name").ifBlank { item.optString("file") }.trim()
                if (file.isEmpty()) continue
                val sha = item.optString("sha256").trim().takeIf { sha256Pattern.matches(it) }?.lowercase()
                assets.add(
                    ManifestAsset(
                        abi = abi,
                        file = file,
                        sha256 = sha,
                        size = item.optLong("size", 0L),
                    )
                )
            }
        }
        // Fallback array schema: "assets": [ { "abi", "file"/"name", "size", "sha256" } ]
        val array = json.optJSONArray("assets")
        if (array != null) {
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val file = item.optString("file").ifBlank { item.optString("name") }.trim()
                val abi = item.optString("abi").trim()
                if (file.isEmpty()) continue
                val sha = item.optString("sha256").trim().takeIf { sha256Pattern.matches(it) }?.lowercase()
                assets.add(
                    ManifestAsset(
                        abi = abi,
                        file = file,
                        sha256 = sha,
                        size = item.optLong("size", 0L),
                    )
                )
            }
        }
        ReleaseManifest(
            versionName = json.optString("version_name").trim().ifBlank { null },
            versionCode = json.optLong("version_code", 0L).takeIf { it > 0L },
            packageName = json.optString("package").trim().ifBlank { null },
            signerSha256 = json.optString("signer_sha256").trim().ifBlank { null },
            assets = assets,
        )
    }.getOrNull()

    internal fun selectApkAsset(release: JSONObject, abis: List<String>): ApkAsset? {
        val tag = release.optString("tag_name").takeIf(tagPattern::matches) ?: return null
        val assets = release.optJSONArray("assets") ?: return null
        for (abi in abis) {
            for (index in 0 until assets.length()) {
                val asset = assets.optJSONObject(index) ?: continue
                val name = asset.optString("name")
                val base = name.removeSuffix(".apk").removeSuffix("-debug").removeSuffix("-release")
                val size = asset.optLong("size")
                if (!name.endsWith(".apk") || !base.endsWith("-$abi") ||
                    asset.optString("state") != "uploaded" || size <= 0
                ) continue
                val url = validateRepoAssetUrl(asset.optString("browser_download_url"), tag, name) ?: continue
                val digest = asset.optString("digest").trim()
                val hash = digest.takeIf { it.startsWith("sha256:", ignoreCase = true) }
                    ?.substringAfter(':')?.takeIf(sha256Pattern::matches)?.lowercase()
                return ApkAsset(name = name, url = url, size = size, abi = abi, sha256 = hash)
            }
        }
        return null
    }

    internal fun validateRepoAssetUrl(rawUrl: String, tag: String, assetName: String): String? {
        val url = rawUrl.toHttpUrlOrNull() ?: return null
        if (!url.isHttps || url.host != "github.com" || url.port != 443) return null
        val expected = APP_REPO.split('/') + listOf("releases", "download", tag, assetName)
        return if (url.pathSegments == expected) url.toString() else null
    }

    internal fun extractVersionName(tag: String, displayName: String): String {
        val fromTag = semverPattern.find(tag)?.value?.removePrefix("v")
        if (!fromTag.isNullOrBlank()) return fromTag
        val fromName = semverPattern.find(displayName)?.value?.removePrefix("v")
        if (!fromName.isNullOrBlank()) return fromName
        return tag.removePrefix("v")
    }

    internal fun compareVersions(candidate: String?, current: String?): Int? {
        val a = semverPattern.find(candidate.orEmpty()) ?: return null
        val b = semverPattern.find(current.orEmpty()) ?: return null
        for (i in 1..3) {
            val first = a.groupValues[i].toIntOrNull() ?: return null
            val second = b.groupValues[i].toIntOrNull() ?: return null
            if (first != second) return first.compareTo(second)
        }
        return 0
    }

    internal fun isNewerRelease(
        releaseTag: String,
        releaseDisplayName: String,
        releaseVersionName: String,
        releaseVersionCode: Long?,
        currentVersionName: String,
        currentPreVersionName: String,
        currentVersionCode: Long,
        currentIsPreview: Boolean,
        includePrerelease: Boolean,
    ): Boolean {
        if (releaseVersionCode != null && currentVersionCode > 0L) {
            if (releaseVersionCode > currentVersionCode) return true
            if (releaseVersionCode < currentVersionCode) return false
            // Same versionCode -> only show update if user explicitly checks preview and tag differs.
            return includePrerelease && releaseTag != currentPreVersionName &&
                releaseTag.removePrefix("v") != currentVersionName
        }

        val semverCmp = compareVersions(releaseVersionName, currentVersionName)
        if (semverCmp != null) {
            if (semverCmp > 0) return true
            if (semverCmp < 0) return false
            if (currentIsPreview && !includePrerelease) return true
            if (includePrerelease) {
                val currentRef = currentPreVersionName.ifBlank { currentVersionName }
                return releaseTag != currentRef && releaseDisplayName != currentRef &&
                    releaseTag.removePrefix("v") != currentVersionName
            }
            return false
        }

        val currentRef = if (includePrerelease) {
            currentPreVersionName.ifBlank { currentVersionName }
        } else {
            currentVersionName
        }
        return releaseDisplayName.isNotBlank() && releaseTag != currentRef &&
            releaseDisplayName != currentRef && !releaseDisplayName.contains(currentRef)
    }

    internal fun formatReleaseNotes(raw: String, maxLines: Int = 10, maxChars: Int = 520): String {
        val lines = raw.lineSequence()
            .map { it.trim() }
            .filter { line ->
                line.isNotEmpty() &&
                    !line.startsWith("```") &&
                    !line.startsWith("|") &&
                    !line.startsWith("---")
            }
            .map { line ->
                line.replace(Regex("^#{1,6}\\s*"), "")
                    .replace("**", "")
                    .replace("`", "")
                    .trim()
            }
            .filter { it.isNotEmpty() }
            .take(maxLines)
            .toList()
        if (lines.isEmpty()) return ""
        val joined = lines.joinToString("\n")
        return if (joined.length > maxChars) joined.take(maxChars).trimEnd() + "…" else joined
    }

    internal fun sanitizeFileName(name: String): String {
        val base = File(name).name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (base.endsWith(".apk")) base else "Nekobox-Next-update.apk"
    }

    internal fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private suspend fun fetchManifest(release: JSONObject): ReleaseManifest? {
        val tag = release.optString("tag_name").takeIf(tagPattern::matches) ?: return null
        val assets = release.optJSONArray("assets") ?: return null
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            if (asset.optString("name") != MANIFEST_NAME) continue
            if (asset.optString("state") != "uploaded") continue
            val url = validateRepoAssetUrl(asset.optString("browser_download_url"), tag, MANIFEST_NAME)
                ?: continue
            return try {
                parseManifest(getText(url))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                null
            }
        }
        return null
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        info: AppReleaseInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: () -> Unit = {},
    ): File {
        val apkUrl = info.apkUrl ?: throw IOException("No compatible APK found for this device.")
        val expectedHash = info.expectedSha256?.takeIf(sha256Pattern::matches)
            ?: throw IOException("APK checksum is unavailable.")
        val fileName = sanitizeFileName(info.apkName ?: "Nekobox-Next-${info.versionName}.apk")

        val updatesDir = File(context.cacheDir, UPDATES_DIR).apply { mkdirs() }
        // Remove previous cached installers before starting a new download.
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val partFile = File(updatesDir, "$fileName.part")
        val targetFile = File(updatesDir, fileName)
        val request = Request.Builder()
            .url(apkUrl)
            .header("User-Agent", "Nekobox-Next")
            .header("Accept", "application/octet-stream")
            .build()

        val clients = buildClientOrder(downloadClient)
        var lastError: IOException? = null
        var downloadedSha256: String? = null

        for (httpClient in clients) {
            currentCoroutineContext().ensureActive()
            runCatching { partFile.delete() }
            try {
                downloadedSha256 = streamToFile(httpClient, request, partFile, info.apkSize, onProgress)
                lastError = null
                break
            } catch (e: IOException) {
                runCatching { partFile.delete() }
                lastError = e
                Logs.w("Update download attempt failed, trying fallback if available: ${e.message}")
            }
        }

        if (lastError != null || downloadedSha256 == null) {
            runCatching { partFile.delete() }
            throw lastError ?: IOException("Failed to download APK")
        }

        onVerifying()

        if (!downloadedSha256.equals(expectedHash, ignoreCase = true)) {
            runCatching { partFile.delete() }
            throw IOException("APK checksum verification failed.")
        }

        verifyApkPackage(context, partFile)

        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!partFile.renameTo(targetFile)) {
            runCatching { partFile.delete() }
            throw IOException("Could not finalize downloaded APK file.")
        }
        return targetFile
    }

    private suspend fun streamToFile(
        httpClient: OkHttpClient,
        request: Request,
        destFile: File,
        fallbackTotalBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): String {
        val call = httpClient.newCall(request)
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty response body")
                val contentLength = body.contentLength()
                val totalBytes = when {
                    contentLength > 0L -> contentLength
                    fallbackTotalBytes > 0L -> fallbackTotalBytes
                    else -> -1L
                }
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(32 * 1024)
                var downloaded = 0L
                onProgress(0L, totalBytes)

                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, totalBytes)
                        }
                        output.fd.sync()
                    }
                }

                if (downloaded <= 0L) {
                    throw IOException("Downloaded APK file is empty.")
                }
                if (contentLength > 0L && downloaded != contentLength) {
                    throw IOException("Incomplete download ($downloaded / $contentLength bytes).")
                }
                digest.digest().joinToString("") { "%02x".format(it) }
            }
        } catch (t: Throwable) {
            call.cancel()
            throw t
        }
    }

    @Suppress("DEPRECATION")
    private fun verifyApkPackage(context: Context, apkFile: File) {
        val pm = context.packageManager
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(0L)
            )
        } else {
            pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
        } ?: run {
            runCatching { apkFile.delete() }
            throw IOException("Downloaded file is not a valid Android package.")
        }

        if (pkgInfo.packageName != BuildConfig.APPLICATION_ID) {
            runCatching { apkFile.delete() }
            throw IOException("APK package mismatch: ${pkgInfo.packageName}")
        }
        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(pkgInfo)
        if (archiveVersionCode <= 0L) {
            runCatching { apkFile.delete() }
            throw IOException("APK has invalid version code.")
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun buildUnknownSourcesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri()
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun buildInstallIntent(context: Context, apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.cache",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun cleanupCachedUpdates(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, UPDATES_DIR)
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }
    }

    internal suspend fun getText(url: String, accept: String = "application/vnd.github+json"): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Nekobox-Next")
            .apply { if (accept.isNotEmpty()) header("Accept", accept) }
            .build()
        val clients = buildClientOrder(metadataClient)
        var lastError: IOException? = null
        for (httpClient in clients) {
            currentCoroutineContext().ensureActive()
            try {
                return httpClient.newCall(request).readUpdateText()
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: IOException("Request failed")
    }

    private suspend fun Call.readUpdateText(): String = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val text = try {
                    response.use {
                        if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
                        val source = it.body?.source() ?: throw IOException("Empty response body")
                        if (source.request(1_048_577)) throw IOException("GitHub response exceeds size limit")
                        source.readUtf8()
                    }
                } catch (e: Exception) {
                    continuation.resumeWithException(e)
                    return
                }
                continuation.resume(text)
            }
        })
    }

    private fun buildClientOrder(baseClient: OkHttpClient): List<OkHttpClient> {
        val started = runCatching { DataStore.serviceState.started }.getOrDefault(false)
        if (!started) return listOf(baseClient)
        val proxyClient = baseClient.newBuilder()
            .proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress(LOCALHOST, DataStore.mixedPort)))
            .build()
        return listOf(proxyClient, baseClient)
    }

    internal fun runtimeAbi(version: String): String? = when (
        Regex("android/(arm64|arm|amd64|386)\\b").find(version)?.groupValues?.get(1)
    ) {
        "arm64" -> "arm64-v8a"
        "arm" -> "armeabi-v7a"
        "amd64" -> "x86_64"
        "386" -> "x86"
        else -> null
    }
}
