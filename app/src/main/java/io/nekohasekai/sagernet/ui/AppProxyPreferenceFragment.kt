package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import androidx.preference.Preference
import androidx.preference.PreferenceGroupAdapter
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import androidx.preference.SwitchPreference
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.VpnAppScope
import io.nekohasekai.sagernet.ktx.FixedLinearLayoutManager
import io.nekohasekai.sagernet.ktx.launchCustomTab
import io.nekohasekai.sagernet.ktx.needReload
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.ktx.snackbar
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPreferenceStyle
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.ui.theme.LiquidPreferenceFragment
import io.nekohasekai.sagernet.utils.PackageCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import libcore.Libcore
import moe.matsuri.nb4a.ui.SimpleMenuPreference
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

class AppProxyPreferenceFragment : LiquidPreferenceFragment() {

    companion object {
        private const val ROUTING_CHECK_URL = "https://ip.net.coffee"
        private const val SOURCE_METACUBEX = "MetaCubeX/meta-rules-dat"
        private const val SOURCE_DUSTINWIN = "DustinWin/ruleset_geodata"
        private const val KEY_META_RULES = "metaRules"
        private const val KEY_META_RULES_REFRESH = "metaRulesRefresh"
        private const val KEY_META_STATUS = "metaRoutingStatus"
        private const val KEY_ROUTING_CHECK = "routingCheckSite"
        private const val KEY_ROUTING_NOTICE = "routingNotice"
    }

    private val chooseApps = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) needReload()
    }

    private lateinit var editProxyApps: Preference
    private lateinit var metaAutoRouting: SwitchPreference
    private lateinit var metaRuleSource: SimpleMenuPreference
    private lateinit var metaRoutingMode: SimpleMenuPreference
    private lateinit var metaBlockAds: SwitchPreference
    private lateinit var metaRulesRefresh: Preference
    private lateinit var metaRoutingStatus: Preference
    private lateinit var metaRules: Preference
    private var rulesRefresh: Job? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (!DataStore.classicUi) {
            setDivider(ColorDrawable(Color.TRANSPARENT))
            setDividerHeight(0)
        }
        listView.layoutManager = FixedLinearLayoutManager(listView)
        listView.applyLiquidPreferenceStyle()
    }

    @SuppressLint("RestrictedApi")
    override fun onCreateAdapter(preferenceScreen: PreferenceScreen): RecyclerView.Adapter<*> {
        val classic = LiquidGlass.isClassic()
        return object : PreferenceGroupAdapter(preferenceScreen) {
            override fun onBindViewHolder(holder: PreferenceViewHolder, position: Int) {
                super.onBindViewHolder(holder, position)
                if (!classic) {
                    LiquidGlass.bindPreferenceRow(holder.itemView)
                }
                val key = getItem(position)?.key
                if (key == KEY_ROUTING_NOTICE || key == KEY_META_RULES) {
                    holder.itemView.findViewById<TextView>(android.R.id.title)?.apply {
                        isSingleLine = false
                        maxLines = 2
                    }
                    holder.itemView.findViewById<TextView>(android.R.id.summary)?.apply {
                        maxLines = Int.MAX_VALUE
                        ellipsize = null
                    }
                }
            }
        }
    }

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        preferenceManager.preferenceDataStore = DataStore.configurationStore
        DataStore.initGlobal()
        addPreferencesFromResource(R.xml.app_proxy_preferences)

        editProxyApps = findPreference(Key.VPN_APP_ROUTING)!!
        metaAutoRouting = findPreference(Key.META_AUTO_ROUTING)!!
        metaRuleSource = findPreference(Key.META_RULE_SOURCE)!!
        metaRoutingMode = findPreference(Key.META_ROUTING_MODE)!!
        metaBlockAds = findPreference(Key.META_BLOCK_ADS)!!
        metaRulesRefresh = findPreference(KEY_META_RULES_REFRESH)!!
        metaRoutingStatus = findPreference(KEY_META_STATUS)!!
        metaRules = findPreference(KEY_META_RULES)!!

        editProxyApps.setOnPreferenceClickListener {
            chooseApps.launch(Intent(requireContext(), AppManagerActivity::class.java))
            true
        }
        metaAutoRouting.setOnPreferenceChangeListener { _, value ->
            DataStore.metaAutoRouting = value as Boolean
            refreshAppRouting()
            needReload()
            false
        }
        metaRuleSource.setOnPreferenceChangeListener { _, value ->
            DataStore.metaRuleSource = value.toString()
            metaRuleSource.value = DataStore.metaRuleSource
            refreshMetaRulesOnce()
            needReload()
            false
        }
        metaRoutingMode.setOnPreferenceChangeListener { _, value ->
            DataStore.metaRoutingMode = value.toString()
            metaRoutingMode.value = DataStore.metaRoutingMode
            needReload()
            false
        }
        metaBlockAds.setOnPreferenceChangeListener { _, value ->
            DataStore.metaBlockAds = value as Boolean
            metaBlockAds.isChecked = DataStore.metaBlockAds
            needReload()
            false
        }
        metaRulesRefresh.setOnPreferenceClickListener {
            triggerRuleRefreshNow()
            true
        }
        metaRules.setOnPreferenceClickListener {
            val repo = if (DataStore.metaRuleSource == "dustinwin") SOURCE_DUSTINWIN else SOURCE_METACUBEX
            openWebsite("https://github.com/$repo")
            true
        }
        metaRoutingStatus.setOnPreferenceClickListener {
            showMetaRoutingStatus()
            true
        }

        findPreference<Preference>(KEY_ROUTING_CHECK)!!.setOnPreferenceClickListener {
            openWebsite(ROUTING_CHECK_URL)
            true
        }

        refreshAppRouting()
    }

    override fun onResume() {
        super.onResume()
        if (::editProxyApps.isInitialized) {
            refreshAppRouting()
            rulesRefresh?.cancel()
            rulesRefresh = viewLifecycleOwner.lifecycleScope.launch {
                while (true) {
                    val status = readMetaStatus()
                    showMetaRules(status)
                    delay(30_000)
                }
            }
        }
    }

    override fun onPause() {
        rulesRefresh?.cancel()
        super.onPause()
    }

    private fun refreshMetaRulesOnce() {
        viewLifecycleOwner.lifecycleScope.launch {
            showMetaRules(readMetaStatus())
        }
    }

    private fun triggerRuleRefreshNow() {
        metaRulesRefresh.isEnabled = false
        metaRulesRefresh.setSummary(R.string.meta_rules_refreshing)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val service = (activity as? MainActivity)?.connection?.service
                val selectedSource = DataStore.metaRuleSource
                val updatedJson = withContext(Dispatchers.IO) {
                    val runningRaw = runCatching { service?.metaRoutingStatus.orEmpty() }.getOrDefault("")
                    val runningObj = runCatching { JSONObject(runningRaw) }.getOrNull()
                    val runningSourceId = runningObj?.optString("source_id").orEmpty()
                    if (service != null && runningObj != null && runningSourceId == selectedSource) {
                        service.refreshMetaRules()
                    } else {
                        val socksPort = if (DataStore.serviceState.connected) DataStore.mixedPort else 0
                        Libcore.refreshCachedMetaRules(selectedSource, socksPort)
                    }
                }
                val parsed = runCatching { JSONObject(updatedJson) }.getOrNull()
                if (!isAdded) return@launch
                if (parsed != null) {
                    showMetaRules(MetaStatus(parsed, DataStore.serviceState.connected))
                } else {
                    showMetaRules(readMetaStatus())
                }
                if (isAdded) snackbar(R.string.meta_rules_refresh_success).show()
            } catch (e: Exception) {
                if (isAdded) snackbar(getString(R.string.meta_rules_refresh_failed, e.readableMessage)).show()
            } finally {
                if (isAdded) {
                    metaRulesRefresh.isEnabled = true
                    metaRulesRefresh.setSummary(R.string.meta_rules_refresh_now_summary)
                }
            }
        }
    }

    private fun refreshAppRouting(vpn: Boolean = DataStore.serviceMode == Key.MODE_VPN) {
        val routing = DataStore.vpnAppRouting
        val metaEnabled = DataStore.metaAutoRouting
        val showMetaOptions = vpn && metaEnabled
        metaAutoRouting.isChecked = metaEnabled
        editProxyApps.isEnabled = vpn
        metaAutoRouting.isEnabled = vpn
        metaRuleSource.isVisible = showMetaOptions
        metaRoutingMode.isVisible = showMetaOptions
        metaBlockAds.isVisible = showMetaOptions
        metaRulesRefresh.isVisible = showMetaOptions
        metaRules.isVisible = showMetaOptions
        metaRoutingStatus.isVisible = showMetaOptions

        metaRuleSource.value = DataStore.metaRuleSource
        metaRoutingMode.value = DataStore.metaRoutingMode
        metaBlockAds.isChecked = DataStore.metaBlockAds

        editProxyApps.summary = if (!vpn) {
            getString(R.string.app_proxy_vpn_only_hint)
        } else {
            val bypassedCount = routing.activeBypassed.size
            val forcedCount = routing.activeForcedProxy.size
            when (routing.scope) {
                VpnAppScope.ALL, VpnAppScope.BYPASS -> {
                    if (bypassedCount == 0 && forcedCount == 0) {
                        getString(R.string.app_scope_smart_summary_default)
                    } else {
                        getString(R.string.app_scope_smart_summary_counts, bypassedCount, forcedCount)
                    }
                }
                VpnAppScope.INCLUDE -> {
                    if (forcedCount == 0) {
                        getString(R.string.edit_proxy_apps_summary_proxy, routing.selected.size)
                    } else {
                        getString(R.string.edit_proxy_apps_summary_proxy_forced, routing.selected.size, forcedCount)
                    }
                }
            }
        }
    }

    private fun openWebsite(url: String) {
        val ctx = requireContext()
        runCatching {
            ctx.launchCustomTab(url)
        }.onFailure {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
            }.onFailure {
                snackbar(R.string.routing_open_failed).show()
            }
        }
    }

    private data class MetaStatus(val rules: JSONObject?, val active: Boolean)

    private suspend fun readMetaStatus(): MetaStatus {
        val service = (activity as? MainActivity)?.connection?.service
        val selectedSource = DataStore.metaRuleSource
        return withContext(Dispatchers.IO) {
            val active = runCatching { JSONObject(service?.metaRoutingStatus.orEmpty()) }.getOrNull()
            if (active != null && (active.optString("source_id").isEmpty() || active.optString("source_id") == selectedSource)) {
                MetaStatus(active, true)
            } else {
                val cached = runCatching {
                    JSONObject(Libcore.cachedMetaRoutingStatusForSource(selectedSource))
                }.getOrNull() ?: runCatching {
                    JSONObject(Libcore.cachedMetaRoutingStatus())
                }.getOrNull()
                MetaStatus(cached, active != null)
            }
        }
    }

    private fun showMetaRules(status: MetaStatus) {
        val rules = status.rules
        val date = DateFormat.getDateTimeInstance()
        val updated = rules?.optLong("updated_at") ?: 0L
        val checked = rules?.optLong("checked_at") ?: 0L
        val ruleSets = rules?.optInt("rule_sets") ?: 0
        val fallbackSource = if (DataStore.metaRuleSource == "dustinwin") SOURCE_DUSTINWIN else SOURCE_METACUBEX
        metaRules.summary = buildString {
            appendLine(getString(R.string.meta_rules_source, rules?.optString("source", fallbackSource)?.ifBlank { fallbackSource } ?: fallbackSource))
            if (ruleSets > 0) {
                appendLine(getString(R.string.meta_rules_sets_count, ruleSets))
            }
            rules?.optString("revision")?.takeIf(String::isNotBlank)?.let {
                appendLine(getString(R.string.meta_rules_revision, it.take(12)))
            }
            appendLine(getString(R.string.meta_rules_last_update, if (updated > 0) date.format(Date(updated))
                else getString(R.string.meta_rules_no_update)))
            if (checked > 0) {
                appendLine(getString(R.string.meta_rules_last_check, date.format(Date(checked))))
            }
            append(getString(R.string.meta_rules_schedule))
        }
        val summary = when {
            DataStore.serviceMode != Key.MODE_VPN -> R.string.app_proxy_vpn_only_hint
            !DataStore.metaAutoRouting -> R.string.app_scope_meta_off
            status.active -> R.string.app_scope_meta_on
            DataStore.serviceState.connected -> R.string.meta_rules_not_active
            else -> R.string.meta_rules_on_connect
        }
        metaAutoRouting.setSummary(summary)
    }

    private fun showMetaRoutingStatus() {
        viewLifecycleOwner.lifecycleScope.launch {
            val status = readMetaStatus()
            if (!isAdded) return@launch
            showMetaRules(status)
            val entries = status.rules?.optJSONArray("decisions")
            val matches = if (entries != null) {
                (0 until entries.length()).mapNotNull(entries::optJSONObject)
            } else listOfNotNull(status.rules?.optJSONObject("decision"))
            val message = if (matches.isEmpty()) {
                getString(R.string.meta_rules_no_match)
            } else {
                val names = withContext(Dispatchers.IO) {
                    PackageCache.awaitLoadSync()
                    matches.map { it.optInt("uid", -1) }.distinct().associateWith { uid ->
                        PackageCache[uid]?.singleOrNull()?.let(PackageCache::loadLabel)
                    }
                }
                if (!isAdded) return@launch
                val date = DateFormat.getDateTimeInstance()
                matches.joinToString("\n\n", prefix = getString(R.string.meta_rules_status_summary) + "\n\n") { match ->
                    val uid = match.optInt("uid", -1)
                    val appName = names[uid] ?: if (uid >= 0) getString(R.string.meta_rules_app_uid, uid)
                        else getString(R.string.meta_rules_app_unknown)
                    val action = match.optString("action")
                    val outbound = when {
                        action == "reject" -> getString(R.string.meta_rules_rejected)
                        match.optBoolean("direct") -> getString(R.string.meta_rules_direct)
                        else -> getString(R.string.meta_rules_proxy)
                    }
                    val result = if (match.optBoolean("succeeded", true)) outbound
                        else getString(R.string.meta_rules_connection_failed, outbound)
                    getString(R.string.meta_rules_match, appName, match.optString("destination"),
                        match.optString("rule"), result, date.format(Date(match.optLong("at"))))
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

}
