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
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPreferenceStyle
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.utils.Theme
import io.nekohasekai.sagernet.utils.CoreUpdates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.util.Date
import moe.matsuri.nb4a.ui.*

class SettingsPreferenceFragment : LiquidPreferenceFragment() {

    private lateinit var isProxyApps: SwitchPreference
    private lateinit var metaAutoRouting: SwitchPreference
    private lateinit var metaRoutingStatus: Preference
    private lateinit var editProxyApps: Preference

    private lateinit var globalCustomConfig: EditConfigPreference

    private lateinit var connectionTestConcurrentMenu: SimpleMenuPreference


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
        bindAppRouting()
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

        serviceMode.setOnPreferenceChangeListener { _, value ->
            if (DataStore.serviceState.started) SagerNet.stopService()
            refreshAppRouting(value == Key.MODE_VPN)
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

        val liquidDialogBlur = findPreference<SwitchPreference>(Key.LIQUID_DIALOG_BLUR)!!
        findPreference<SwitchPreference>(Key.CLASSIC_UI)!!.setOnPreferenceChangeListener { _, enabled ->
            DataStore.classicUi = enabled as Boolean
            ActivityCompat.recreate(requireActivity())
            false
        }
        if (DataStore.classicUi) {
            listOf(Key.LIQUID_JELLY_MODE, Key.LIQUID_DIALOG_BLUR, Key.LIQUID_AMBIENT_GLOW,
                Key.LIQUID_SCROLL_EFFECT, Key.LIQUID_HAPTICS).forEach { key ->
                findPreference<Preference>(key)?.isVisible = false
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            liquidDialogBlur.remove()
        }
        val liquidAmbientGlow = findPreference<SwitchPreference>(Key.LIQUID_AMBIENT_GLOW)!!
        liquidAmbientGlow.setOnPreferenceChangeListener { _, newValue ->
            DataStore.liquidAmbientGlow = newValue as Boolean
            ActivityCompat.recreate(requireActivity())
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

        if (::isProxyApps.isInitialized) {
            refreshAppRouting()
        }
        if (::globalCustomConfig.isInitialized) {
            globalCustomConfig.notifyChanged()
        }
        if (::connectionTestConcurrentMenu.isInitialized) {
            val current = DataStore.connectionTestConcurrent
            connectionTestConcurrentMenu.value = current.toString()
            connectionTestConcurrentMenu.summary =
                getString(R.string.connection_test_concurrent_summary, current)
        }
    }

    private fun bindAppRouting() {
        isProxyApps = findPreference(Key.PROXY_APPS)!!
        metaAutoRouting = findPreference(Key.META_AUTO_ROUTING)!!
        metaRoutingStatus = findPreference("metaRoutingStatus")!!
        editProxyApps = findPreference("editProxyApps")!!
        isProxyApps.setOnPreferenceChangeListener { _, value ->
            val enable = value as Boolean
            DataStore.proxyApps = enable
            if (enable) {
                DataStore.dirty = true
                openAppList()
            }
            refreshAppRouting()
            false
        }
        metaAutoRouting.setOnPreferenceChangeListener { _, value ->
            DataStore.metaAutoRouting = value as Boolean
            refreshAppRouting()
            false
        }
        metaRoutingStatus.setOnPreferenceClickListener {
            showMetaRoutingStatus()
            true
        }
        editProxyApps.setOnPreferenceClickListener {
            openAppList()
            true
        }
        refreshAppRouting()
    }

    private fun refreshAppRouting(vpn: Boolean = DataStore.serviceMode == Key.MODE_VPN) {
        val proxyAppsEnabled = DataStore.proxyApps
        val metaEnabled = DataStore.metaAutoRouting
        isProxyApps.isChecked = proxyAppsEnabled
        metaAutoRouting.isChecked = metaEnabled
        isProxyApps.isEnabled = vpn
        metaAutoRouting.isEnabled = vpn
        metaRoutingStatus.isVisible = vpn && metaEnabled
        editProxyApps.isVisible = vpn && proxyAppsEnabled
        val selectedCount = DataStore.individual.lineSequence().count { it.isNotBlank() }
        editProxyApps.summary = if (selectedCount > 0) {
            getString(
                if (DataStore.bypass) R.string.edit_proxy_apps_summary_bypass
                else R.string.edit_proxy_apps_summary_proxy,
                selectedCount
            )
        } else {
            getString(if (DataStore.bypass) R.string.bypass_apps else R.string.route_proxy)
        }
    }

    private fun openAppList() {
        startActivity(Intent(requireContext(), AppManagerActivity::class.java))
    }

    private fun showMetaRoutingStatus() {
        val service = (activity as? MainActivity)?.connection?.service
        val cache = File(requireContext().filesDir, "mihomo-routing-rules.json")
        viewLifecycleOwner.lifecycleScope.launch {
            val (status, updatedAt) = withContext(Dispatchers.IO) {
                val live = runCatching { JSONObject(service?.metaRoutingStatus.orEmpty()) }.getOrNull()
                live to (live?.optLong("updated_at") ?: cache.lastModified())
            }
            val date = DateFormat.getDateTimeInstance()
            val updated = if (updatedAt > 0) date.format(Date(updatedAt))
                else getString(R.string.meta_rules_bundled)
            val message = buildString {
                appendLine(getString(R.string.meta_rules_last_update, updated))
                status?.optString("revision")?.takeIf { it.isNotBlank() }?.let {
                    appendLine(getString(R.string.meta_rules_revision, it.take(12)))
                }
                appendLine()
                val match = status?.optJSONObject("decision")
                if (match == null) {
                    append(getString(R.string.meta_rules_no_match))
                } else {
                    val action = getString(if (match.optBoolean("direct")) R.string.meta_rules_direct
                        else R.string.meta_rules_proxy)
                    append(getString(R.string.meta_rules_match, match.optString("destination"),
                        match.optString("rule"), action, date.format(Date(match.optLong("at")))))
                }
            }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.meta_rules_status)
                .setMessage(message)
                .setNeutralButton(R.string.meta_rules_refresh_view) { _, _ -> showMetaRoutingStatus() }
                .setPositiveButton(android.R.string.ok, null)
                .showLiquid(listView)
        }
    }

    private fun checkCoreUpdates(pref: Preference) {
        val summary = pref.summary
        pref.isEnabled = false
        pref.setSummary(R.string.core_updates_checking)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val report = withContext(Dispatchers.IO) { CoreUpdates.check() }
                val unavailable = getString(R.string.core_updates_unavailable)
                val message = report.cores.joinToString("\n") { core ->
                    getString(R.string.core_updates_version_line, core.name,
                        core.installed ?: unavailable, core.upstream ?: unavailable,
                        core.release ?: unavailable)
                } + "\n\n" + getString(
                    if (report.apkUrl != null) R.string.core_updates_install_note
                    else R.string.core_updates_no_compatible_package
                )
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.core_updates)
                    .setMessage(message)
                    .setNegativeButton(android.R.string.cancel, null)
                    .apply {
                        report.apkUrl?.let { url ->
                            setPositiveButton(R.string.core_updates_download) { _, _ ->
                                runCatching { startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
                                    .onFailure { snackbar(R.string.core_updates_open_failed).show() }
                            }
                        }
                    }
                    .showLiquid(listView)
            } finally {
                pref.isEnabled = true
                pref.summary = summary
            }
        }
    }

}
