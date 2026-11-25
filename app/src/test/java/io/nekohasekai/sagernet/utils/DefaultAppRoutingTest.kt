package io.nekohasekai.sagernet.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultAppRoutingTest {
    @Test
    fun parsePackageAssetIgnoresCommentsAndBlankLines() {
        val parsed = parsePackageAsset(
            "\uFEFF# header\n" +
                "com.tencent.mm # wechat\n" +
                "   \n" +
                "tv.danmaku.bili\n"
        )
        assertEquals(setOf("com.tencent.mm", "tv.danmaku.bili"), parsed)
    }

    @Test
    fun bypassSelectsOnlyChinaAppsAndExcludesOwnUidAndProxySharedUids() {
        val installed = mapOf(
            "com.tencent.mm" to 1001,
            "tv.danmaku.bili" to 1002,
            "com.openai.chatgpt" to 1003,
            "com.example.shared.cn" to 1004,
            "com.example.shared.proxy" to 1004,
            "com.example.unknown" to 1005,
            "shixiaoheia.nekobox.next" to 1006,
        )
        val direct = setOf("com.tencent.mm", "tv.danmaku.bili", "com.example.shared.cn", "shixiaoheia.nekobox.next")
        val proxy = setOf("com.openai.chatgpt", "com.example.shared.proxy", "shixiaoheia.nekobox.next")

        assertEquals(
            setOf("com.tencent.mm", "tv.danmaku.bili"),
            selectBypassChinaPackages(installed, ownUid = 1006, direct = direct, proxy = proxy)
        )
        assertEquals(
            setOf("com.openai.chatgpt", "com.example.shared.cn", "com.example.shared.proxy"),
            selectProxyPackages(installed, ownUid = 1006, proxy = proxy)
        )
    }
}
