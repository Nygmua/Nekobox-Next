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
import io.nekohasekai.sagernet.ktx.snackbar
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPreferenceStyle
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.ui.theme.LiquidPreferenceFragment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.DateFormat
import java.util.Date

class AppProxyPreferenceFragment : LiquidPreferenceFragment() {

    companion object {
        private const val ROUTING_CHECK_URL = "https://ip.net.coffee"
        private const val KEY_META_STATUS = "metaRoutingStatus"
        private const val KEY_ROUTING_CHECK = "routingCheckSite"
        private const val KEY_ROUTING_NOTICE = "routingNotice"
    }

    private val chooseApps = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) needReload()
    }

    private lateinit var editProxyApps: Preference
    private lateinit var metaAutoRouting: SwitchPreference
    private lateinit var metaRoutingStatus: Preference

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
                if (getItem(position)?.key == KEY_ROUTING_NOTICE) {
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
        metaRoutingStatus = findPreference(KEY_META_STATUS)!!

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
        metaRoutingStatus.setOnPreferenceClickListener {
            showMetaRoutingStatus()
            true
        }

        findPreference<Preference>(KEY_ROUTING_CHECK)!!.setOnPreferenceClickListener {
            openRoutingCheckSite()
            true
        }

        refreshAppRouting()
    }

    override fun onResume() {
        super.onResume()
        if (::editProxyApps.isInitialized) {
            refreshAppRouting()
        }
    }

    private fun refreshAppRouting(vpn: Boolean = DataStore.serviceMode == Key.MODE_VPN) {
        val routing = DataStore.vpnAppRouting
        val metaEnabled = DataStore.metaAutoRouting
        metaAutoRouting.isChecked = metaEnabled
        editProxyApps.isEnabled = vpn
        metaAutoRouting.isEnabled = vpn
        metaRoutingStatus.isVisible = vpn && metaEnabled
        editProxyApps.summary = if (!vpn) {
            getString(R.string.app_proxy_vpn_only_hint)
        } else {
            when (routing.scope) {
                VpnAppScope.ALL -> getString(R.string.app_scope_all_hint)
                VpnAppScope.BYPASS -> getString(R.string.edit_proxy_apps_summary_bypass, routing.selected.size)
                VpnAppScope.INCLUDE -> getString(R.string.edit_proxy_apps_summary_proxy, routing.selected.size)
            }
        }
    }

    private fun openRoutingCheckSite() {
        val ctx = requireContext()
        runCatching {
            ctx.launchCustomTab(ROUTING_CHECK_URL)
        }.onFailure {
            runCatching {
                startActivity(Intent(Intent.ACTION_VIEW, ROUTING_CHECK_URL.toUri()))
            }.onFailure {
                snackbar(R.string.routing_check_open_failed).show()
            }
        }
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
                    val action = getString(
                        if (match.optBoolean("direct")) R.string.meta_rules_direct
                        else R.string.meta_rules_proxy
                    )
                    append(
                        getString(
                            R.string.meta_rules_match,
                            match.optString("destination"),
                            match.optString("rule"),
                            action,
                            date.format(Date(match.optLong("at")))
                        )
                    )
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
