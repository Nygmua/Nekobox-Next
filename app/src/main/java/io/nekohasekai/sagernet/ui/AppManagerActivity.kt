package io.nekohasekai.sagernet.ui

import android.content.BroadcastReceiver
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Process
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DefaultItemAnimator
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.simplecityapps.recyclerview_fastscroll.views.FastScrollRecyclerView
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.database.AppRouteAction
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.VpnAppRouting
import io.nekohasekai.sagernet.database.VpnAppScope
import io.nekohasekai.sagernet.databinding.LayoutAppsBinding
import io.nekohasekai.sagernet.databinding.LayoutAppsItemBinding
import io.nekohasekai.sagernet.ktx.listenForPackageChanges
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidJellyScroll
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.bindLiquidLeftIcon
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playIconSpring
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassCard
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassChip
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPillBadge
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.utils.DefaultAppRouting
import io.nekohasekai.sagernet.utils.PackageCache
import io.nekohasekai.sagernet.widget.ListListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppManagerActivity : ThemedActivity() {
    private companion object {
        const val SWITCH = "switch"
        const val INITIAL = "initialRouting"
    }

    private class AppEntry(
        private val pm: PackageManager, private val appInfo: ApplicationInfo,
        val packageName: String,
    ) {
        val name: CharSequence = appInfo.loadLabel(pm)    // cached for sorting
        val icon: Drawable get() = appInfo.loadIcon(pm)
        val uid get() = appInfo.uid
        val sys get() = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
    }

    private inner class AppViewHolder(val binding: LayoutAppsItemBinding) : RecyclerView.ViewHolder(
        binding.root
    ),
        View.OnClickListener {
        private lateinit var item: AppEntry
        private var lastSelected: Boolean? = null

        init {
            if (!LiquidGlass.isClassic()) {
                val iconRadius = LiquidGlass.dp(binding.root.context, 10f)
                binding.itemicon.outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setRoundRect(0, 0, v.width, v.height, iconRadius)
                    }
                }
                binding.itemicon.clipToOutline = true
                binding.content.bindLiquidLeftIcon(binding.itemicon)
                binding.content.attachJellyTouch(
                    squashX = 0.94f,
                    squashY = 0.90f,
                    popVelocityX = 2.9f,
                    popVelocityY = 3.5f,
                    tiltDegrees = 1.8f,
                    cornerRadiusDp = 20f,
                    leftIcon = binding.itemicon
                )
            }
            binding.root.setOnClickListener(this)
            binding.actionBadge.setOnClickListener {
                cycleAppAction(item, binding)
            }
        }

        fun bind(app: AppEntry) {
            item = app
            binding.itemicon.setImageDrawable(app.icon)
            binding.title.text = app.name
            handlePayload(listOf(SWITCH))
        }

        fun handlePayload(payloads: List<String>) {
            if (payloads.contains(SWITCH)) {
                val action = actionForEntry(item)
                val ctx = binding.root.context
                val isCustom = isCustomized(item)

                val (badgeTextRes, badgeColor, statusDescRes) = when (action) {
                    AppRouteAction.DEFAULT -> Triple(
                        if (DataStore.metaAutoRouting) R.string.app_action_default_meta else R.string.app_action_default_vpn,
                        LiquidGlass.inkSecondary(ctx),
                        if (DataStore.metaAutoRouting) R.string.app_status_default_meta else R.string.app_vpn_included
                    )
                    AppRouteAction.BYPASS -> Triple(
                        R.string.app_action_bypass,
                        ContextCompat.getColor(ctx, R.color.material_green_500),
                        R.string.app_vpn_bypassed
                    )
                    AppRouteAction.FORCE_PROXY -> Triple(
                        R.string.app_action_force_proxy,
                        LiquidGlass.accentColor(ctx),
                        R.string.app_status_force_proxy
                    )
                }

                binding.desc.maxLines = 2
                binding.desc.text = getString(R.string.app_vpn_status, getString(statusDescRes), item.packageName, item.uid)
                binding.root.isClickable = true
                binding.itemcheck.isVisible = false
                binding.actionBadge.isVisible = true
                binding.actionBadge.setText(badgeTextRes)
                binding.actionBadge.setTextColor(badgeColor)
                if (LiquidGlass.isClassic()) {
                    binding.actionBadge.background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = LiquidGlass.dp(ctx, 999f)
                        setColor(ColorUtils.setAlphaComponent(badgeColor, 20))
                        setStroke(LiquidGlass.dpPx(ctx, 1f).coerceAtLeast(1), ColorUtils.setAlphaComponent(badgeColor, 128))
                    }
                } else {
                    binding.actionBadge.applyLiquidPillBadge(badgeColor)
                }

                if (lastSelected != isCustom) {
                    lastSelected = isCustom
                    binding.content.applyLiquidGlassCard(selected = isCustom, cornerRadiusDp = 20f)
                }
            }
        }

        override fun onClick(v: View?) {
            showAppActionDialog(item, binding)
        }
    }

    private inner class AppsAdapter : RecyclerView.Adapter<AppViewHolder>(), FastScrollRecyclerView.SectionedAdapter {
        var filteredApps = emptyList<AppEntry>()

        override fun onBindViewHolder(holder: AppViewHolder, position: Int) =
            holder.bind(filteredApps[position])

        override fun onBindViewHolder(holder: AppViewHolder, position: Int, payloads: List<Any>) {
            if (payloads.isNotEmpty()) {
                @Suppress("UNCHECKED_CAST") holder.handlePayload(payloads as List<String>)
                return
            }
            onBindViewHolder(holder, position)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AppViewHolder =
            AppViewHolder(LayoutAppsItemBinding.inflate(layoutInflater, parent, false))

        override fun getItemCount(): Int = filteredApps.size

        fun filter() {
            val query = binding.search.text.toString().trim()
            val onlyCustomized = binding.filterCustomized.isChecked
            filteredApps = apps.filter {
                (binding.showSystemApps.isChecked || !it.sys) &&
                    (!onlyCustomized || isCustomized(it)) &&
                    (query.isEmpty() ||
                        it.name.contains(query, true) ||
                        it.packageName.contains(query, true) ||
                        it.uid.toString().contains(query))
            }
            notifyDataSetChanged()
        }

        override fun getSectionName(position: Int) =
            filteredApps.getOrNull(position)?.name?.firstOrNull()?.toString().orEmpty()
    }

    private lateinit var binding: LayoutAppsBinding
    private val appsAdapter = AppsAdapter()
    private var routing = DataStore.vpnAppRouting
    private lateinit var initialRouting: VpnAppRouting
    private var bypassedUids = emptySet<Int>()
    private var includedUids = emptySet<Int>()
    private var forcedProxyUids = emptySet<Int>()
    private var loader: Job? = null
    private var autoSelectJob: Job? = null
    private var packageChanges: BroadcastReceiver? = null
    private var apps = emptyList<AppEntry>()
    private var loaded = false

    private fun actionForEntry(app: AppEntry): AppRouteAction = when (routing.scope) {
        VpnAppScope.INCLUDE -> when {
            app.uid !in includedUids -> AppRouteAction.BYPASS
            app.uid in forcedProxyUids -> AppRouteAction.FORCE_PROXY
            else -> AppRouteAction.DEFAULT
        }
        VpnAppScope.BYPASS -> when {
            app.uid in bypassedUids -> AppRouteAction.BYPASS
            app.uid in forcedProxyUids -> AppRouteAction.FORCE_PROXY
            else -> AppRouteAction.DEFAULT
        }
        VpnAppScope.ALL -> when {
            app.uid in forcedProxyUids -> AppRouteAction.FORCE_PROXY
            else -> AppRouteAction.DEFAULT
        }
    }

    private fun isCustomized(app: AppEntry): Boolean {
        val act = actionForEntry(app)
        return if (routing.scope == VpnAppScope.INCLUDE) {
            act != AppRouteAction.BYPASS
        } else {
            act != AppRouteAction.DEFAULT
        }
    }

    private fun updateSelection() {
        bypassedUids = apps.filter { it.packageName in routing.activeBypassed }.mapTo(mutableSetOf()) { it.uid }
        includedUids = apps.filter { it.packageName in routing.included }.mapTo(mutableSetOf()) { it.uid }
        forcedProxyUids = apps.filter { it.packageName in routing.activeForcedProxy }.mapTo(mutableSetOf()) { it.uid }
    }

    private fun applyAppAction(item: AppEntry, action: AppRouteAction, itemBinding: LayoutAppsItemBinding? = null) {
        val sameUid = apps.filter { it.uid == item.uid }.map { it.packageName }.toSet()
        save(routing.withAppAction(sameUid, action))
        itemBinding?.itemicon?.playIconSpring(1.06f, if (action == AppRouteAction.BYPASS) -1f else 1f)
        itemBinding?.actionBadge?.playJellyPop(0.85f)
        if (binding.filterCustomized.isChecked) {
            appsAdapter.filter()
        } else {
            appsAdapter.filteredApps.forEachIndexed { index, app ->
                if (app.uid == item.uid) appsAdapter.notifyItemChanged(index, SWITCH)
            }
        }
        showScope()
        updateSubtitle()
        invalidateOptionsMenu()
    }

    private fun cycleAppAction(item: AppEntry, itemBinding: LayoutAppsItemBinding) {
        val current = actionForEntry(item)
        val next = if (routing.scope == VpnAppScope.INCLUDE) {
            when (current) {
                AppRouteAction.BYPASS -> AppRouteAction.DEFAULT
                AppRouteAction.DEFAULT -> AppRouteAction.FORCE_PROXY
                AppRouteAction.FORCE_PROXY -> AppRouteAction.BYPASS
            }
        } else {
            when (current) {
                AppRouteAction.DEFAULT -> AppRouteAction.BYPASS
                AppRouteAction.BYPASS -> AppRouteAction.FORCE_PROXY
                AppRouteAction.FORCE_PROXY -> AppRouteAction.DEFAULT
            }
        }
        applyAppAction(item, next, itemBinding)
    }

    private fun showAppActionDialog(item: AppEntry, itemBinding: LayoutAppsItemBinding) {
        val current = actionForEntry(item)
        val metaOn = DataStore.metaAutoRouting
        val options = arrayOf(
            getString(if (metaOn) R.string.app_action_option_default_meta else R.string.app_action_option_default_vpn),
            getString(R.string.app_action_option_bypass),
            getString(R.string.app_action_option_force_proxy),
        )
        val actions = arrayOf(
            AppRouteAction.DEFAULT,
            AppRouteAction.BYPASS,
            AppRouteAction.FORCE_PROXY,
        )
        val checkedIndex = actions.indexOf(current).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle(item.name)
            .setSingleChoiceItems(options, checkedIndex) { dialog, which ->
                dialog.dismiss()
                if (actions[which] != current) {
                    applyAppAction(item, actions[which], itemBinding)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .showLiquid(itemBinding.root)
    }

    private fun updateResult() {
        val changed = routing != initialRouting
        setResult(if (changed) RESULT_OK else RESULT_CANCELED)
    }

    private fun save(next: VpnAppRouting) {
        if (next == routing) return
        autoSelectJob?.cancel()
        routing = next
        DataStore.vpnAppRouting = next
        updateSelection()
        updateResult()
    }

    private fun loadApps() {
        loader?.cancel()
        loaded = false
        updateList()
        loader = lifecycleScope.launch {
            apps = withContext(Dispatchers.IO) {
                PackageCache.reload()
                val internetUids = PackageCache.installedPackages.values.mapNotNull { it.applicationInfo?.uid }.toSet()
                PackageCache.installedApps.values.filter {
                    it.uid != Process.myUid() && it.uid in internetUids
                }.map { AppEntry(packageManager, it, it.packageName) }
            }
            loaded = true
            updateSelection()
            updateList()
        }
    }

    private fun sortRank(app: AppEntry): Int = when (actionForEntry(app)) {
        AppRouteAction.FORCE_PROXY -> 0
        AppRouteAction.BYPASS -> if (routing.scope == VpnAppScope.INCLUDE) 2 else 1
        AppRouteAction.DEFAULT -> if (routing.scope == VpnAppScope.INCLUDE) 1 else 2
    }

    private fun updateList() {
        binding.loading.isVisible = !loaded
        binding.list.isVisible = loaded && apps.isNotEmpty()
        binding.appPlaceholder.root.isVisible = loaded && apps.isEmpty()
        binding.autoSelectProxyApps.isVisible = true
        binding.autoSelectProxyApps.isEnabled = loaded
        binding.autoSelectProxyApps.setText(
            if (routing.scope == VpnAppScope.INCLUDE) R.string.app_rules_auto_select_proxy
            else R.string.app_rules_auto_select_china
        )
        if (binding.list.isVisible) {
            apps = apps.sortedWith(compareBy({ sortRank(it) }, { it.name.toString() }))
            appsAdapter.filter()
        }
        updateSubtitle()
        invalidateOptionsMenu()
    }

    private fun showScope() {
        val chip = when (routing.scope) {
            VpnAppScope.INCLUDE -> binding.appProxyModeOn
            VpnAppScope.ALL, VpnAppScope.BYPASS -> binding.appProxyModeDisable
        }
        binding.bypassGroup.check(chip.id)
        listOf(binding.appProxyModeDisable, binding.appProxyModeOn)
            .forEach { it.applyLiquidGlassChip(it.isChecked) }

        val hintRes = if (routing.scope == VpnAppScope.INCLUDE) {
            R.string.app_scope_include_interactive_hint
        } else if (DataStore.metaAutoRouting) {
            R.string.app_scope_smart_meta_hint
        } else {
            R.string.app_scope_smart_vpn_hint
        }
        binding.appRuleStatus.isVisible = true
        binding.appRuleStatus.text = getString(hintRes)
    }

    private fun updateSubtitle() {
        if (!loaded) {
            supportActionBar?.subtitle = null
            return
        }
        var defCount = 0
        var bypassCount = 0
        var forceCount = 0
        for (app in apps) {
            when (actionForEntry(app)) {
                AppRouteAction.DEFAULT -> defCount++
                AppRouteAction.BYPASS -> bypassCount++
                AppRouteAction.FORCE_PROXY -> forceCount++
            }
        }
        supportActionBar?.subtitle = getString(
            R.string.app_proxy_subtitle_three_state,
            defCount,
            bypassCount,
            forceCount
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = LayoutAppsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        initialRouting = savedInstanceState?.getString(INITIAL)?.let(VpnAppRouting::decode) ?: routing
        updateResult()

        binding.appPlaceholder.openSettings.setOnClickListener {
            val intent =
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", packageName, null)
                }
            startActivity(intent)
        }

        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setTitle(R.string.vpn_app_scope)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_navigation_close)
        }

        binding.filterCard.applyLiquidGlassCard(cornerRadiusDp = 22f)
        binding.searchBox.background = LiquidGlass.createLiquidInputDrawable(this, cornerRadiusDp = 999f)
        val iconTint = LiquidGlass.inkSecondary(this)
        binding.searchIcon.drawable?.let { DrawableCompat.setTint(DrawableCompat.wrap(it).mutate(), iconTint) }
        binding.searchClear.drawable?.let { DrawableCompat.setTint(DrawableCompat.wrap(it).mutate(), iconTint) }
        binding.searchClear.setOnClickListener {
            it.playJellyPop(0.8f)
            binding.search.setText("")
        }

        showScope()
        binding.bypassGroup.setOnCheckedChangeListener { _, checkedId ->
            val targetScope = when (checkedId) {
                R.id.appProxyModeDisable -> if (routing.bypassed.isEmpty()) VpnAppScope.ALL else VpnAppScope.BYPASS
                R.id.appProxyModeOn -> VpnAppScope.INCLUDE
                else -> return@setOnCheckedChangeListener
            }
            val wasInclude = routing.scope == VpnAppScope.INCLUDE
            val nowInclude = targetScope == VpnAppScope.INCLUDE
            if (wasInclude != nowInclude) {
                save(routing.copy(scope = targetScope))
                showScope()
                if (loaded) updateList() else loadApps()
            }
        }

        binding.filterCustomized.isChecked = false
        binding.filterCustomized.applyLiquidGlassChip(false)
        binding.filterCustomized.setOnCheckedChangeListener { chip, checked ->
            binding.filterCustomized.applyLiquidGlassChip(checked)
            chip.playJellyPop(0.8f)
            appsAdapter.filter()
        }

        binding.autoSelectProxyApps.applyLiquidGlassChip(false)
        binding.autoSelectProxyApps.setOnClickListener {
            it.playJellyPop(0.85f)
            selectProxyApp()
        }

        binding.list.layoutManager = LinearLayoutManager(this, RecyclerView.VERTICAL, false)
        binding.list.itemAnimator = DefaultItemAnimator()
        binding.list.adapter = appsAdapter
        binding.list.attachLiquidJellyScroll()

        ViewCompat.setOnApplyWindowInsetsListener(binding.root, ListListener)

        binding.search.addTextChangedListener {
            val q = it?.toString().orEmpty()
            binding.searchClear.isVisible = q.isNotEmpty()
            appsAdapter.filter()
        }

        binding.showSystemApps.isChecked = false
        binding.showSystemApps.applyLiquidGlassChip(false)
        binding.showSystemApps.setOnCheckedChangeListener { chip, checked ->
            binding.showSystemApps.applyLiquidGlassChip(checked)
            chip.playJellyPop(0.8f)
            appsAdapter.filter()
        }
        packageChanges = listenForPackageChanges(false) { loadApps() }
        loadApps()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.per_app_proxy_menu, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_invert_selections).isVisible = routing.scope == VpnAppScope.INCLUDE
        menu.findItem(R.id.action_invert_selections).isEnabled = routing.scope == VpnAppScope.INCLUDE && loaded
        menu.findItem(R.id.action_clear_selections).isEnabled = loaded
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_invert_selections -> {
                if (routing.scope == VpnAppScope.INCLUDE) {
                    val absent = routing.included - apps.map { it.packageName }.toSet()
                    val inverted = apps.filterNot { it.uid in includedUids }.map { it.packageName }
                    val nextIncluded = absent + inverted
                    save(routing.copy(included = nextIncluded, forcedProxy = routing.forcedProxy.intersect(nextIncluded)))
                    updateList()
                }
            }
            R.id.action_clear_selections -> {
                save(routing.clearAllOverrides())
                showScope()
                updateList()
            }
            R.id.action_export_clipboard -> {
                val success = SagerNet.trySetPrimaryClip(routing.exportList())
                Snackbar.make(binding.root, if (success) R.string.action_export_msg else R.string.action_export_err,
                    Snackbar.LENGTH_LONG).show()
            }
            R.id.action_import_clipboard -> {
                val text = SagerNet.clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                val imported = routing.importList(text)
                if (imported != null) {
                    save(imported)
                    showScope()
                    if (loaded) updateList() else loadApps()
                }
                Snackbar.make(binding.root, if (imported == null) R.string.action_import_err else R.string.action_import_msg,
                    Snackbar.LENGTH_LONG).show()
            }
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    private fun selectProxyApp() {
        val includeMode = routing.scope == VpnAppScope.INCLUDE
        val bypass = !includeMode
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm)
            .setMessage(if (bypass) R.string.auto_select_bypass_china_message else R.string.auto_select_proxy_apps_message)
            .setPositiveButton(R.string.yes) { _, _ ->
                autoSelectJob?.cancel()
                autoSelectJob = lifecycleScope.launch {
                    val selected = withContext(Dispatchers.IO) { DefaultAppRouting.autoSelectPackages(bypass) }
                    autoSelectJob = null
                    val next = if (bypass) {
                        val nextBypassed = selected - routing.forcedProxy
                        routing.copy(
                            scope = if (nextBypassed.isEmpty()) VpnAppScope.ALL else VpnAppScope.BYPASS,
                            bypassed = nextBypassed,
                        )
                    } else {
                        routing.copy(scope = VpnAppScope.INCLUDE, included = selected)
                    }
                    save(next)
                    showScope()
                    updateList()
                }
            }
            .setNegativeButton(R.string.no, null)
            .showLiquid()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(INITIAL, initialRouting.encode())
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?) = if (keyCode == KeyEvent.KEYCODE_MENU) {
        if (binding.toolbar.isOverflowMenuShowing) binding.toolbar.hideOverflowMenu() else binding.toolbar.showOverflowMenu()
    } else super.onKeyUp(keyCode, event)

    override fun onDestroy() {
        packageChanges?.let { unregisterReceiver(it) }
        super.onDestroy()
    }
}
