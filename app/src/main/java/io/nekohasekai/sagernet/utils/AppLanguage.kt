package io.nekohasekai.sagernet.utils

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import io.nekohasekai.sagernet.database.DataStore
import java.util.Locale

object AppLanguage {

    const val SYSTEM = ""
    const val ZH_CN = "zh-CN"
    const val ZH_TW = "zh-TW"
    const val EN = "en"
    const val RU = "ru"
    const val FA = "fa"

    fun normalizeTag(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return SYSTEM
        val canonical = trimmed.replace('_', '-')
        val lower = canonical.lowercase(Locale.ROOT)
        return when {
            lower == "zh" || lower.startsWith("zh-") -> {
                if (lower.contains("hant") || lower.endsWith("-tw") || lower.endsWith("-hk") || lower.endsWith("-mo")
                    || lower.contains("-tw-") || lower.contains("-hk-") || lower.contains("-mo-")
                ) ZH_TW else ZH_CN
            }
            lower == "en" || lower.startsWith("en-") -> EN
            lower == "ru" || lower.startsWith("ru-") -> RU
            lower == "fa" || lower.startsWith("fa-") -> FA
            else -> SYSTEM
        }
    }

    fun resolveTagFromLocaleList(languageTags: String?): String {
        val first = languageTags
            ?.split(',')
            ?.firstOrNull { it.isNotBlank() }
            ?: return SYSTEM
        return normalizeTag(first)
    }

    fun currentTag(): String {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        if (!appLocales.isEmpty) {
            return resolveTagFromLocaleList(appLocales.toLanguageTags())
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return normalizeTag(DataStore.appLanguage)
        }
        return SYSTEM
    }

    fun apply(tag: String) {
        val normalized = normalizeTag(tag)
        DataStore.appLanguage = normalized
        val locales = if (normalized.isEmpty()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(normalized)
        }
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun wrapServiceContext(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base
        }
        val tag = runCatching { normalizeTag(DataStore.appLanguage) }.getOrDefault(SYSTEM)
        if (tag.isEmpty()) return base
        val locale = Locale.forLanguageTag(tag)
        val config = Configuration(base.resources.configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            config.setLocales(LocaleList(locale))
        } else {
            @Suppress("DEPRECATION")
            config.setLocale(locale)
        }
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
