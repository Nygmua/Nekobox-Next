package io.nekohasekai.sagernet.utils

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdaterTest {

    @Test
    fun parsesReleaseAndManifestWithMatchingAbiAndSha256() {
        val sha = "a".repeat(64)
        val manifestRaw = """
            {
              "version_name": "1.5.2",
              "version_code": 280,
              "package": "shixiaoheia.nekobox.next",
              "signer_sha256": "ef071e82f27cc7ed1aa47dd3b3708ef5af5cb7bd917af88ef0a5d2c3d2719def",
              "apks": {
                "arm64-v8a": {
                  "name": "NekoBox-1.5.2-arm64-v8a.apk",
                  "size": 58123456,
                  "sha256": "$sha"
                }
              }
            }
        """.trimIndent()
        val manifest = AppUpdater.parseManifest(manifestRaw)
        assertNotNull(manifest)
        assertEquals(280L, manifest!!.versionCode)
        assertEquals("1.5.2", manifest.versionName)
        assertEquals("shixiaoheia.nekobox.next", manifest.packageName)

        val releaseJson = JSONObject(
            """
            {
              "tag_name": "v1.5.2",
              "name": "Nekobox-Next v1.5.2",
              "html_url": "https://github.com/shixiaoheia/Nekobox-Next/releases/tag/v1.5.2",
              "body": "## Highlights\n- Fixed URL test\n- Added in-app updater",
              "draft": false,
              "prerelease": false,
              "assets": [
                {
                  "name": "NekoBox-1.5.2-arm64-v8a.apk",
                  "browser_download_url": "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/NekoBox-1.5.2-arm64-v8a.apk",
                  "size": 58123456,
                  "state": "uploaded"
                },
                {
                  "name": "NekoBox-1.5.2-armeabi-v7a.apk",
                  "browser_download_url": "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/NekoBox-1.5.2-armeabi-v7a.apk",
                  "size": 54123456,
                  "state": "uploaded"
                }
              ]
            }
            """.trimIndent()
        )

        val info = AppUpdater.parseRelease(
            release = releaseJson,
            manifest = manifest,
            abis = listOf("arm64-v8a", "armeabi-v7a"),
            currentVersionName = "1.5.1",
            currentPreVersionName = "pre-1.5.1-20261124-1",
            currentVersionCode = 275L,
            currentIsPreview = false,
            includePrerelease = false,
        )
        assertNotNull(info)
        assertTrue(info!!.hasUpdate)
        assertEquals("NekoBox-1.5.2-arm64-v8a.apk", info.apkName)
        assertEquals(
            "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/NekoBox-1.5.2-arm64-v8a.apk",
            info.apkUrl
        )
        assertEquals(sha, info.expectedSha256)
        assertTrue(info.canInstallInApp)
        assertEquals(58123456L, info.apkSize)
        assertTrue(info.releaseNotes.contains("Fixed URL test"))

        // Same version should not prompt an update on stable channel.
        val same = AppUpdater.parseRelease(
            release = releaseJson,
            manifest = manifest,
            abis = listOf("arm64-v8a"),
            currentVersionName = "1.5.2",
            currentPreVersionName = "pre-1.5.2-20261124-1",
            currentVersionCode = 280L,
            currentIsPreview = false,
            includePrerelease = false,
        )
        assertFalse(same!!.hasUpdate)
    }

    @Test
    fun inAppInstallationNeedsAMatchingManifestOrGitHubDigest() {
        val name = "NekoBox-1.5.2-arm64-v8a.apk"
        val asset = JSONObject().put("name", name).put("size", 123).put("state", "uploaded")
            .put("browser_download_url", "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/$name")
        val release = JSONObject().put("tag_name", "v1.5.2")
            .put("html_url", "https://github.com/shixiaoheia/Nekobox-Next/releases/tag/v1.5.2")
            .put("assets", org.json.JSONArray().put(asset))
        val hash = "b".repeat(64)
        val manifest = AppUpdater.parseManifest(
            """{"apks": {"arm64-v8a": {"name": "$name", "sha256": "$hash"}}}"""
        )!!
        fun parse(manifest: AppUpdater.ReleaseManifest? = null) = AppUpdater.parseRelease(
            release, manifest, listOf("arm64-v8a"), "1.5.1", "", 275L, false, false
        )!!

        assertFalse(parse().canInstallInApp)
        assertEquals(hash, parse(manifest).expectedSha256)
        asset.put("digest", "sha256:$hash")
        assertEquals(hash, parse().expectedSha256)
        assertTrue(parse(manifest).canInstallInApp)

        asset.put("digest", "sha256:${"c".repeat(64)}")
        assertFalse(parse(manifest).canInstallInApp)
        asset.put("digest", "sha512:$hash")
        assertFalse(parse().canInstallInApp)
        val wrongFile = manifest.copy(assets = manifest.assets.map { it.copy(file = "old-$name") })
        assertFalse(parse(wrongFile).canInstallInApp)
    }

    @Test
    fun rejectsForeignDownloadHostsAndSelectsFallbackVersionComparison() {
        val badUrl = AppUpdater.validateRepoAssetUrl(
            "https://evil.example.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/app.apk",
            "v1.5.2",
            "app.apk"
        )
        assertNull(badUrl)

        assertEquals(1, AppUpdater.compareVersions("v1.5.2", "1.5.1"))
        assertEquals(0, AppUpdater.compareVersions("v1.5.2", "1.5.2"))
        assertEquals(-1, AppUpdater.compareVersions("v1.5.1", "1.5.2"))
        assertEquals("Nekobox-Next-1.5.2.apk", AppUpdater.sanitizeFileName("../dir/Nekobox-Next-1.5.2.apk"))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            AppUpdater.sha256Hex("abc".toByteArray())
        )
    }

    @Test
    fun autoCheckRequiresEnabledSettingAndMoreThanOneDaySinceTheLastAttempt() {
        val last = 1_000_000_000L
        assertTrue(shouldAutoCheckUpdate(true, 0L, last))
        assertFalse(shouldAutoCheckUpdate(false, 0L, last))
        assertFalse(shouldAutoCheckUpdate(true, last, last - 1))
        assertFalse(shouldAutoCheckUpdate(true, last, last + AUTO_UPDATE_INTERVAL_MS - 1))
        assertFalse(shouldAutoCheckUpdate(true, last, last + AUTO_UPDATE_INTERVAL_MS))
        assertTrue(shouldAutoCheckUpdate(true, last, last + AUTO_UPDATE_INTERVAL_MS + 1))
        assertFalse(shouldAutoCheckUpdate(false, last, last + AUTO_UPDATE_INTERVAL_MS + 1))
    }

    @Test
    fun automaticPromptSkipsOnlyTheIgnoredStableUpdate() {
        val release = JSONObject().put("tag_name", "v1.6.1")
            .put("html_url", "https://github.com/shixiaoheia/Nekobox-Next/releases/tag/v1.6.1")
        val info = AppUpdater.parseRelease(release, null, emptyList(), "1.6.0", "", 300L, false, false)!!
        assertTrue(shouldPromptAutoUpdate(info, ""))
        assertFalse(shouldPromptAutoUpdate(info, "v1.6.1"))
        assertTrue(shouldPromptAutoUpdate(info.copy(tagName = "v1.6.2"), "v1.6.1"))
        assertFalse(shouldPromptAutoUpdate(info.copy(hasUpdate = false), ""))
        assertFalse(shouldPromptAutoUpdate(info.copy(isPrerelease = true), ""))
    }

    @Test
    fun selectReleaseSkipsDraftsAndPrereleasesOnStableChannel() {
        val arr = """
            [
              {"tag_name":"v1.5.3-draft","draft":true,"prerelease":false},
              {"tag_name":"v1.5.3-beta1","draft":false,"prerelease":true},
              {"tag_name":"v1.5.2","draft":false,"prerelease":false}
            ]
        """.trimIndent()
        assertEquals("v1.5.2", AppUpdater.selectReleaseObject(arr, includePrerelease = false)?.getString("tag_name"))
        assertEquals("v1.5.3-beta1", AppUpdater.selectReleaseObject(arr, includePrerelease = true)?.getString("tag_name"))
        assertNull(AppUpdater.selectReleaseObject("""{"tag_name":"pre-1.6.1","prerelease":true}""", false))
    }
}
