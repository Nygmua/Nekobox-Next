package io.nekohasekai.sagernet.ui

import io.nekohasekai.sagernet.ui.theme.LiquidPreferenceFragment
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.preference.*
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.preference.EditTextPreferenceModifiers
import io.nekohasekai.sagernet.ktx.*
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPreferenceStyle
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.ui.theme.LiquidIntensityDialog
import io.nekohasekai.sagernet.utils.AppLanguage
import io.nekohasekai.sagernet.utils.Theme
import io.nekohasekai.sagernet.utils.CoreUpdates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.matsuri.nb4a.ui.*

class SettingsPreferenceFragment : LiquidPreferenceFragment() {

    private lateinit var globalCustomConfig: EditConfigPreference

    private lateinit var connectionTestConcurrentMenu: SimpleMenuPreference
    private lateinit var appLanguageMenu: SimpleMenuPreference

    private val updateController get() = (requireActivity() as MainActivity).updateController


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (!DataStore.classicUi) {
            setDivider(ColorDrawable(Color.TRANSPARENT))
            setDividerHeight(0)
        }
        listView.layoutManager = FixedLinearLayoutManager(listView)
        listView.applyLiquidPreferenceStyle()
    }

    private val reloadListener = Preference.OnPreferenceChangeListener { _, _ ->
        needReload()
        true
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = DataStore.configurationStore
        DataStore.initGlobal()
        addPreferencesFromResource(R.xml.global_preferences)

        val appTheme = findPreference<ColorPickerPreference>(Key.APP_THEME)!!
        appTheme.setOnPreferenceChangeListener { _, newTheme ->
            if (DataStore.serviceState.started) {
                SagerNet.reloadService()
            }
            val theme = Theme.getTheme(newTheme as Int)
            app.setTheme(theme)
            requireActivity().apply {
                setTheme(theme)
                ActivityCompat.recreate(this)
            }
            true
        }

        val nightTheme = findPreference<SimpleMenuPreference>(Key.NIGHT_THEME)!!
        nightTheme.setOnPreferenceChangeListener { _, newTheme ->
            Theme.currentNightMode = (newTheme as String).toInt()
            Theme.applyNightTheme()
            true
        }
        appLanguageMenu = findPreference(Key.APP_LANGUAGE)!!
        appLanguageMenu.value = AppLanguage.currentTag()
        appLanguageMenu.setOnPreferenceChangeListener { _, newValue ->
            val targetTag = AppLanguage.normalizeTag(newValue?.toString())
            if (targetTag != AppLanguage.currentTag()) {
                AppLanguage.apply(targetTag)
            }
            true
        }
        val mixedPort = findPreference<EditTextPreference>(Key.MIXED_PORT)!!
        val serviceMode = findPreference<Preference>(Key.SERVICE_MODE)!!
        val allowAccess = findPreference<Preference>(Key.ALLOW_ACCESS)!!
        val appendHttpProxy = findPreference<SwitchPreference>(Key.APPEND_HTTP_PROXY)!!

        val showDirectSpeed = findPreference<SwitchPreference>(Key.SHOW_DIRECT_SPEED)!!
        val ipv6Mode = findPreference<Preference>(Key.IPV6_MODE)!!
        val trafficSniffing = findPreference<Preference>(Key.TRAFFIC_SNIFFING)!!

        val bypassLan = findPreference<SwitchPreference>(Key.BYPASS_LAN)!!
        val bypassLanInCore = findPreference<SwitchPreference>(Key.BYPASS_LAN_IN_CORE)!!

        val remoteDns = findPreference<EditTextPreference>(Key.REMOTE_DNS)!!
        val directDns = findPreference<EditTextPreference>(Key.DIRECT_DNS)!!
        val enableDnsRouting = findPreference<SwitchPreference>(Key.ENABLE_DNS_ROUTING)!!
        val enableFakeDns = findPreference<SwitchPreference>(Key.ENABLE_FAKEDNS)!!

        val logLevel = findPreference<LongClickListPreference>(Key.LOG_LEVEL)!!
        val mtu = findPreference<MTUPreference>(Key.MTU)!!
        globalCustomConfig = findPreference(Key.GLOBAL_CUSTOM_CONFIG)!!
        globalCustomConfig.useConfigStore(Key.GLOBAL_CUSTOM_CONFIG)

        logLevel.dialogLayoutResource = R.layout.layout_loglevel_help
        logLevel.setOnPreferenceChangeListener { _, _ ->
            needRestart()
            true
        }
        logLevel.setOnLongClickListener {
            if (context == null) return@setOnLongClickListener true

            val view = EditText(context).apply {
                inputType = EditorInfo.TYPE_CLASS_NUMBER
                var size = DataStore.logBufSize
                if (size == 0) size = 50
                setText(size.toString())
            }

            MaterialAlertDialogBuilder(requireContext()).setTitle("Log buffer size (kb)")
                .setView(view)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    DataStore.logBufSize = view.text.toString().toIntOrNull() ?: 50
                    if (DataStore.logBufSize <= 0) DataStore.logBufSize = 50
                    needRestart()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .showLiquid()
            true
        }

        mixedPort.setOnBindEditTextListener(EditTextPreferenceModifiers.Port)

        val metedNetwork = findPreference<Preference>(Key.METERED_NETWORK)!!
        if (Build.VERSION.SDK_INT < 28) {
            metedNetwork.remove()
        }
        findPreference<Preference>(Key.CORE_UPDATES)!!.setOnPreferenceClickListener {
            checkCoreUpdates(it)
            true
        }

        val profileTrafficStatistics =
            findPreference<SwitchPreference>(Key.PROFILE_TRAFFIC_STATISTICS)!!
        val speedInterval = findPreference<SimpleMenuPreference>(Key.SPEED_INTERVAL)!!
        profileTrafficStatistics.isEnabled = speedInterval.value.toString() != "0"
        speedInterval.setOnPreferenceChangeListener { _, newValue ->
            profileTrafficStatistics.isEnabled = newValue.toString() != "0"
            needReload()
            true
        }

        serviceMode.setOnPreferenceChangeListener { _, _ ->
            if (DataStore.serviceState.started) SagerNet.stopService()
            true
        }

        val tunImplementation = findPreference<SimpleMenuPreference>(Key.TUN_IMPLEMENTATION)!!
        val resolveDestination = findPreference<SwitchPreference>(Key.RESOLVE_DESTINATION)!!
        val acquireWakeLock = findPreference<SwitchPreference>(Key.ACQUIRE_WAKE_LOCK)!!
        val enableClashAPI = findPreference<SwitchPreference>(Key.ENABLE_CLASH_API)!!
        val yacdURL = findPreference<EditTextPreference>(Key.YACD_URL)!!
        yacdURL.isEnabled = enableClashAPI.isChecked
        yacdURL.setOnPreferenceChangeListener { _, newValue ->
            val trimmed = newValue.toString().trim()
            if (trimmed.isEmpty()) {
                DataStore.yacdURL = "http://127.0.0.1:9090/ui"
                yacdURL.text = DataStore.yacdURL
                false
            } else {
                true
            }
        }
        enableClashAPI.setOnPreferenceChangeListener { _, newValue ->
            val enabled = newValue as Boolean
            yacdURL.isEnabled = enabled
            (activity as MainActivity?)?.refreshNavMenu(enabled)
            needReload()
            true
        }

        val liquidJellyPref = findPreference<Preference>(Key.LIQUID_JELLY_MODE)!!
        val liquidDialogBlurPref = findPreference<Preference>(Key.LIQUID_DIALOG_BLUR_LEVEL)!!
        val liquidAmbientGlowPref = findPreference<Preference>(Key.LIQUID_AMBIENT_GLOW_LEVEL)!!
        val liquidScrollEffectPref = findPreference<Preference>(Key.LIQUID_SCROLL_EFFECT_LEVEL)!!

        findPreference<SwitchPreference>(Key.CLASSIC_UI)!!.setOnPreferenceChangeListener { _, enabled ->
            DataStore.classicUi = enabled as Boolean
            ActivityCompat.recreate(requireActivity())
            false
        }
        if (DataStore.classicUi) {
            listOf(
                Key.LIQUID_JELLY_MODE,
                Key.LIQUID_DIALOG_BLUR_LEVEL,
                Key.LIQUID_AMBIENT_GLOW_LEVEL,
                Key.LIQUID_SCROLL_EFFECT_LEVEL,
                Key.LIQUID_HAPTICS,
            ).forEach { key ->
                findPreference<Preference>(key)?.isVisible = false
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            liquidDialogBlurPref.remove()
        }

        fun refreshLiquidIntensitySummaries() {
            val ctx = requireContext()
            liquidJellyPref.summary = LiquidIntensityDialog.formatSummary(ctx, DataStore.liquidJellyMode)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                liquidDialogBlurPref.summary = LiquidIntensityDialog.formatSummary(ctx, DataStore.liquidDialogBlurLevel)
            }
            liquidAmbientGlowPref.summary = LiquidIntensityDialog.formatSummary(ctx, DataStore.liquidAmbientGlowLevel)
            liquidScrollEffectPref.summary = LiquidIntensityDialog.formatSummary(ctx, DataStore.liquidScrollEffectLevel)
        }
        refreshLiquidIntensitySummaries()

        liquidJellyPref.setOnPreferenceClickListener {
            LiquidIntensityDialog.show(
                context = requireContext(),
                title = getString(R.string.liquid_jelly_mode),
                subtitle = getString(R.string.liquid_jelly_mode_summary),
                currentLevel = DataStore.liquidJellyMode,
                recommendedLevel = 1,
                anchor = listView,
            ) { level ->
                DataStore.liquidJellyMode = level
                refreshLiquidIntensitySummaries()
            }
            true
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            liquidDialogBlurPref.setOnPreferenceClickListener {
                LiquidIntensityDialog.show(
                    context = requireContext(),
                    title = getString(R.string.liquid_dialog_blur),
                    subtitle = getString(R.string.liquid_dialog_blur_summary),
                    currentLevel = DataStore.liquidDialogBlurLevel,
                    recommendedLevel = 3,
                    anchor = listView,
                    onPreview = { level, dialog ->
                        if (dialog.isShowing) {
                            dialog.window?.let { win -> LiquidGlass.applyWindowBlur(win, level) }
                        }
                    },
                ) { level ->
                    DataStore.liquidDialogBlurLevel = level
                    refreshLiquidIntensitySummaries()
                }
                true
            }
        }

        liquidAmbientGlowPref.setOnPreferenceClickListener {
            val act = requireActivity()
            fun applyGlow(level: Int) {
                if (act is MainActivity) {
                    act.refreshAmbientCanvas(levelOverride = level)
                } else {
                    act.window.setBackgroundDrawable(LiquidGlass.createAmbientCanvas(act, levelOverride = level))
                }
            }
            LiquidIntensityDialog.show(
                context = requireContext(),
                title = getString(R.string.liquid_ambient_glow),
                subtitle = getString(R.string.liquid_ambient_glow_summary),
                currentLevel = DataStore.liquidAmbientGlowLevel,
                recommendedLevel = 1,
                anchor = listView,
                onPreview = { level, _ -> applyGlow(level) },
            ) { level ->
                DataStore.liquidAmbientGlowLevel = level
                applyGlow(level)
                refreshLiquidIntensitySummaries()
            }
            true
        }

        liquidScrollEffectPref.setOnPreferenceClickListener {
            LiquidIntensityDialog.show(
                context = requireContext(),
                title = getString(R.string.liquid_scroll_effect),
                subtitle = getString(R.string.liquid_scroll_effect_summary),
                currentLevel = DataStore.liquidScrollEffectLevel,
                recommendedLevel = 1,
                anchor = listView,
            ) { level ->
                DataStore.liquidScrollEffectLevel = level
                refreshLiquidIntensitySummaries()
            }
            true
        }

        connectionTestConcurrentMenu = findPreference(Key.CONNECTION_TEST_CONCURRENT_MENU)!!
        fun refreshConcurrentPref() {
            val current = DataStore.connectionTestConcurrent
            connectionTestConcurrentMenu.value = current.toString()
            connectionTestConcurrentMenu.summary =
                getString(R.string.connection_test_concurrent_summary, current)
        }
        refreshConcurrentPref()
        connectionTestConcurrentMenu.setOnPreferenceChangeListener { _, newValue ->
            val count = newValue.toString().toIntOrNull()?.coerceIn(1, 64) ?: 5
            DataStore.connectionTestConcurrent = count
            refreshConcurrentPref()
            true
        }
        val connectionTestURL = findPreference<UrlTestPreference>(Key.CONNECTION_TEST_URL)
        connectionTestURL?.let { urlPref ->
            val existingListener = urlPref.onPreferenceChangeListener
            urlPref.setOnPreferenceChangeListener { pref, newValue ->
                val result = existingListener?.onPreferenceChange(pref, newValue) ?: true
                if (result) {
                    refreshConcurrentPref()
                }
                result
            }
        }

        mixedPort.onPreferenceChangeListener = reloadListener
        appendHttpProxy.onPreferenceChangeListener = reloadListener
        showDirectSpeed.onPreferenceChangeListener = reloadListener
        trafficSniffing.onPreferenceChangeListener = reloadListener
        bypassLan.onPreferenceChangeListener = reloadListener
        bypassLanInCore.onPreferenceChangeListener = reloadListener
        mtu.onPreferenceChangeListener = reloadListener

        enableFakeDns.onPreferenceChangeListener = reloadListener
        remoteDns.onPreferenceChangeListener = reloadListener
        directDns.onPreferenceChangeListener = reloadListener
        enableDnsRouting.onPreferenceChangeListener = reloadListener

        ipv6Mode.onPreferenceChangeListener = reloadListener
        allowAccess.onPreferenceChangeListener = reloadListener

        resolveDestination.onPreferenceChangeListener = reloadListener
        tunImplementation.onPreferenceChangeListener = reloadListener
        acquireWakeLock.onPreferenceChangeListener = reloadListener
        globalCustomConfig.onPreferenceChangeListener = reloadListener
    }

    override fun onResume() {
        super.onResume()
        findPreference<SwitchPreference>(Key.AUTO_CHECK_UPDATES)?.isChecked = DataStore.autoCheckUpdates

        if (::globalCustomConfig.isInitialized) {
            globalCustomConfig.notifyChanged()
        }
        if (::connectionTestConcurrentMenu.isInitialized) {
            val current = DataStore.connectionTestConcurrent
            connectionTestConcurrentMenu.value = current.toString()
            connectionTestConcurrentMenu.summary =
                getString(R.string.connection_test_concurrent_summary, current)
        }
        if (::appLanguageMenu.isInitialized) {
            appLanguageMenu.value = AppLanguage.currentTag()
        }
    }

    private fun checkCoreUpdates(pref: Preference) {
        val summary = pref.summary
        pref.isEnabled = false
        pref.setSummary(R.string.core_updates_checking)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val report = withContext(Dispatchers.IO) { CoreUpdates.check() }
                if (!isAdded) return@launch
                val unavailable = getString(R.string.core_updates_unavailable)
                val releaseInfo = report.releaseInfo
                val message = report.cores.joinToString("\n") { core ->
                    getString(R.string.core_updates_version_line, core.name,
                        core.installed ?: unavailable, core.upstream ?: unavailable,
                        core.release ?: unavailable)
                } + "\n\n" + getString(
                    when {
                        releaseInfo?.apkUrl != null && !releaseInfo.canInstallInApp ->
                            R.string.update_checksum_unavailable
                        report.apkUrl != null -> R.string.core_updates_install_note
                        else -> R.string.core_updates_no_compatible_package
                    }
                )
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.core_updates)
                    .setMessage(message)
                    .setNegativeButton(android.R.string.cancel, null)
                    .apply {
                        if (releaseInfo?.canInstallInApp == true) {
                            setPositiveButton(R.string.update_download_and_install) { _, _ ->
                                updateController.startInAppDownload(releaseInfo, listView)
                            }
                            setNeutralButton(R.string.update_open_in_browser) { _, _ ->
                                runCatching { startActivity(Intent(Intent.ACTION_VIEW, releaseInfo.htmlUrl.toUri())) }
                                    .onFailure { snackbar(R.string.core_updates_open_failed).show() }
                            }
                        } else if (releaseInfo != null) {
                            setPositiveButton(R.string.update_open_in_browser) { _, _ ->
                                runCatching { startActivity(Intent(Intent.ACTION_VIEW, releaseInfo.htmlUrl.toUri())) }
                                    .onFailure { snackbar(R.string.core_updates_open_failed).show() }
                            }
                        } else report.apkUrl?.let { url ->
                            setPositiveButton(R.string.core_updates_download) { _, _ ->
                                runCatching { startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                                    .onFailure { snackbar(R.string.core_updates_open_failed).show() }
                            }
                        }
                    }
                    .showLiquid(listView)
            } finally {
                if (isAdded) {
                    pref.isEnabled = true
                    pref.summary = summary
                }
            }
        }
    }

}
