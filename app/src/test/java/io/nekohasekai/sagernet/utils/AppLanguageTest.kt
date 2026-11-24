package io.nekohasekai.sagernet.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    @Test
    fun emptyOrUnknownTagsDefaultToFollowSystem() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.normalizeTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.normalizeTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.normalizeTag("   "))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.normalizeTag("ja-JP"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.resolveTagFromLocaleList(""))
    }

    @Test
    fun normalizesAllFiveSupportedLanguagesAndRegionalVariants() {
        assertEquals(AppLanguage.ZH_CN, AppLanguage.normalizeTag("zh"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.normalizeTag("zh-CN"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.normalizeTag("zh_CN"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.normalizeTag("zh-Hans-CN"))
        assertEquals(AppLanguage.ZH_CN, AppLanguage.normalizeTag("zh-SG"))

        assertEquals(AppLanguage.ZH_TW, AppLanguage.normalizeTag("zh-TW"))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.normalizeTag("zh_TW"))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.normalizeTag("zh-Hant-TW"))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.normalizeTag("zh-HK"))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.normalizeTag("zh-MO"))

        assertEquals(AppLanguage.EN, AppLanguage.normalizeTag("en"))
        assertEquals(AppLanguage.EN, AppLanguage.normalizeTag("en-US"))
        assertEquals(AppLanguage.EN, AppLanguage.normalizeTag("en-GB"))

        assertEquals(AppLanguage.RU, AppLanguage.normalizeTag("ru"))
        assertEquals(AppLanguage.RU, AppLanguage.normalizeTag("ru-RU"))

        assertEquals(AppLanguage.FA, AppLanguage.normalizeTag("fa"))
        assertEquals(AppLanguage.FA, AppLanguage.normalizeTag("fa-IR"))
    }

    @Test
    fun resolvesPrimaryTagFromLocaleList() {
        assertEquals(AppLanguage.FA, AppLanguage.resolveTagFromLocaleList("fa-IR,en-US"))
        assertEquals(AppLanguage.ZH_TW, AppLanguage.resolveTagFromLocaleList("zh-Hant-TW,zh-CN"))
        assertEquals(AppLanguage.RU, AppLanguage.resolveTagFromLocaleList("ru-RU"))
    }
}
