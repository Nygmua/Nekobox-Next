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
              "package": "moe.nb4a.debug",
              "signer_sha256": "1ceb5edeb82dd3e7517bf2b1da696f96110f23e66ade410200c76b5389ef82c2",
              "assets": [
                {
                  "abi": "arm64-v8a",
                  "file": "Nekobox-Next-1.5.2-arm64-v8a.apk",
                  "size": 58123456,
                  "sha256": "$sha"
                }
              ]
            }
        """.trimIndent()
        val manifest = AppUpdater.parseManifest(manifestRaw)
        assertNotNull(manifest)
        assertEquals(280L, manifest!!.versionCode)
        assertEquals("1.5.2", manifest.versionName)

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
                  "name": "Nekobox-Next-1.5.2-arm64-v8a.apk",
                  "browser_download_url": "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/Nekobox-Next-1.5.2-arm64-v8a.apk",
                  "size": 58123456,
                  "state": "uploaded"
                },
                {
                  "name": "Nekobox-Next-1.5.2-armeabi-v7a.apk",
                  "browser_download_url": "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/Nekobox-Next-1.5.2-armeabi-v7a.apk",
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
        assertEquals("Nekobox-Next-1.5.2-arm64-v8a.apk", info.apkName)
        assertEquals(
            "https://github.com/shixiaoheia/Nekobox-Next/releases/download/v1.5.2/Nekobox-Next-1.5.2-arm64-v8a.apk",
            info.apkUrl
        )
        assertEquals(sha, info.expectedSha256)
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
    }
}
