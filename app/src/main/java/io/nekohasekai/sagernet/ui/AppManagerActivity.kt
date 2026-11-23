package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.SparseBooleanArray
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Filter
import android.widget.Filterable
import androidx.annotation.UiThread
import androidx.core.graphics.drawable.DrawableCompat
import androidx.core.util.contains
import androidx.core.util.set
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
import io.nekohasekai.sagernet.BuildConfig
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.databinding.LayoutAppsBinding
import io.nekohasekai.sagernet.databinding.LayoutAppsItemBinding
import io.nekohasekai.sagernet.ktx.crossFadeFrom
import io.nekohasekai.sagernet.ktx.listenForPackageChanges
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

class AppManagerActivity : ThemedActivity() {
    companion object {
        @SuppressLint("StaticFieldLeak")
        private var instance: AppManagerActivity? = null
        private const val SWITCH = "switch"

        private val cachedApps
            get() = PackageCache.installedPackages.toMutableMap().apply {
                remove(BuildConfig.APPLICATION_ID)
            }
    }

    private class ProxiedApp(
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
        private lateinit var item: ProxiedApp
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

        fun bind(app: ProxiedApp) {
            item = app
            binding.itemicon.setImageDrawable(app.icon)
            binding.title.text = app.name
            binding.desc.text = "${app.packageName} (${app.uid})"
            handlePayload(listOf(SWITCH))
        }

        fun handlePayload(payloads: List<String>) {
            if (payloads.contains(SWITCH)) {
                val selected = isProxiedApp(item)
                binding.itemcheck.isChecked = selected
                if (lastSelected != selected) {
                    lastSelected = selected
                    binding.content.applyLiquidGlassCard(selected = selected, cornerRadiusDp = 20f)
                }
            }
        }

        override fun onClick(v: View?) {
            val enabling = !isProxiedApp(item)
            if (!enabling) proxiedUids.delete(item.uid) else proxiedUids[item.uid] = true
            binding.itemicon.playIconSpring(1.05f, if (enabling) 1f else -1f)
            DataStore.proxyAppsInitialized = true
            DataStore.individual = apps.filter { isProxiedApp(it) }
                .joinToString("\n") { it.packageName }
            updateSelectedSubtitle()
            appsAdapter.notifyItemRangeChanged(0, appsAdapter.itemCount, SWITCH)
        }
    }

    private inner class AppsAdapter : RecyclerView.Adapter<AppViewHolder>(),
        Filterable,
        FastScrollRecyclerView.SectionedAdapter {
        var filteredApps = apps

        suspend fun reload(): List<ProxiedApp> {
            PackageCache.reload()
            return cachedApps.mapNotNull { (packageName, packageInfo) ->
                coroutineContext[Job]!!.ensureActive()
                packageInfo.applicationInfo?.let { ProxiedApp(packageManager, it, packageName) }
            }
        }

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

        private val filterImpl = object : Filter() {
            override fun performFiltering(constraint: CharSequence) = FilterResults().apply {
                var filteredApps = if (constraint.isEmpty()) apps else apps.filter {
                    it.name.contains(constraint, true) || it.packageName.contains(
                        constraint, true
                    ) || it.uid.toString().contains(constraint)
                }
                if (!sysApps) filteredApps = filteredApps.filter { !it.sys }
                count = filteredApps.size
                values = filteredApps
            }

            override fun publishResults(constraint: CharSequence, results: FilterResults) {
                @Suppress("UNCHECKED_CAST")
                filteredApps = results.values as List<ProxiedApp>
                notifyDataSetChanged()
            }
        }

        override fun getFilter(): Filter = filterImpl

        override fun getSectionName(position: Int): String {
            return filteredApps[position].name.firstOrNull()?.toString() ?: ""
        }

    }

    private val loading by lazy { findViewById<View>(R.id.loading) }

    private lateinit var binding: LayoutAppsBinding
    private val proxiedUids = SparseBooleanArray()
    private var loader: Job? = null
    private var packageChanges: BroadcastReceiver? = null
    private var apps = emptyList<ProxiedApp>()
    private val appsAdapter = AppsAdapter()

    private fun initProxiedUids(str: String = DataStore.individual) {
        proxiedUids.clear()
        val apps = cachedApps
        for (line in str.lineSequence()) {
            val app = (apps[line] ?: continue)
            val uid = app.applicationInfo?.uid ?: continue
            proxiedUids[uid] = true
        }
    }

    private fun isProxiedApp(app: ProxiedApp) = proxiedUids[app.uid]

    @UiThread
    private fun loadApps() {
        loader?.cancel()
        loader = lifecycleScope.launch {
            loading.crossFadeFrom(binding.list)
            val adapter = binding.list.adapter as AppsAdapter
            val loaded = withContext(Dispatchers.IO) {
                val list = adapter.reload()
                if (DataStore.bypass) {
                    DefaultAppRouting.ensureDefaultBypassInitialized()
                }
                list
            }
            initProxiedUids(DataStore.individual)
            apps = loaded.sortedWith(compareBy({ !isProxiedApp(it) }, { it.name.toString() }))
            updateSelectedSubtitle()
            updateModeHint()
            adapter.filter.filter(binding.search.text?.toString() ?: "")
            if (apps.isEmpty()) {
                binding.list.visibility = View.GONE
                binding.appPlaceholder.root.crossFadeFrom(loading)
            } else {
                binding.list.crossFadeFrom(loading)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = LayoutAppsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.appPlaceholder.openSettings.setOnClickListener {
            val intent =
                Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", packageName, null)
                }
            startActivity(intent)
        }

        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setTitle(R.string.proxied_apps)
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_navigation_close)
        }

        if (!DataStore.proxyApps) {
            DataStore.proxyApps = true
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

        fun refreshModeChips() {
            binding.appProxyModeDisable.applyLiquidGlassChip(binding.appProxyModeDisable.isChecked)
            binding.appProxyModeOn.applyLiquidGlassChip(binding.appProxyModeOn.isChecked)
            binding.appProxyModeBypass.applyLiquidGlassChip(binding.appProxyModeBypass.isChecked)
        }

        binding.bypassGroup.check(if (DataStore.bypass) R.id.appProxyModeBypass else R.id.appProxyModeOn)
        refreshModeChips()
        updateModeHint()
        binding.bypassGroup.setOnCheckedChangeListener { _, checkedId ->
            refreshModeChips()
            when (checkedId) {
                R.id.appProxyModeDisable -> {
                    DataStore.proxyApps = false
                    finish()
                }

                R.id.appProxyModeOn -> {
                    DataStore.bypass = false
                    updateSelectedSubtitle()
                    updateModeHint()
                }

                R.id.appProxyModeBypass -> {
                    DataStore.bypass = true
                    updateSelectedSubtitle()
                    updateModeHint()
                }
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
            appsAdapter.filter.filter(q)
        }

        binding.showSystemApps.isChecked = sysApps
        binding.showSystemApps.applyLiquidGlassChip(sysApps)
        binding.showSystemApps.setOnCheckedChangeListener { chip, isChecked ->
            sysApps = isChecked
            (chip as? com.google.android.material.chip.Chip)?.applyLiquidGlassChip(isChecked)
            chip.playJellyPop(0.8f)
            appsAdapter.filter.filter(binding.search.text?.toString() ?: "")
        }

        updateSelectedSubtitle()
        instance = this
        packageChanges = listenForPackageChanges(false) { loadApps() }
        loadApps()
    }

    private fun updateModeHint() {
        binding.appRuleStatus.isVisible = true
        binding.appRuleStatus.setText(
            if (DataStore.bypass) R.string.app_proxy_hint_bypass
            else R.string.app_proxy_hint_proxy
        )
    }

    private fun updateSelectedSubtitle() {
        val checkedCount = apps.count { isProxiedApp(it) }
        val totalCount = apps.size
        supportActionBar?.subtitle = when {
            totalCount == 0 -> null
            DataStore.bypass -> getString(R.string.app_proxy_subtitle_bypass, checkedCount, (totalCount - checkedCount).coerceAtLeast(0))
            else -> getString(R.string.app_proxy_subtitle_proxy, checkedCount)
        }
    }

    private var sysApps = true

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.per_app_proxy_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.action_invert_selections -> {
                runOnDefaultDispatcher {
                    val proxiedUidsOld = proxiedUids.clone()
                    for (app in apps) {
                        if (proxiedUidsOld.contains(app.uid)) {
                            proxiedUids.delete(app.uid)
                        } else {
                            proxiedUids[app.uid] = true
                        }
                    }
                    DataStore.proxyAppsInitialized = true
                    DataStore.individual = apps.filter { isProxiedApp(it) }
                        .joinToString("\n") { it.packageName }
                    apps = apps.sortedWith(compareBy({ !isProxiedApp(it) }, { it.name.toString() }))
                    onMainDispatcher {
                        updateSelectedSubtitle()
                        appsAdapter.filter.filter(binding.search.text?.toString() ?: "")
                    }
                }
                return true
            }

            R.id.action_clear_selections -> {
                runOnDefaultDispatcher {
                    proxiedUids.clear()
                    DataStore.proxyAppsInitialized = true
                    DataStore.individual = ""
                    apps = apps.sortedWith(compareBy({ !isProxiedApp(it) }, { it.name.toString() }))
                    onMainDispatcher {
                        updateSelectedSubtitle()
                        appsAdapter.filter.filter(binding.search.text?.toString() ?: "")
                    }
                }
                return true
            }

            R.id.action_export_clipboard -> {
                val success =
                    SagerNet.trySetPrimaryClip("${DataStore.bypass}\n${DataStore.individual}")
                Snackbar.make(
                    binding.list,
                    if (success) R.string.action_export_msg else R.string.action_export_err,
                    Snackbar.LENGTH_LONG
                ).show()
                return true
            }

            R.id.action_import_clipboard -> {
                val proxiedAppString =
                    SagerNet.clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                if (!proxiedAppString.isNullOrEmpty()) {
                    val i = proxiedAppString.indexOf('\n')
                    try {
                        val (enabled, importedApps) = if (i < 0) {
                            proxiedAppString to ""
                        } else proxiedAppString.substring(
                            0, i
                        ) to proxiedAppString.substring(i + 1)
                        binding.bypassGroup.check(if (enabled.toBoolean()) R.id.appProxyModeBypass else R.id.appProxyModeOn)
                        DataStore.proxyAppsInitialized = true
                        DataStore.individual = importedApps
                        Snackbar.make(
                            binding.list, R.string.action_import_msg, Snackbar.LENGTH_LONG
                        ).show()
                        initProxiedUids(importedApps)
                        updateSelectedSubtitle()
                        appsAdapter.notifyItemRangeChanged(0, appsAdapter.itemCount, SWITCH)
                        return true
                    } catch (_: IllegalArgumentException) {
                    }
                }
                Snackbar.make(binding.list, R.string.action_import_err, Snackbar.LENGTH_LONG).show()
            }
        }
        return super.onOptionsItemSelected(item)
    }

    private fun selectProxyApp() {
        val bypass = DataStore.bypass
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm)
            .setMessage(if (bypass) R.string.auto_select_bypass_china_message else R.string.auto_select_proxy_apps_message)
            .setPositiveButton(R.string.yes) { _, _ ->
                lifecycleScope.launch {
                    val selected = withContext(Dispatchers.IO) {
                        DefaultAppRouting.autoSelectPackages(bypass)
                    }
                    DataStore.proxyAppsInitialized = true
                    DataStore.individual = selected.sorted().joinToString("\n")
                    initProxiedUids(DataStore.individual)
                    apps = apps.sortedWith(compareBy({ !isProxiedApp(it) }, { it.name.toString() }))
                    updateSelectedSubtitle()
                    appsAdapter.filter.filter(binding.search.text?.toString() ?: "")
                }
            }
            .setNegativeButton(R.string.no, null)
            .showLiquid()
    }

    override fun supportNavigateUpTo(upIntent: Intent) =
        super.supportNavigateUpTo(upIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))

    override fun onKeyUp(keyCode: Int, event: KeyEvent?) = if (keyCode == KeyEvent.KEYCODE_MENU) {
        if (binding.toolbar.isOverflowMenuShowing) binding.toolbar.hideOverflowMenu() else binding.toolbar.showOverflowMenu()
    } else super.onKeyUp(keyCode, event)

    override fun onDestroy() {
        instance = null
        packageChanges?.let { unregisterReceiver(it) }
        loader?.cancel()
        super.onDestroy()
    }
}
