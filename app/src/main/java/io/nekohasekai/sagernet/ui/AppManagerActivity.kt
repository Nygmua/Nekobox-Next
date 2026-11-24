package io.nekohasekai.sagernet.ui

import android.content.BroadcastReceiver
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Process
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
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
        }

        fun bind(app: AppEntry) {
            item = app
            binding.itemicon.setImageDrawable(app.icon)
            binding.title.text = app.name
            handlePayload(listOf(SWITCH))
        }

        fun handlePayload(payloads: List<String>) {
            if (payloads.contains(SWITCH)) {
                val selected = isSelected(item)
                val editing = routing.scope != VpnAppScope.ALL
                val membership = if (routing.scope.includesApp(selected)) {
                    R.string.app_vpn_included
                } else {
                    R.string.app_vpn_bypassed
                }
                binding.desc.maxLines = 2
                binding.desc.text = getString(R.string.app_vpn_status, getString(membership), item.packageName, item.uid)
                binding.root.isClickable = editing
                binding.itemcheck.isVisible = editing
                binding.itemcheck.isChecked = selected
                if (lastSelected != selected) {
                    lastSelected = selected
                    binding.content.applyLiquidGlassCard(selected = selected, cornerRadiusDp = 20f)
                }
            }
        }

        override fun onClick(v: View?) {
            if (routing.scope == VpnAppScope.ALL) return
            val enabling = !isSelected(item)
            val sameUid = apps.filter { it.uid == item.uid }.map { it.packageName }.toSet()
            val names = if (enabling) routing.selected + sameUid else routing.selected - sameUid
            save(routing.withSelection(names))
            binding.itemicon.playIconSpring(1.05f, if (enabling) 1f else -1f)
            appsAdapter.filteredApps.forEachIndexed { index, app ->
                if (app.uid == item.uid) appsAdapter.notifyItemChanged(index, SWITCH)
            }
            updateSubtitle()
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
            filteredApps = apps.filter {
                (binding.showSystemApps.isChecked || !it.sys) && (query.isEmpty() ||
                    it.name.contains(query, true) || it.packageName.contains(query, true) ||
                    it.uid.toString().contains(query))
            }
            notifyDataSetChanged()
        }

        override fun getSectionName(position: Int) = filteredApps.getOrNull(position)?.name?.firstOrNull()?.toString().orEmpty()
    }

    private lateinit var binding: LayoutAppsBinding
    private val appsAdapter = AppsAdapter()
    private var routing = DataStore.vpnAppRouting
    private lateinit var initialRouting: VpnAppRouting
    private var selectedUids = emptySet<Int>()
    private var loader: Job? = null
    private var autoSelectJob: Job? = null
    private var packageChanges: BroadcastReceiver? = null
    private var apps = emptyList<AppEntry>()
    private var loaded = false

    private fun isSelected(app: AppEntry) = app.uid in selectedUids

    private fun updateSelection() {
        selectedUids = apps.filter { it.packageName in routing.selected }.mapTo(mutableSetOf()) { it.uid }
    }

    private fun updateResult() {
        val changed = routing.scope != initialRouting.scope || routing.selected != initialRouting.selected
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

    private fun updateList() {
        val editing = routing.scope != VpnAppScope.ALL
        binding.loading.isVisible = !loaded
        binding.list.isVisible = loaded && apps.isNotEmpty()
        binding.appPlaceholder.root.isVisible = loaded && apps.isEmpty()
        binding.autoSelectProxyApps.isVisible = editing
        binding.autoSelectProxyApps.isEnabled = loaded
        if (binding.list.isVisible) {
            apps = apps.sortedWith(compareBy({ !isSelected(it) }, { it.name.toString() }))
            appsAdapter.filter()
        }
        updateSubtitle()
        invalidateOptionsMenu()
    }

    private fun showScope() {
        val chip = when (routing.scope) {
            VpnAppScope.ALL -> binding.appProxyModeDisable
            VpnAppScope.INCLUDE -> binding.appProxyModeOn
            VpnAppScope.BYPASS -> binding.appProxyModeBypass
        }
        binding.bypassGroup.check(chip.id)
        listOf(binding.appProxyModeDisable, binding.appProxyModeOn, binding.appProxyModeBypass)
            .forEach { it.applyLiquidGlassChip(it.isChecked) }
        val scopeHint = when (routing.scope) {
            VpnAppScope.ALL -> R.string.app_scope_all_hint
            VpnAppScope.INCLUDE -> R.string.app_proxy_hint_proxy
            VpnAppScope.BYPASS -> R.string.app_proxy_hint_bypass
        }
        binding.appRuleStatus.isVisible = true
        val destination = if (DataStore.metaAutoRouting) R.string.app_scope_meta_on else R.string.app_scope_meta_off
        binding.appRuleStatus.text = getString(scopeHint) + "\n" + getString(destination)
    }

    private fun updateSubtitle() {
        val included = apps.count { routing.scope.includesApp(isSelected(it)) }
        supportActionBar?.subtitle = if (loaded) {
            getString(R.string.app_proxy_subtitle_bypass, apps.size - included, included)
        } else null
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
            val scope = when (checkedId) {
                R.id.appProxyModeDisable -> VpnAppScope.ALL
                R.id.appProxyModeOn -> VpnAppScope.INCLUDE
                R.id.appProxyModeBypass -> VpnAppScope.BYPASS
                else -> return@setOnCheckedChangeListener
            }
            if (scope != routing.scope) {
                save(routing.copy(scope = scope))
                showScope()
                if (loaded) updateList() else loadApps()
            }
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

        binding.showSystemApps.isChecked = true
        binding.showSystemApps.applyLiquidGlassChip(true)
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
        val editable = routing.scope != VpnAppScope.ALL && loaded
        menu.findItem(R.id.action_invert_selections).isEnabled = editable
        menu.findItem(R.id.action_clear_selections).isEnabled = editable
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_invert_selections -> {
                val absent = routing.selected - apps.map { it.packageName }.toSet()
                val inverted = apps.filterNot { isSelected(it) }.map { it.packageName }
                save(routing.withSelection(absent + inverted))
                updateList()
            }
            R.id.action_clear_selections -> {
                save(routing.withSelection(emptySet()))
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
        val bypass = routing.scope == VpnAppScope.BYPASS
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm)
            .setMessage(if (bypass) R.string.auto_select_bypass_china_message else R.string.auto_select_proxy_apps_message)
            .setPositiveButton(R.string.yes) { _, _ ->
                autoSelectJob?.cancel()
                autoSelectJob = lifecycleScope.launch {
                    val selected = withContext(Dispatchers.IO) { DefaultAppRouting.autoSelectPackages(bypass) }
                    autoSelectJob = null
                    save(routing.withSelection(selected))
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
