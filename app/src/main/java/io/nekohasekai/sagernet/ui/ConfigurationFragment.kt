package io.nekohasekai.sagernet.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.provider.OpenableColumns
import android.text.SpannableStringBuilder
import android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
import android.text.format.Formatter
import android.text.style.ForegroundColorSpan
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.widget.SearchView
import androidx.appcompat.widget.Toolbar
import androidx.core.net.toUri
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.core.view.size
import androidx.fragment.app.Fragment
import androidx.preference.PreferenceDataStore
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import io.nekohasekai.sagernet.GroupOrder
import io.nekohasekai.sagernet.GroupType
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.R
import io.nekohasekai.sagernet.SagerNet
import io.nekohasekai.sagernet.aidl.TrafficData
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.bg.proto.UrlTest
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.GroupManager
import io.nekohasekai.sagernet.database.ProfileManager
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.database.ProxyGroup
import io.nekohasekai.sagernet.database.SagerDatabase
import io.nekohasekai.sagernet.database.preference.OnPreferenceDataStoreChangeListener
import io.nekohasekai.sagernet.databinding.LayoutProfileListBinding
import io.nekohasekai.sagernet.databinding.LayoutProgressListBinding
import io.nekohasekai.sagernet.fmt.AbstractBean
import io.nekohasekai.sagernet.fmt.toUniversalLink
import io.nekohasekai.sagernet.group.GroupUpdater
import io.nekohasekai.sagernet.group.RawUpdater
import io.nekohasekai.sagernet.ktx.FixedLinearLayoutManager
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.SubscriptionFoundException
import io.nekohasekai.sagernet.ktx.alert
import io.nekohasekai.sagernet.ktx.app
import io.nekohasekai.sagernet.ktx.dp2px
import io.nekohasekai.sagernet.ktx.getColorAttr
import io.nekohasekai.sagernet.ktx.getColour
import io.nekohasekai.sagernet.ktx.isIpAddress
import io.nekohasekai.sagernet.ktx.onMainDispatcher
import io.nekohasekai.sagernet.ktx.readableMessage
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import io.nekohasekai.sagernet.ktx.runOnLifecycleDispatcher
import io.nekohasekai.sagernet.ktx.runOnMainDispatcher
import io.nekohasekai.sagernet.ktx.scrollTo
import io.nekohasekai.sagernet.ktx.showAllowingStateLoss
import io.nekohasekai.sagernet.ktx.snackbar
import io.nekohasekai.sagernet.ktx.startFilesForResult
import io.nekohasekai.sagernet.ktx.tryToShow
import io.nekohasekai.sagernet.plugin.PluginManager
import io.nekohasekai.sagernet.ui.profile.ChainSettingsActivity
import io.nekohasekai.sagernet.ui.profile.HttpSettingsActivity
import io.nekohasekai.sagernet.ui.profile.HysteriaSettingsActivity
import io.nekohasekai.sagernet.ui.profile.MieruSettingsActivity
import io.nekohasekai.sagernet.ui.profile.MihomoSettingsActivity
import io.nekohasekai.sagernet.ui.profile.NaiveSettingsActivity
import io.nekohasekai.sagernet.ui.profile.SSHSettingsActivity
import io.nekohasekai.sagernet.ui.profile.ShadowsocksSettingsActivity
import io.nekohasekai.sagernet.ui.profile.SocksSettingsActivity
import io.nekohasekai.sagernet.ui.profile.TrojanGoSettingsActivity
import io.nekohasekai.sagernet.ui.profile.TrojanSettingsActivity
import io.nekohasekai.sagernet.ui.profile.TuicSettingsActivity
import io.nekohasekai.sagernet.ui.profile.VMessSettingsActivity
import io.nekohasekai.sagernet.ui.profile.WireGuardSettingsActivity
import io.nekohasekai.sagernet.ui.profile.XraySettingsActivity
import io.nekohasekai.sagernet.ui.motion.LiquidMenuItem
import io.nekohasekai.sagernet.ui.motion.LiquidMenuPopup
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachJellyTouch
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidJellyScroll
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidPageTransformer
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.attachLiquidTabPop
import io.nekohasekai.sagernet.ui.motion.LiquidMotion.playJellyPop
import io.nekohasekai.sagernet.ui.theme.LiquidGlass
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidGlassCard
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidPillBadge
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.applyLiquidTabBar
import io.nekohasekai.sagernet.ui.theme.LiquidGlass.showLiquid
import io.nekohasekai.sagernet.widget.QRCodeDialog
import io.nekohasekai.sagernet.widget.UndoSnackbarManager
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import moe.matsuri.nb4a.Protocols
import moe.matsuri.nb4a.Protocols.getProtocolColor
import moe.matsuri.nb4a.proxy.anytls.AnyTLSSettingsActivity
import moe.matsuri.nb4a.proxy.config.ConfigSettingActivity
import moe.matsuri.nb4a.proxy.shadowtls.ShadowTLSSettingsActivity
import moe.matsuri.nb4a.ui.ConnectionTestNotification
import okhttp3.internal.closeQuietly
import java.net.InetSocketAddress
import java.net.Socket
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

class ConfigurationFragment @JvmOverloads constructor(
    val select: Boolean = false, val selectedItem: ProxyEntity? = null, val titleRes: Int = 0
) : ToolbarFragment(R.layout.layout_group_list),
    Toolbar.OnMenuItemClickListener,
    SearchView.OnQueryTextListener,
    OnPreferenceDataStoreChangeListener {

    interface SelectCallback {
        fun returnProfile(profileId: Long)
    }

    lateinit var adapter: GroupPagerAdapter
    lateinit var tabLayout: TabLayout
    lateinit var groupPager: ViewPager2

    val alwaysShowAddress by lazy { DataStore.alwaysShowAddress }

    fun getCurrentGroupFragment(): GroupFragment? {
        return try {
            childFragmentManager.findFragmentByTag("f" + DataStore.selectedGroup) as GroupFragment?
        } catch (e: Exception) {
            Logs.e(e)
            null
        }
    }

    private fun currentTabGroup(): ProxyGroup {
        getCurrentGroupFragment()?.proxyGroup?.let { return it }
        if (DataStore.selectedGroup == ProxyGroup.GROUP_ID_ALL) {
            return ProxyGroup(id = ProxyGroup.GROUP_ID_ALL, order = DataStore.allGroupOrder)
        }
        return DataStore.currentGroup()
    }

    private fun profilesForGroup(group: ProxyGroup): List<ProxyEntity> {
        if (group.isAllGroup) {
            val groupOrders = SagerDatabase.groupDao.allGroups().associate { it.id to it.userOrder }
            return SagerDatabase.proxyDao.getAll().sortedWith(
                compareBy<ProxyEntity>({ groupOrders[it.groupId] ?: Long.MAX_VALUE }, { it.userOrder })
            )
        }
        return SagerDatabase.proxyDao.getByGroup(group.id)
    }

    val updateSelectedCallback = object : ViewPager2.OnPageChangeCallback() {
        override fun onPageScrolled(
            position: Int, positionOffset: Float, positionOffsetPixels: Int
        ) {
            if (adapter.groupList.size > position) {
                DataStore.selectedGroup = adapter.groupList[position].id
            }
        }
    }

    override fun onQueryTextChange(query: String): Boolean {
        getCurrentGroupFragment()?.adapter?.filter(query)
        return false
    }

    override fun onQueryTextSubmit(query: String): Boolean = false

    @SuppressLint("DetachAndAttachSameFragment")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (savedInstanceState != null) {
            parentFragmentManager.beginTransaction()
                .setReorderingAllowed(false)
                .detach(this)
                .attach(this)
                .commit()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        if (!select) {
            toolbar.inflateMenu(R.menu.add_profile_menu)
            toolbar.setOnMenuItemClickListener(this)
        } else {
            toolbar.setTitle(titleRes)
            toolbar.setNavigationIcon(R.drawable.ic_navigation_close)
            toolbar.setNavigationOnClickListener {
                requireActivity().finish()
            }
        }

        val searchView = toolbar.findViewById<SearchView>(R.id.action_search)
        if (searchView != null) {
            searchView.setOnQueryTextListener(this)
            searchView.maxWidth = Int.MAX_VALUE

            searchView.setOnQueryTextFocusChangeListener { _, hasFocus ->
                if (!hasFocus) {
                    cancelSearch(searchView)
                }
            }
        }

        groupPager = view.findViewById(R.id.group_pager)
        tabLayout = view.findViewById(R.id.group_tab)
        adapter = GroupPagerAdapter()
        ProfileManager.addListener(adapter)
        GroupManager.addListener(adapter)

        groupPager.adapter = adapter
        groupPager.offscreenPageLimit = 2
        groupPager.attachLiquidPageTransformer()

        TabLayoutMediator(tabLayout, groupPager) { tab, position ->
            if (adapter.groupList.size > position) {
                tab.text = adapter.groupList[position].displayName()
            }
            tab.view.attachJellyTouch(
                squashX = 0.89f,
                squashY = 0.84f,
                popVelocityX = 3.2f,
                popVelocityY = 3.8f,
                tiltDegrees = 1.8f,
                cornerRadiusDp = 999f
            )
            tab.view.setOnLongClickListener { // clear toast
                true
            }
        }.attach()
        tabLayout.applyLiquidTabBar()
        tabLayout.attachLiquidTabPop()

        toolbar.setOnClickListener {
            val fragment = getCurrentGroupFragment()

            if (fragment != null) {
                val selectedProxy = selectedItem?.id ?: DataStore.selectedProxy
                val selectedProfileIndex =
                    fragment.adapter!!.configurationIdList.indexOf(selectedProxy)
                if (selectedProfileIndex != -1) {
                    val layoutManager = fragment.layoutManager
                    val first = layoutManager.findFirstVisibleItemPosition()
                    val last = layoutManager.findLastVisibleItemPosition()

                    if (selectedProfileIndex !in first..last) {
                        fragment.configurationListView.scrollTo(selectedProfileIndex, true)
                        return@setOnClickListener
                    }

                }

                fragment.configurationListView.scrollTo(0)
            }

        }

        DataStore.profileCacheStore.registerChangeListener(this)
    }

    override fun onPreferenceDataStoreChanged(store: PreferenceDataStore, key: String) {
        runOnMainDispatcher {
            // editingGroup
            if (key == Key.PROFILE_GROUP) {
                val targetId = DataStore.editingGroup
                if (targetId > 0 && DataStore.selectedGroup != ProxyGroup.GROUP_ID_ALL && targetId != DataStore.selectedGroup) {
                    val targetIndex = adapter.groupList.indexOfFirst { it.id == targetId }
                    if (targetIndex >= 0) {
                        DataStore.selectedGroup = targetId
                        groupPager.setCurrentItem(targetIndex, false)
                    } else {
                        DataStore.selectedGroup = ProxyGroup.GROUP_ID_ALL
                        adapter.reload()
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        DataStore.profileCacheStore.unregisterChangeListener(this)

        if (::adapter.isInitialized) {
            GroupManager.removeListener(adapter)
            ProfileManager.removeListener(adapter)
        }

        super.onDestroy()
    }

    override fun onKeyDown(ketCode: Int, event: KeyEvent): Boolean {
        val fragment = getCurrentGroupFragment()
        fragment?.configurationListView?.apply {
            if (!hasFocus()) requestFocus()
        }
        return super.onKeyDown(ketCode, event)
    }

    private val importFile =
        registerForActivityResult(ActivityResultContracts.GetContent()) { file ->
            if (file != null) runOnDefaultDispatcher {
                try {
                    val fileName =
                        requireContext().contentResolver.query(file, null, null, null, null)
                            ?.use { cursor ->
                                cursor.moveToFirst()
                                cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)
                                    .let(cursor::getString)
                            }
                    val proxies = mutableListOf<AbstractBean>()
                    if (fileName != null && fileName.endsWith(".zip")) {
                        // try parse wireguard zip
                        val zip =
                            ZipInputStream(requireContext().contentResolver.openInputStream(file)!!)
                        while (true) {
                            val entry = zip.nextEntry ?: break
                            if (entry.isDirectory) continue
                            val fileText = zip.bufferedReader().readText()
                            RawUpdater.parseRaw(fileText, entry.name)
                                ?.let { pl -> proxies.addAll(pl) }
                            zip.closeEntry()
                        }
                        zip.closeQuietly()
                    } else {
                        val fileText =
                            requireContext().contentResolver.openInputStream(file)!!.use {
                                it.bufferedReader().readText()
                            }
                        RawUpdater.parseRaw(fileText, fileName ?: "")
                            ?.let { pl -> proxies.addAll(pl) }
                    }
                    if (proxies.isEmpty()) onMainDispatcher {
                        snackbar(getString(R.string.no_proxies_found_in_file)).show()
                    } else import(proxies)
                } catch (e: SubscriptionFoundException) {
                    (requireActivity() as MainActivity).importSubscription(e.link.toUri())
                } catch (e: Exception) {
                    Logs.w(e)
                    onMainDispatcher {
                        snackbar(e.readableMessage).show()
                    }
                }
            }
        }

    suspend fun import(proxies: List<AbstractBean>) {
        val targetId = DataStore.selectedGroupForImport()
        for (proxy in proxies) {
            ProfileManager.createProfile(targetId, proxy)
        }
        onMainDispatcher {
            if (DataStore.selectedGroup != ProxyGroup.GROUP_ID_ALL) {
                DataStore.editingGroup = targetId
            }
            snackbar(
                requireContext().resources.getQuantityString(
                    R.plurals.added, proxies.size, proxies.size
                )
            ).show()
        }

    }

    override fun onMenuItemClick(item: MenuItem): Boolean {
        val anchor = toolbar.findViewById<View>(item.itemId) ?: toolbar
        when (item.itemId) {
            R.id.action_add -> showAddMenu(anchor)
            R.id.action_misc -> showMiscMenu(anchor)
        }
        return true
    }

    private fun showAddMenu(anchor: View) {
        val ctx = requireContext()
        fun openMihomo(proto: String) {
            startActivity(Intent(requireActivity(), MihomoSettingsActivity::class.java).apply {
                putExtra(MihomoSettingsActivity.EXTRA_INITIAL_PROTOCOL, proto)
            })
        }

        val manualProtocols = listOf(
            LiquidMenuItem(
                title = getString(R.string.action_socks),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_SOCKS),
                onClick = { startActivity(Intent(requireActivity(), SocksSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_http),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_HTTP),
                onClick = { startActivity(Intent(requireActivity(), HttpSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_shadowsocks),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_SS),
                onClick = { startActivity(Intent(requireActivity(), ShadowsocksSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_vmess),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_VMESS),
                onClick = { startActivity(Intent(requireActivity(), VMessSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = "VLESS",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_VMESS),
                onClick = {
                    startActivity(Intent(requireActivity(), VMessSettingsActivity::class.java).apply {
                        putExtra("vless", true)
                    })
                }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_trojan),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_TROJAN),
                onClick = { startActivity(Intent(requireActivity(), TrojanSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_hysteria),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_HYSTERIA),
                onClick = { startActivity(Intent(requireActivity(), HysteriaSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_tuic),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_TUIC),
                onClick = { startActivity(Intent(requireActivity(), TuicSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_anytls),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_ANYTLS),
                onClick = { startActivity(Intent(requireActivity(), AnyTLSSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = "Tsubasa v2 Streams",
                badge = "ALPHA",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { openMihomo("tsubasa") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_trusttunnel),
                badge = "NEW",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { openMihomo("trusttunnel") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_sudoku),
                badge = "NEW",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { openMihomo("sudoku") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_shadowquic),
                badge = "NEW",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { openMihomo("shadowquic") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_masque),
                badge = "NEW",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { openMihomo("masque") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_snell),
                badge = "NEW",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { openMihomo("snell") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_amneziawg),
                badge = "NEW",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_WG),
                onClick = { openMihomo("wireguard") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_ssr),
                badge = "CORE",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_SS),
                onClick = { openMihomo("ssr") }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_mieru),
                badge = "CORE",
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_MIERU),
                onClick = { startActivity(Intent(requireActivity(), MieruSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.protocol_xray),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { startActivity(Intent(requireActivity(), XraySettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_wireguard),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_WG),
                onClick = { startActivity(Intent(requireActivity(), WireGuardSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_shadowtls),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_SHADOWTLS),
                onClick = { startActivity(Intent(requireActivity(), ShadowTLSSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_naive),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_NAIVE),
                onClick = { startActivity(Intent(requireActivity(), NaiveSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_trojan_go),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_TROJAN_GO),
                onClick = { startActivity(Intent(requireActivity(), TrojanGoSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_ssh),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_SSH),
                onClick = { startActivity(Intent(requireActivity(), SSHSettingsActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.custom_config),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CONFIG),
                onClick = { startActivity(Intent(requireActivity(), ConfigSettingActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.proxy_chain),
                dotColor = ctx.getProtocolColor(ProxyEntity.TYPE_CHAIN),
                onClick = { startActivity(Intent(requireActivity(), ChainSettingsActivity::class.java)) }
            ),
        )

        val topItems = listOf(
            LiquidMenuItem(
                title = getString(R.string.add_profile_methods_scan_qr_code),
                onClick = { startActivity(Intent(context, ScannerActivity::class.java)) }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_import),
                onClick = { importFromClipboard() }
            ),
            LiquidMenuItem(
                title = getString(R.string.action_import_file),
                onClick = { startFilesForResult(importFile, "*/*") }
            ),
            LiquidMenuItem(
                title = getString(R.string.add_profile_methods_manual_settings),
                children = manualProtocols
            ),
        )
        LiquidMenuPopup.show(ctx, anchor, topItems)
    }

    private fun importFromClipboard() {
        val text = SagerNet.getClipboardText()
        if (text.isBlank()) {
            snackbar(getString(R.string.clipboard_empty)).show()
            return
        }
        runOnDefaultDispatcher {
            try {
                val proxies = RawUpdater.parseRaw(text)
                if (proxies.isNullOrEmpty()) onMainDispatcher {
                    snackbar(getString(R.string.no_proxies_found_in_clipboard)).show()
                } else import(proxies)
            } catch (e: SubscriptionFoundException) {
                (requireActivity() as MainActivity).importSubscription(e.link.toUri())
            } catch (e: Exception) {
                Logs.w(e)
                onMainDispatcher {
                    snackbar(e.readableMessage).show()
                }
            }
        }
    }

    private fun showMiscMenu(anchor: View) {
        val currentGroup = currentTabGroup()
        fun updateOrder(order: Int) {
            if (currentGroup.order == order) return
            runOnDefaultDispatcher {
                if (currentGroup.isAllGroup) {
                    DataStore.allGroupOrder = order
                    currentGroup.order = order
                    getCurrentGroupFragment()?.adapter?.reloadProfiles()
                } else {
                    currentGroup.order = order
                    GroupManager.updateGroup(currentGroup)
                }
            }
        }

        val orderSubmenu = listOf(
            LiquidMenuItem(
                title = getString(R.string.group_order_origin),
                checked = currentGroup.order == GroupOrder.ORIGIN,
                onClick = { updateOrder(GroupOrder.ORIGIN) }
            ),
            LiquidMenuItem(
                title = getString(R.string.group_order_by_name),
                checked = currentGroup.order == GroupOrder.BY_NAME,
                onClick = { updateOrder(GroupOrder.BY_NAME) }
            ),
            LiquidMenuItem(
                title = getString(R.string.group_order_by_delay),
                checked = currentGroup.order == GroupOrder.BY_DELAY,
                onClick = { updateOrder(GroupOrder.BY_DELAY) }
            ),
        )

        val miscItems = listOf(
            LiquidMenuItem(
                title = getString(R.string.update_current_subscription),
                onClick = {
                    val group = currentTabGroup()
                    if (group.type != GroupType.SUBSCRIPTION) {
                        snackbar(R.string.group_not_subscription).show()
                        Logs.e("onMenuItemClick: Group(${group.displayName()}) is not subscription")
                    } else {
                        runOnLifecycleDispatcher {
                            GroupUpdater.startUpdate(group, true)
                        }
                    }
                }
            ),
            LiquidMenuItem(
                title = getString(R.string.clear_traffic_statistics),
                onClick = {
                    val group = currentTabGroup()
                    runOnDefaultDispatcher {
                        val profiles = profilesForGroup(group)
                        val toClear = profiles.filter { it.tx != 0L || it.rx != 0L }.onEach {
                            it.tx = 0
                            it.rx = 0
                        }
                        if (toClear.isNotEmpty()) ProfileManager.updateProfile(toClear)
                    }
                }
            ),
            LiquidMenuItem(
                title = getString(R.string.remove_duplicate),
                onClick = { removeDuplicates() }
            ),
            LiquidMenuItem(
                title = getString(R.string.connection_test_tcp_ping),
                onClick = { pingTest(false) }
            ),
            LiquidMenuItem(
                title = getString(R.string.connection_test_url_test),
                onClick = { urlTest() }
            ),
            LiquidMenuItem(
                title = getString(R.string.connection_test_clear_results),
                onClick = {
                    val group = currentTabGroup()
                    runOnDefaultDispatcher {
                        val profiles = profilesForGroup(group)
                        val toClear = profiles.filter { it.status != 0 }.onEach {
                            it.status = 0
                            it.ping = 0
                            it.error = null
                        }
                        if (toClear.isNotEmpty()) ProfileManager.updateProfile(toClear)
                    }
                }
            ),
            LiquidMenuItem(
                title = getString(R.string.connection_test_delete_unavailable),
                onClick = { deleteUnavailableProfiles() }
            ),
            LiquidMenuItem(
                title = getString(R.string.group_order),
                children = orderSubmenu
            ),
        )
        LiquidMenuPopup.show(requireContext(), anchor, miscItems)
    }

    private fun removeProfilesBatch(toClear: List<ProxyEntity>) {
        if (toClear.isEmpty()) return
        for (fragment in adapter.groupFragments.values) {
            fragment.adapter?.apply {
                for (profile in toClear) {
                    val index = configurationIdList.indexOf(profile.id)
                    if (index >= 0) {
                        configurationIdList.removeAt(index)
                        configurationList.remove(profile.id)
                        notifyItemRemoved(index)
                    }
                }
            }
        }
        val affectedGroups = toClear.map { it.groupId }.distinct()
        runOnDefaultDispatcher {
            for (profile in toClear) {
                ProfileManager.deleteProfile2(profile.groupId, profile.id)
            }
            for (gid in affectedGroups) {
                if (SagerDatabase.proxyDao.countByGroup(gid) > 1) {
                    GroupManager.rearrange(gid)
                }
            }
            if (SagerDatabase.proxyDao.getAll().isEmpty()) {
                adapter.reload()
            }
        }
    }

    private fun deleteUnavailableProfiles() {
        val group = currentTabGroup()
        runOnDefaultDispatcher {
            val profiles = profilesForGroup(group)
            val toClear = profiles.filter { it.status != 0 && it.status != 1 }
            if (toClear.isNotEmpty()) {
                onMainDispatcher {
                    if (!isAdded) return@onMainDispatcher
                    MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.confirm)
                        .setMessage(R.string.delete_confirm_prompt)
                        .setPositiveButton(R.string.yes) { _, _ ->
                            removeProfilesBatch(toClear)
                        }
                        .setNegativeButton(R.string.no, null)
                        .showLiquid()
                }
            }
        }
    }

    private fun removeDuplicates() {
        val group = currentTabGroup()
        runOnDefaultDispatcher {
            val profiles = profilesForGroup(group)
            val toClear = mutableListOf<ProxyEntity>()
            val uniqueProxies = LinkedHashSet<Protocols.Deduplication>()
            for (pf in profiles) {
                val proxy = Protocols.Deduplication(pf.requireBean(), pf.displayType())
                if (!uniqueProxies.add(proxy)) {
                    toClear += pf
                }
            }
            if (toClear.isNotEmpty()) {
                onMainDispatcher {
                    if (!isAdded) return@onMainDispatcher
                    MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.confirm)
                        .setMessage(
                            getString(R.string.delete_confirm_prompt) + "\n" +
                                toClear.mapIndexedNotNull { index, proxyEntity ->
                                    if (index < 20) {
                                        proxyEntity.displayName()
                                    } else if (index == 20) {
                                        "......"
                                    } else {
                                        null
                                    }
                                }.joinToString("\n")
                        )
                        .setPositiveButton(R.string.yes) { _, _ ->
                            removeProfilesBatch(toClear)
                        }
                        .setNegativeButton(R.string.no, null)
                        .showLiquid()
                }
            }
        }
    }

    inner class TestDialog {
        val binding = LayoutProgressListBinding.inflate(layoutInflater)
        val builder = MaterialAlertDialogBuilder(requireContext()).setView(binding.root)
            .setPositiveButton(R.string.minimize) { _, _ ->
                minimize()
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                cancel()
            }
            .setCancelable(false)

        lateinit var cancel: () -> Unit
        lateinit var minimize: () -> Unit

        val dialogStatus = AtomicInteger(0) // 1: hidden 2: cancelled
        var notification: ConnectionTestNotification? = null

        val results: MutableSet<ProxyEntity> = ConcurrentHashMap.newKeySet()
        var proxyN = 0
        val finishedN = AtomicInteger(0)

        fun update(profile: ProxyEntity) {
            if (dialogStatus.get() != 2) {
                results.add(profile)
            }
            runOnMainDispatcher {
                val context = context ?: return@runOnMainDispatcher
                val progress = finishedN.addAndGet(1)
                val status = dialogStatus.get()
                notification?.updateNotification(
                    progress,
                    proxyN,
                    progress >= proxyN || status == 2
                )
                if (status >= 1) return@runOnMainDispatcher
                if (!isAdded) return@runOnMainDispatcher

                // refresh dialog

                var profileStatusText: String? = null
                var profileStatusColor = 0

                when (profile.status) {
                    -1 -> {
                        profileStatusText = profile.error
                        profileStatusColor = context.getColorAttr(android.R.attr.textColorSecondary)
                    }

                    0 -> {
                        profileStatusText = getString(R.string.connection_test_testing)
                        profileStatusColor = context.getColorAttr(android.R.attr.textColorSecondary)
                    }

                    1 -> {
                        profileStatusText = getString(R.string.available, profile.ping)
                        profileStatusColor = context.getColour(R.color.material_green_500)
                    }

                    2 -> {
                        profileStatusText = profile.error
                        profileStatusColor = context.getColour(R.color.material_red_500)
                    }

                    3 -> {
                        val err = profile.error ?: ""
                        val msg = Protocols.genFriendlyMsg(err)
                        profileStatusText = if (msg != err) msg else getString(R.string.unavailable)
                        profileStatusColor = context.getColour(R.color.material_red_500)
                    }
                }

                val text = SpannableStringBuilder().apply {
                    append("\n" + profile.displayName())
                    append("\n")
                    append(
                        profile.displayType(),
                        ForegroundColorSpan(context.getProtocolColor(profile.type)),
                        SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    append(" ")
                    append(
                        profileStatusText,
                        ForegroundColorSpan(profileStatusColor),
                        SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                    append("\n")
                }

                binding.nowTesting.text = text
                binding.progress.text = "$progress / $proxyN"
            }
        }

    }

    @OptIn(DelicateCoroutinesApi::class)
    @Suppress("EXPERIMENTAL_API_USAGE")
    fun pingTest(icmpPing: Boolean) {
        if (DataStore.runningTest) return else DataStore.runningTest = true
        val test = TestDialog()
        val dialog = test.builder.showLiquid()
        val testJobs = mutableListOf<Job>()
        val group = currentTabGroup()

        val mainJob = runOnDefaultDispatcher {
            val profilesList = profilesForGroup(group).filter {
                if (icmpPing) {
                    if (it.requireBean().canICMPing()) {
                        return@filter true
                    }
                } else {
                    if (it.requireBean().canTCPing()) {
                        return@filter true
                    }
                }
                return@filter false
            }
            test.proxyN = profilesList.size
            val profiles = ConcurrentLinkedQueue(profilesList)
            repeat(DataStore.connectionTestConcurrent) {
                testJobs.add(launch(Dispatchers.IO) {
                    while (isActive) {
                        val profile = profiles.poll() ?: break

                        profile.status = 0
                        var address = profile.requireBean().serverAddress
                        if (!address.isIpAddress()) {
                            try {
                                SagerNet.underlyingNetwork!!.getAllByName(address).apply {
                                    if (isNotEmpty()) {
                                        address = this[0].hostAddress
                                    }
                                }
                            } catch (ignored: UnknownHostException) {
                            }
                        }
                        if (!isActive) break
                        if (!address.isIpAddress()) {
                            profile.status = 2
                            profile.error = app.getString(R.string.connection_test_domain_not_found)
                            test.update(profile)
                            continue
                        }
                        try {
                            if (icmpPing) {
                                // removed
                            } else {
                                val socket =
                                    SagerNet.underlyingNetwork?.socketFactory?.createSocket()
                                        ?: Socket()
                                try {
                                    socket.soTimeout = 3000
                                    socket.bind(InetSocketAddress(0))
                                    val start = SystemClock.elapsedRealtime()
                                    socket.connect(
                                        InetSocketAddress(
                                            address, profile.requireBean().serverPort
                                        ), 3000
                                    )
                                    if (!isActive) break
                                    profile.status = 1
                                    profile.ping = (SystemClock.elapsedRealtime() - start).toInt()
                                    profile.error = null
                                    test.update(profile)
                                } finally {
                                    socket.closeQuietly()
                                }
                            }
                        } catch (e: Exception) {
                            if (!isActive) break
                            val message = e.readableMessage

                            if (icmpPing) {
                                profile.status = 2
                                profile.error = getString(R.string.connection_test_unreachable)
                            } else {
                                profile.status = 2
                                when {
                                    !message.contains("failed:") -> profile.error =
                                        getString(R.string.connection_test_timeout)

                                    else -> when {
                                        message.contains("ECONNREFUSED") -> {
                                            profile.error =
                                                getString(R.string.connection_test_refused)
                                        }

                                        message.contains("ENETUNREACH") -> {
                                            profile.error =
                                                getString(R.string.connection_test_unreachable)
                                        }

                                        else -> {
                                            profile.status = 3
                                            profile.error = message
                                        }
                                    }
                                }
                            }
                            test.update(profile)
                        }
                    }
                })
            }

            testJobs.joinAll()

            runOnMainDispatcher {
                test.cancel()
            }
        }
        test.cancel = {
            test.dialogStatus.set(2)
            dialog.dismiss()
            runOnDefaultDispatcher {
                mainJob.cancel()
                testJobs.forEach { it.cancel() }
                test.results.forEach {
                    try {
                        ProfileManager.updateProfile(it)
                    } catch (e: Exception) {
                        Logs.w(e)
                    }
                }
                if (group.isAllGroup) {
                    test.results.map { it.groupId }.distinct().forEach { GroupManager.postReload(it) }
                } else {
                    GroupManager.postReload(group.id)
                }
                adapter.groupFragments[ProxyGroup.GROUP_ID_ALL]?.adapter?.reloadProfiles()
                DataStore.runningTest = false
            }
        }
        test.minimize = {
            test.dialogStatus.set(1)
            test.notification = ConnectionTestNotification(
                dialog.context,
                "[${group.displayName()}] ${getString(R.string.connection_test)}"
            )
            dialog.hide()
        }
    }

    @OptIn(DelicateCoroutinesApi::class)
    fun urlTest() {
        if (DataStore.runningTest) return else DataStore.runningTest = true
        val test = TestDialog()
        val dialog = test.builder.showLiquid()
        val testJobs = mutableListOf<Job>()
        val group = currentTabGroup()

        val mainJob = runOnDefaultDispatcher {
            try {
                val profilesList = profilesForGroup(group)
                test.proxyN = profilesList.size
                val profiles = ConcurrentLinkedQueue(profilesList)
                repeat(DataStore.connectionTestConcurrent) {
                    testJobs.add(launch(Dispatchers.IO) {
                        val urlTest = UrlTest() // note: this is NOT in bg process
                        while (isActive) {
                            val profile = profiles.poll() ?: break
                            profile.status = 0

                            try {
                                val result = urlTest.doTest(profile)
                                profile.status = 1
                                profile.ping = result
                                profile.error = null
                            } catch (e: PluginManager.PluginNotFoundException) {
                                profile.status = 2
                                profile.error = e.readableMessage
                            } catch (e: Exception) {
                                Logs.w("URL test failed [${profile.displayName()}]: ${e.readableMessage}")
                                profile.status = 3
                                profile.error = e.readableMessage
                            }

                            test.update(profile)
                        }
                    })
                }

                testJobs.joinAll()

                runOnMainDispatcher {
                    test.cancel()
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
            } catch (e: Throwable) {
                Logs.w(e)
                runOnMainDispatcher {
                    test.cancel()
                }
            }
        }
        test.cancel = cancel@{
            if (test.dialogStatus.getAndSet(2) == 2) return@cancel
            runCatching { dialog.dismiss() }
            runOnDefaultDispatcher {
                try {
                    mainJob.cancel()
                    testJobs.forEach { it.cancel() }
                    test.results.forEach {
                        try {
                            ProfileManager.updateProfile(it)
                        } catch (e: Exception) {
                            Logs.w(e)
                        }
                    }
                    if (group.isAllGroup) {
                        test.results.map { it.groupId }.distinct().forEach { GroupManager.postReload(it) }
                    } else {
                        GroupManager.postReload(group.id)
                    }
                    adapter.groupFragments[ProxyGroup.GROUP_ID_ALL]?.adapter?.reloadProfiles()
                } finally {
                    DataStore.runningTest = false
                }
            }
        }
        test.minimize = {
            test.dialogStatus.set(1)
            test.notification = ConnectionTestNotification(
                dialog.context,
                "[${group.displayName()}] ${getString(R.string.connection_test)}"
            )
            dialog.hide()
        }
    }

    inner class GroupPagerAdapter : FragmentStateAdapter(this),
        ProfileManager.Listener,
        GroupManager.Listener {

        var selectedGroupIndex = 0
        var groupList: ArrayList<ProxyGroup> = ArrayList()
        var groupFragments: HashMap<Long, GroupFragment> = HashMap()

        fun reload(now: Boolean = false) {
            runOnDefaultDispatcher {
                var allDbGroups = ArrayList(SagerDatabase.groupDao.allGroups())
                if (allDbGroups.isEmpty()) {
                    SagerDatabase.groupDao.createGroup(ProxyGroup(ungrouped = true))
                    allDbGroups = ArrayList(SagerDatabase.groupDao.allGroups())
                }
                val totalProfiles = SagerDatabase.proxyDao.getAll().size
                val visibleRealGroups = ArrayList<ProxyGroup>()
                for (g in allDbGroups) {
                    if (g.ungrouped && g.name.isNullOrBlank() && SagerDatabase.proxyDao.countByGroup(g.id) == 0L) {
                        continue
                    }
                    visibleRealGroups.add(g)
                }

                val allVirtualGroup = ProxyGroup(
                    id = ProxyGroup.GROUP_ID_ALL,
                    order = DataStore.allGroupOrder
                )
                val onlyUnnamedDefault = visibleRealGroups.size <= 1 &&
                    visibleRealGroups.all { it.ungrouped && it.name.isNullOrBlank() }
                val newGroupList = ArrayList<ProxyGroup>()
                newGroupList.add(allVirtualGroup)
                if (!onlyUnnamedDefault) {
                    newGroupList.addAll(visibleRealGroups)
                }

                val desiredGroupId = selectedItem?.groupId ?: DataStore.selectedGroup
                var targetIndex = newGroupList.indexOfFirst { it.id == desiredGroupId }
                if (targetIndex < 0) {
                    targetIndex = 0
                    if (!select && DataStore.selectedGroup != newGroupList[0].id) {
                        DataStore.selectedGroup = newGroupList[0].id
                    }
                }
                selectedGroupIndex = targetIndex

                val runFunc = if (now) activity?.let { it::runOnUiThread } else groupPager::post
                if (runFunc != null) {
                    runFunc {
                        if (!select) {
                            groupPager.unregisterOnPageChangeCallback(updateSelectedCallback)
                        }
                        groupList = newGroupList
                        notifyDataSetChanged()
                        groupPager.setCurrentItem(selectedGroupIndex, false)
                        val hideTab = groupList.size < 2 && totalProfiles == 0
                        tabLayout.isGone = hideTab
                        toolbar.elevation = if (hideTab) 0F else dp2px(4).toFloat()
                        if (!select) {
                            groupPager.registerOnPageChangeCallback(updateSelectedCallback)
                        }
                    }
                }
            }
        }

        init {
            reload(true)
        }

        override fun getItemCount(): Int {
            return groupList.size
        }

        override fun createFragment(position: Int): Fragment {
            return GroupFragment().apply {
                proxyGroup = groupList[position]
                groupFragments[proxyGroup.id] = this
                if (position == selectedGroupIndex) {
                    selected = true
                }
            }
        }

        override fun getItemId(position: Int): Long {
            return groupList[position].id
        }

        override fun containsItem(itemId: Long): Boolean {
            return groupList.any { it.id == itemId }
        }

        override suspend fun groupAdd(group: ProxyGroup) {
            reload()
        }

        override suspend fun groupRemoved(groupId: Long) {
            reload()
        }

        override suspend fun groupUpdated(group: ProxyGroup) {
            val index = groupList.indexOfFirst { it.id == group.id }
            if (index == -1) {
                reload()
                return
            }

            tabLayout.post {
                if (index < groupList.size && groupList[index].id == group.id) {
                    groupList[index] = group
                    tabLayout.getTabAt(index)?.text = group.displayName()
                }
            }
        }

        override suspend fun groupUpdated(groupId: Long) = Unit

        override suspend fun onAdd(profile: ProxyEntity) {
            val hasCustomGroups = SagerDatabase.groupDao.allGroups().any { !it.ungrouped || !it.name.isNullOrBlank() }
            if (tabLayout.isGone || (hasCustomGroups && groupList.none { it.id == profile.groupId })) {
                reload()
            }
        }

        override suspend fun onUpdated(data: TrafficData) = Unit

        override suspend fun onUpdated(profile: ProxyEntity, noTraffic: Boolean) = Unit

        override suspend fun onRemoved(groupId: Long, profileId: Long) {
            val totalRemaining = SagerDatabase.proxyDao.getAll().size
            val group = groupList.find { it.id == groupId }
            if (totalRemaining == 0 || (group != null && group.ungrouped && group.name.isNullOrBlank() && SagerDatabase.proxyDao.countByGroup(groupId) == 0L)) {
                reload()
            }
        }
    }

    class GroupFragment : Fragment() {

        lateinit var proxyGroup: ProxyGroup
        var selected = false

        override fun onCreateView(
            inflater: LayoutInflater,
            container: ViewGroup?,
            savedInstanceState: Bundle?,
        ): View {
            return LayoutProfileListBinding.inflate(inflater).root
        }

        lateinit var undoManager: UndoSnackbarManager<ProxyEntity>
        var adapter: ConfigurationAdapter? = null

        override fun onSaveInstanceState(outState: Bundle) {
            super.onSaveInstanceState(outState)

            if (::proxyGroup.isInitialized) {
                outState.putParcelable("proxyGroup", proxyGroup)
            }
        }

        override fun onViewStateRestored(savedInstanceState: Bundle?) {
            super.onViewStateRestored(savedInstanceState)

            savedInstanceState?.getParcelable<ProxyGroup>("proxyGroup")?.also {
                proxyGroup = it
                onViewCreated(requireView(), null)
            }
        }

        private val isEnabled: Boolean
            get() {
                return DataStore.serviceState.let { it.canStop || it == BaseService.State.Stopped }
            }

        lateinit var layoutManager: LinearLayoutManager
        lateinit var configurationListView: RecyclerView

        val select by lazy {
            try {
                (parentFragment as ConfigurationFragment).select
            } catch (e: Exception) {
                Logs.e(e)
                false
            }
        }
        val selectedItem by lazy {
            try {
                (parentFragment as ConfigurationFragment).selectedItem
            } catch (e: Exception) {
                Logs.e(e)
                null
            }
        }

        override fun onResume() {
            super.onResume()

            if (::configurationListView.isInitialized && configurationListView.size == 0) {
                configurationListView.adapter = adapter
                runOnDefaultDispatcher {
                    adapter?.reloadProfiles()
                }
            } else if (!::configurationListView.isInitialized) {
                onViewCreated(requireView(), null)
            }
            configurationListView.requestFocus()
        }

        override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
            if (!::proxyGroup.isInitialized) return

            configurationListView = view.findViewById(R.id.configuration_list)
            layoutManager = FixedLinearLayoutManager(configurationListView)
            configurationListView.layoutManager = layoutManager
            adapter = ConfigurationAdapter()
            ProfileManager.addListener(adapter!!)
            GroupManager.addListener(adapter!!)
            configurationListView.adapter = adapter
            configurationListView.setItemViewCacheSize(20)
            configurationListView.attachLiquidJellyScroll()

            if (!select) {

                undoManager = UndoSnackbarManager(activity as MainActivity, adapter!!)

                ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
                    ItemTouchHelper.UP or ItemTouchHelper.DOWN, ItemTouchHelper.START
                ) {
                    override fun getSwipeDirs(
                        recyclerView: RecyclerView,
                        viewHolder: RecyclerView.ViewHolder,
                    ): Int {
                        return 0
                    }

                    override fun getDragDirs(
                        recyclerView: RecyclerView,
                        viewHolder: RecyclerView.ViewHolder,
                    ) = if (isEnabled && !proxyGroup.isAllGroup) super.getDragDirs(recyclerView, viewHolder) else 0

                    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                    }

                    override fun onMove(
                        recyclerView: RecyclerView,
                        viewHolder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder,
                    ): Boolean {
                        adapter?.move(
                            viewHolder.bindingAdapterPosition, target.bindingAdapterPosition
                        )
                        return true
                    }

                    override fun clearView(
                        recyclerView: RecyclerView,
                        viewHolder: RecyclerView.ViewHolder,
                    ) {
                        super.clearView(recyclerView, viewHolder)
                        adapter?.commitMove()
                    }
                }).attachToRecyclerView(configurationListView)

            }

        }

        override fun onDestroy() {
            adapter?.let {
                ProfileManager.removeListener(it)
                GroupManager.removeListener(it)
            }

            super.onDestroy()

            if (!::undoManager.isInitialized) return
            undoManager.flush()
        }

        inner class ConfigurationAdapter : RecyclerView.Adapter<ConfigurationHolder>(),
            ProfileManager.Listener,
            GroupManager.Listener,
            UndoSnackbarManager.Interface<ProxyEntity> {

            init {
                setHasStableIds(true)
            }

            var configurationIdList: MutableList<Long> = mutableListOf()
            val configurationList = HashMap<Long, ProxyEntity>()
            @Volatile
            private var groupTypes: Map<Long, Int> = emptyMap()

            fun isSubscriptionGroup(groupId: Long): Boolean {
                return groupTypes[groupId] == GroupType.SUBSCRIPTION
            }

            private fun getItem(profileId: Long): ProxyEntity {
                var profile = configurationList[profileId]
                if (profile == null) {
                    profile = ProfileManager.getProfile(profileId)
                    if (profile != null) {
                        configurationList[profileId] = profile
                    }
                }
                return profile!!
            }

            private fun getItemAt(index: Int) = getItem(configurationIdList[index])

            override fun onCreateViewHolder(
                parent: ViewGroup,
                viewType: Int,
            ): ConfigurationHolder {
                val layout = if (LiquidGlass.isClassic()) R.layout.layout_profile_classic else R.layout.layout_profile
                return ConfigurationHolder(
                    LayoutInflater.from(parent.context)
                        .inflate(layout, parent, false)
                )
            }

            override fun getItemId(position: Int): Long {
                return configurationIdList[position]
            }

            override fun onBindViewHolder(holder: ConfigurationHolder, position: Int) {
                try {
                    holder.bind(getItemAt(position))
                } catch (ignored: NullPointerException) { // when group deleted
                }
            }

            override fun getItemCount(): Int {
                return configurationIdList.size
            }

            private val updated = HashSet<ProxyEntity>()

            fun filter(name: String) {
                if (name.isEmpty()) {
                    reloadProfiles()
                    return
                }
                configurationIdList.clear()
                val lower = name.lowercase()
                configurationIdList.addAll(configurationList.filter {
                    it.value.displayName().lowercase().contains(lower) ||
                            it.value.displayType().lowercase().contains(lower) ||
                            it.value.displayAddress().lowercase().contains(lower)
                }.keys)
                notifyDataSetChanged()
            }

            fun move(from: Int, to: Int) {
                val first = getItemAt(from)
                var previousOrder = first.userOrder
                val (step, range) = if (from < to) Pair(1, from until to) else Pair(
                    -1, to + 1 downTo from
                )
                for (i in range) {
                    val next = getItemAt(i + step)
                    val order = next.userOrder
                    next.userOrder = previousOrder
                    previousOrder = order
                    configurationIdList[i] = next.id
                    updated.add(next)
                }
                first.userOrder = previousOrder
                configurationIdList[to] = first.id
                updated.add(first)
                notifyItemMoved(from, to)
            }

            fun commitMove() = runOnDefaultDispatcher {
                updated.forEach { SagerDatabase.proxyDao.updateProxy(it) }
                updated.clear()
            }

            fun remove(pos: Int) {
                if (pos < 0) return
                configurationIdList.removeAt(pos)
                notifyItemRemoved(pos)
            }

            override fun undo(actions: List<Pair<Int, ProxyEntity>>) {
                for ((index, item) in actions) {
                    configurationListView.post {
                        configurationList[item.id] = item
                        configurationIdList.add(index, item.id)
                        notifyItemInserted(index)
                    }
                }
            }

            override fun commit(actions: List<Pair<Int, ProxyEntity>>) {
                val profiles = actions.map { it.second }
                runOnDefaultDispatcher {
                    for (entity in profiles) {
                        ProfileManager.deleteProfile(entity.groupId, entity.id)
                    }
                }
            }

            override suspend fun onAdd(profile: ProxyEntity) {
                if (!proxyGroup.isAllGroup && profile.groupId != proxyGroup.id) return

                configurationListView.post {
                    if (::undoManager.isInitialized) {
                        undoManager.flush()
                    }
                    if (configurationIdList.contains(profile.id)) {
                        configurationList[profile.id] = profile
                        val existingIndex = configurationIdList.indexOf(profile.id)
                        if (existingIndex >= 0) notifyItemChanged(existingIndex)
                        return@post
                    }
                    val pos = itemCount
                    configurationList[profile.id] = profile
                    configurationIdList.add(profile.id)
                    notifyItemInserted(pos)
                }
            }

            override suspend fun onUpdated(profile: ProxyEntity, noTraffic: Boolean) {
                if (!proxyGroup.isAllGroup && profile.groupId != proxyGroup.id) return
                val index = configurationIdList.indexOf(profile.id)
                if (index < 0) return
                configurationListView.post {
                    if (::undoManager.isInitialized) {
                        undoManager.flush()
                    }
                    configurationList[profile.id] = profile
                    notifyItemChanged(index)
                    //
                    val oldProfile = configurationList[profile.id]
                    if (noTraffic && oldProfile != null) {
                        runOnDefaultDispatcher {
                            onUpdated(
                                TrafficData(
                                    id = profile.id,
                                    rx = oldProfile.rx,
                                    tx = oldProfile.tx
                                )
                            )
                        }
                    }
                }
            }

            override suspend fun onUpdated(data: TrafficData) {
                try {
                    val index = configurationIdList.indexOf(data.id)
                    if (index != -1) {
                        val holder = layoutManager.findViewByPosition(index)
                            ?.let { configurationListView.getChildViewHolder(it) } as ConfigurationHolder?
                        if (holder != null) {
                            onMainDispatcher {
                                holder.bind(holder.entity, data)
                            }
                        }
                    }
                } catch (e: Exception) {
                    Logs.w(e)
                }
            }

            override suspend fun onRemoved(groupId: Long, profileId: Long) {
                if (!proxyGroup.isAllGroup && groupId != proxyGroup.id) return
                val index = configurationIdList.indexOf(profileId)
                if (index < 0) return

                configurationListView.post {
                    configurationIdList.removeAt(index)
                    configurationList.remove(profileId)
                    notifyItemRemoved(index)
                }
            }

            override suspend fun groupAdd(group: ProxyGroup) {
                if (proxyGroup.isAllGroup) reloadProfiles()
            }

            override suspend fun groupRemoved(groupId: Long) {
                if (proxyGroup.isAllGroup) reloadProfiles()
            }

            override suspend fun groupUpdated(group: ProxyGroup) {
                if (proxyGroup.isAllGroup) {
                    reloadProfiles()
                    return
                }
                if (group.id != proxyGroup.id) return
                proxyGroup = group
                reloadProfiles()
            }

            override suspend fun groupUpdated(groupId: Long) {
                if (proxyGroup.isAllGroup) {
                    reloadProfiles()
                    return
                }
                if (groupId != proxyGroup.id) return
                proxyGroup = SagerDatabase.groupDao.getById(groupId) ?: return
                reloadProfiles()
            }

            fun reloadProfiles() {
                var newProfiles = if (proxyGroup.isAllGroup) {
                    val allGroups = SagerDatabase.groupDao.allGroups()
                    groupTypes = allGroups.associate { it.id to it.type }
                    val groupOrders = allGroups.associate { it.id to it.userOrder }
                    proxyGroup.order = DataStore.allGroupOrder
                    SagerDatabase.proxyDao.getAll().sortedWith(
                        compareBy<ProxyEntity>({ groupOrders[it.groupId] ?: Long.MAX_VALUE }, { it.userOrder })
                    )
                } else {
                    SagerDatabase.proxyDao.getByGroup(proxyGroup.id)
                }
                when (proxyGroup.order) {
                    GroupOrder.BY_NAME -> {
                        newProfiles = newProfiles.sortedBy { it.displayName() }

                    }

                    GroupOrder.BY_DELAY -> {
                        newProfiles =
                            newProfiles.sortedBy { if (it.status == 1) it.ping else 114514 }
                    }
                }

                configurationList.clear()
                configurationList.putAll(newProfiles.associateBy { it.id })
                val newProfileIds = newProfiles.map { it.id }

                var selectedProfileIndex = -1

                if (selected) {
                    val selectedProxy = selectedItem?.id ?: DataStore.selectedProxy
                    selectedProfileIndex = newProfileIds.indexOf(selectedProxy)
                }

                configurationListView.post {
                    configurationIdList.clear()
                    configurationIdList.addAll(newProfileIds)
                    notifyDataSetChanged()

                    if (selectedProfileIndex != -1) {
                        configurationListView.scrollTo(selectedProfileIndex, true)
                    } else if (newProfiles.isNotEmpty()) {
                        configurationListView.scrollTo(0, true)
                    }

                }
            }

        }

        val profileAccess = Mutex()
        val reloadAccess = Mutex()

        inner class ConfigurationHolder(val view: View) : RecyclerView.ViewHolder(view) {

            lateinit var entity: ProxyEntity
            private var lastSelectedCard: Boolean? = null

            val profileName: TextView = view.findViewById(R.id.profile_name)
            val profileType: TextView = view.findViewById(R.id.profile_type)
            val profileAddress: TextView = view.findViewById(R.id.profile_address)
            val profileStatus: TextView = view.findViewById(R.id.profile_status)

            val trafficText: TextView = view.findViewById(R.id.traffic_text)
            val selectedView: LinearLayout = view.findViewById(R.id.selected_view)
            val editButton: ImageView = view.findViewById(R.id.edit)
            val shareLayout: LinearLayout = view.findViewById(R.id.share)
            val shareLayer: LinearLayout = view.findViewById(R.id.share_layer)
            val shareButton: ImageView = view.findViewById(R.id.shareIcon)
            val removeButton: ImageView = view.findViewById(R.id.remove)

            fun bind(proxyEntity: ProxyEntity, trafficData: TrafficData? = null) {
                val pf = parentFragment as? ConfigurationFragment ?: return

                entity = proxyEntity
                val cardView = view as? MaterialCardView
                val classic = LiquidGlass.isClassic()
                view.attachJellyTouch(
                    squashX = 0.92f,
                    squashY = 0.88f,
                    popVelocityX = 3.2f,
                    popVelocityY = 3.8f,
                    tiltDegrees = 2.4f,
                    cornerRadiusDp = 24f
                )
                editButton.attachJellyTouch(squashX = 0.84f, squashY = 0.80f, cornerRadiusDp = 12f)
                shareLayout.attachJellyTouch(squashX = 0.84f, squashY = 0.80f, cornerRadiusDp = 12f)
                removeButton.attachJellyTouch(squashX = 0.84f, squashY = 0.80f, cornerRadiusDp = 12f)

                val selectNode = if (select) {
                    View.OnClickListener {
                        it.playJellyPop(0.8f)
                        (requireActivity() as SelectCallback).returnProfile(proxyEntity.id)
                    }
                } else {
                    View.OnClickListener {
                        it.playJellyPop(0.8f)
                        runOnDefaultDispatcher {
                            var update: Boolean
                            var lastSelected: Long
                            profileAccess.withLock {
                                update = DataStore.selectedProxy != proxyEntity.id
                                lastSelected = DataStore.selectedProxy
                                DataStore.selectedProxy = proxyEntity.id
                                onMainDispatcher {
                                    selectedView.visibility = View.VISIBLE
                                    selectedView.playJellyPop(1.0f)
                                    if (!classic && lastSelectedCard != true) {
                                        lastSelectedCard = true
                                        cardView?.applyLiquidGlassCard(selected = true)
                                    }
                                }
                            }

                            if (update) {
                                ProfileManager.postUpdate(lastSelected)
                                if (DataStore.serviceState.canStop && reloadAccess.tryLock()) {
                                    try {
                                        SagerNet.reloadService(switchProfile = true)
                                    } finally {
                                        reloadAccess.unlock()
                                    }
                                }
                            } else if (SagerNet.isTv) {
                                if (DataStore.serviceState.started) {
                                    SagerNet.stopService()
                                } else {
                                    SagerNet.startService()
                                }
                            }
                        }

                    }
                }

                view.setOnClickListener(selectNode)
                if (classic) view.findViewById<View>(R.id.content_lin).setOnClickListener(selectNode)

                profileName.text = proxyEntity.displayName()
                profileType.text = proxyEntity.displayType()
                val protocolColor = requireContext().getProtocolColor(proxyEntity.type)
                profileType.setTextColor(protocolColor)
                profileType.applyLiquidPillBadge(protocolColor)

                var rx = proxyEntity.rx
                var tx = proxyEntity.tx
                if (trafficData != null) {
                    // use new data
                    tx = trafficData.tx
                    rx = trafficData.rx
                }

                val showTraffic = rx + tx != 0L
                trafficText.isVisible = showTraffic
                if (showTraffic) {
                    trafficText.text = view.context.getString(
                        R.string.traffic,
                        Formatter.formatFileSize(view.context, tx),
                        Formatter.formatFileSize(view.context, rx)
                    )
                }

                var address = proxyEntity.displayAddress()
                if (showTraffic && address.length >= 30) {
                    address = address.substring(0, 27) + "..."
                }

                if (proxyEntity.requireBean().name.isBlank() || !pf.alwaysShowAddress) {
                    address = ""
                }

                profileAddress.text = address
                (trafficText.parent as View).isGone =
                    (!showTraffic || proxyEntity.status <= 0) && address.isBlank()

                if (proxyEntity.status <= 0) {
                    profileStatus.background = null
                    if (showTraffic) {
                        profileStatus.text = trafficText.text
                        profileStatus.setTextColor(requireContext().getColorAttr(android.R.attr.textColorSecondary))
                        trafficText.text = ""
                    } else {
                        profileStatus.text = ""
                    }
                } else if (proxyEntity.status == 1) {
                    val latencyColor = requireContext().getColour(
                        when {
                            classic -> R.color.material_green_500
                            proxyEntity.ping < 180 -> R.color.material_green_500
                            proxyEntity.ping < 450 -> R.color.material_amber_500
                            else -> R.color.material_orange_500
                        }
                    )
                    profileStatus.text = getString(R.string.available, proxyEntity.ping)
                    profileStatus.setTextColor(latencyColor)
                    profileStatus.applyLiquidPillBadge(latencyColor)
                } else {
                    val errColor = requireContext().getColour(R.color.material_red_500)
                    profileStatus.setTextColor(errColor)
                    profileStatus.applyLiquidPillBadge(errColor)
                    if (proxyEntity.status == 2) {
                        profileStatus.text = proxyEntity.error
                    }
                }

                if (proxyEntity.status == 3) {
                    val err = proxyEntity.error ?: "<?>"
                    val msg = Protocols.genFriendlyMsg(err)
                    profileStatus.text = if (msg != err) msg else getString(R.string.unavailable)
                    profileStatus.setOnClickListener {
                        alert(err).tryToShow()
                    }
                } else {
                    profileStatus.setOnClickListener(null)
                }

                editButton.setOnClickListener {
                    val isSub = if (proxyGroup.isAllGroup) {
                        adapter?.isSubscriptionGroup(proxyEntity.groupId) == true
                    } else {
                        proxyGroup.type == GroupType.SUBSCRIPTION
                    }
                    it.context.startActivity(
                        proxyEntity.settingIntent(it.context, isSub)
                    )
                }

                removeButton.setOnClickListener {
                    adapter?.let {
                        val index = it.configurationIdList.indexOf(proxyEntity.id)
                        if (index < 0) return@setOnClickListener
                        it.remove(index)
                        undoManager.remove(index to proxyEntity)
                    }
                }

                val selectOrChain = select || proxyEntity.type == ProxyEntity.TYPE_CHAIN
                shareLayout.isGone = selectOrChain
                editButton.isGone = select
                removeButton.isGone = select

                proxyEntity.nekoBean?.apply {
                    shareLayout.isGone = true
                }

                val isSelected = (selectedItem?.id ?: DataStore.selectedProxy) == proxyEntity.id
                val isStarted =
                    isSelected && DataStore.serviceState.started && DataStore.currentProfile == proxyEntity.id
                editButton.isEnabled = !isStarted
                removeButton.isEnabled = !isStarted
                selectedView.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE
                if (!classic && lastSelectedCard != isSelected) {
                    lastSelectedCard = isSelected
                    cardView?.applyLiquidGlassCard(selected = isSelected)
                }

                val iconInk = LiquidGlass.inkSecondary(requireContext())
                if (!select) {
                    editButton.setColorFilter(iconInk)
                    removeButton.setColorFilter(iconInk)
                }
                if (!selectOrChain) {
                    shareLayer.setBackgroundColor(Color.TRANSPARENT)
                    shareButton.setImageResource(R.drawable.ic_social_share)
                    shareButton.setColorFilter(iconInk)
                    shareButton.isVisible = true
                    shareLayout.setOnClickListener { anchor ->
                        showShareMenu(anchor, proxyEntity)
                    }
                }

            }

            private fun showShareMenu(anchor: View, proxyEntity: ProxyEntity) {
                if (!isAdded) return
                val safeRun: (() -> Unit) -> Unit = { action ->
                    try {
                        currentName = entity.displayName()!!
                        action()
                    } catch (e: Exception) {
                        Logs.w(e)
                        (activity as MainActivity).snackbar(e.readableMessage).show()
                    }
                }

                val menuItems = mutableListOf<LiquidMenuItem>()
                if (proxyEntity.haveLink()) {
                    val qrChildren = mutableListOf<LiquidMenuItem>()
                    val clipChildren = mutableListOf<LiquidMenuItem>()
                    if (proxyEntity.haveStandardLink()) {
                        qrChildren += LiquidMenuItem(
                            title = getString(R.string.standard),
                            onClick = { safeRun { showCode(entity.toStdLink()) } }
                        )
                        clipChildren += LiquidMenuItem(
                            title = getString(R.string.standard),
                            onClick = { safeRun { export(entity.toStdLink()) } }
                        )
                    }
                    qrChildren += LiquidMenuItem(
                        title = "SN Link",
                        onClick = { safeRun { showCode(entity.requireBean().toUniversalLink()) } }
                    )
                    clipChildren += LiquidMenuItem(
                        title = "SN Link",
                        onClick = { safeRun { export(entity.requireBean().toUniversalLink()) } }
                    )
                    menuItems += LiquidMenuItem(
                        title = getString(R.string.share_qr_nfc),
                        children = qrChildren
                    )
                    menuItems += LiquidMenuItem(
                        title = getString(R.string.action_export_clipboard),
                        children = clipChildren
                    )
                }
                if (proxyEntity.nekoBean == null) {
                    menuItems += LiquidMenuItem(
                        title = getString(R.string.menu_configuration),
                        children = listOf(
                            LiquidMenuItem(
                                title = getString(R.string.action_export_clipboard),
                                onClick = { safeRun { export(entity.exportConfig().first) } }
                            ),
                            LiquidMenuItem(
                                title = getString(R.string.action_export_file),
                                onClick = {
                                    safeRun {
                                        val cfg = entity.exportConfig()
                                        DataStore.serverConfig = cfg.first
                                        startFilesForResult(
                                            (parentFragment as ConfigurationFragment).exportConfig, cfg.second
                                        )
                                    }
                                }
                            )
                        )
                    )
                }
                if (menuItems.isNotEmpty()) {
                    LiquidMenuPopup.show(requireContext(), anchor, menuItems, widthDp = 210f)
                }
            }

            var currentName = ""
            fun showCode(link: String) {
                QRCodeDialog(link, currentName).showAllowingStateLoss(parentFragmentManager)
            }

            fun export(link: String) {
                val success = SagerNet.trySetPrimaryClip(link)
                (activity as MainActivity).snackbar(if (success) R.string.action_export_msg else R.string.action_export_err)
                    .show()
            }
        }

    }

    private val exportConfig =
        registerForActivityResult(ActivityResultContracts.CreateDocument()) { data ->
            if (data != null) {
                runOnDefaultDispatcher {
                    try {
                        (requireActivity() as MainActivity).contentResolver.openOutputStream(data)!!
                            .bufferedWriter()
                            .use {
                                it.write(DataStore.serverConfig)
                            }
                        onMainDispatcher {
                            snackbar(getString(R.string.action_export_msg)).show()
                        }
                    } catch (e: Exception) {
                        Logs.w(e)
                        onMainDispatcher {
                            snackbar(e.readableMessage).show()
                        }
                    }

                }
            }
        }

    private fun cancelSearch(searchView: SearchView) {
        searchView.onActionViewCollapsed()
        searchView.clearFocus()
    }

}
