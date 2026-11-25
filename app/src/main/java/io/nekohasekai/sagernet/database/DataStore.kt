package io.nekohasekai.sagernet.database

import android.os.Binder
import androidx.preference.PreferenceDataStore
import io.nekohasekai.sagernet.CONNECTION_TEST_URL
import io.nekohasekai.sagernet.GroupOrder
import io.nekohasekai.sagernet.GroupType
import io.nekohasekai.sagernet.IPv6Mode
import io.nekohasekai.sagernet.Key
import io.nekohasekai.sagernet.TunImplementation
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.bg.VpnService
import io.nekohasekai.sagernet.database.preference.OnPreferenceDataStoreChangeListener
import io.nekohasekai.sagernet.database.preference.PublicDatabase
import io.nekohasekai.sagernet.database.preference.RoomPreferenceDataStore
import io.nekohasekai.sagernet.ktx.boolean
import io.nekohasekai.sagernet.ktx.int
import io.nekohasekai.sagernet.ktx.long
import io.nekohasekai.sagernet.ktx.parsePort
import io.nekohasekai.sagernet.ktx.string
import io.nekohasekai.sagernet.ktx.stringToInt
import io.nekohasekai.sagernet.ktx.stringToIntIfExists
import io.nekohasekai.sagernet.utils.DefaultAppRouting
import io.nekohasekai.sagernet.utils.shouldAutoCheckUpdate
import moe.matsuri.nb4a.TempDatabase

object DataStore : OnPreferenceDataStoreChangeListener {

    // share service state in main & bg process
    @Volatile
    var serviceState = BaseService.State.Idle

    val configurationStore = RoomPreferenceDataStore(PublicDatabase.kvPairDao)
    val profileCacheStore = RoomPreferenceDataStore(TempDatabase.profileCacheDao)

    // last used, but may not be running
    var currentProfile by configurationStore.long(Key.PROFILE_CURRENT)

    var selectedProxy by configurationStore.long(Key.PROFILE_ID)
    var selectedGroup by configurationStore.long(Key.PROFILE_GROUP) { ProxyGroup.GROUP_ID_ALL }
    var allGroupOrder by configurationStore.int(Key.ALL_GROUP_ORDER) { GroupOrder.ORIGIN }

    // only in bg process
    var vpnService: VpnService? = null
    var baseService: BaseService.Interface? = null

    // main

    var runningTest = false

    fun currentGroupId(): Long {
        val currentSelected = configurationStore.getLong(Key.PROFILE_GROUP, -1L)
        if (currentSelected > 0L) return currentSelected
        val groups = SagerDatabase.groupDao.allGroups()
        if (groups.isNotEmpty()) {
            val groupId = groups[0].id
            if (currentSelected != ProxyGroup.GROUP_ID_ALL) {
                selectedGroup = groupId
            }
            return groupId
        }
        val groupId = SagerDatabase.groupDao.createGroup(ProxyGroup(ungrouped = true))
        if (currentSelected != ProxyGroup.GROUP_ID_ALL) {
            selectedGroup = groupId
        }
        return groupId
    }

    fun currentGroup(): ProxyGroup {
        var group: ProxyGroup? = null
        val currentSelected = configurationStore.getLong(Key.PROFILE_GROUP, -1L)
        if (currentSelected > 0L) {
            group = SagerDatabase.groupDao.getById(currentSelected)
        }
        if (group != null) return group
        val groups = SagerDatabase.groupDao.allGroups()
        if (groups.isEmpty()) {
            group = ProxyGroup(ungrouped = true).apply {
                id = SagerDatabase.groupDao.createGroup(this)
            }
        } else {
            group = groups[0]
        }
        if (currentSelected != ProxyGroup.GROUP_ID_ALL) {
            selectedGroup = group.id
        }
        return group
    }

    fun selectedGroupForImport(): Long {
        val currentSelected = configurationStore.getLong(Key.PROFILE_GROUP, -1L)
        if (currentSelected > 0L) {
            val current = SagerDatabase.groupDao.getById(currentSelected)
            if (current != null && current.type == GroupType.BASIC) return current.id
        }
        val groups = SagerDatabase.groupDao.allGroups()
        groups.find { it.ungrouped }?.let { return it.id }
        groups.find { it.type == GroupType.BASIC }?.let { return it.id }
        return SagerDatabase.groupDao.createGroup(ProxyGroup(ungrouped = true))
    }

    var appTLSVersion by configurationStore.string(Key.APP_TLS_VERSION)
    var enableClashAPI by configurationStore.boolean(Key.ENABLE_CLASH_API)
    var showBottomBar by configurationStore.boolean(Key.SHOW_BOTTOM_BAR)

    var allowInsecureOnRequest by configurationStore.boolean(Key.ALLOW_INSECURE_ON_REQUEST)
    var networkChangeResetConnections by configurationStore.boolean(Key.NETWORK_CHANGE_RESET_CONNECTIONS) { true }
    var wakeResetConnections by configurationStore.boolean(Key.WAKE_RESET_CONNECTIONS)
    var powerSmartFindProcess by configurationStore.boolean(Key.POWER_SMART_FIND_PROCESS) { true }
    var powerPauseTrafficScreenOff by configurationStore.boolean(Key.POWER_PAUSE_TRAFFIC_SCREEN_OFF) { true }
    var powerDozeCoreSleep by configurationStore.boolean(Key.POWER_DOZE_CORE_SLEEP) { true }

    //

    var isExpert by configurationStore.boolean(Key.APP_EXPERT)
    var appTheme by configurationStore.int(Key.APP_THEME)
    var nightTheme by configurationStore.stringToInt(Key.NIGHT_THEME)
    var serviceMode by configurationStore.string(Key.SERVICE_MODE) { Key.MODE_VPN }

    var trafficSniffing by configurationStore.stringToInt(Key.TRAFFIC_SNIFFING) { 1 }
    var resolveDestination by configurationStore.boolean(Key.RESOLVE_DESTINATION)

    var mtu by configurationStore.stringToInt(Key.MTU) { 9000 }

    var bypassLan by configurationStore.boolean(Key.BYPASS_LAN)
    var bypassLanInCore by configurationStore.boolean(Key.BYPASS_LAN_IN_CORE)

    var allowAccess by configurationStore.boolean(Key.ALLOW_ACCESS)
    var speedInterval by configurationStore.stringToInt(Key.SPEED_INTERVAL)
    var showGroupInNotification by configurationStore.boolean("showGroupInNotification")

    var globalCustomConfig by configurationStore.string(Key.GLOBAL_CUSTOM_CONFIG) { "" }

    var remoteDns by configurationStore.string(Key.REMOTE_DNS) { "https://dns.google/dns-query" }
    var directDns by configurationStore.string(Key.DIRECT_DNS) { "https://223.5.5.5/dns-query" }
    var enableDnsRouting by configurationStore.boolean(Key.ENABLE_DNS_ROUTING) { true }
    var enableFakeDns by configurationStore.boolean(Key.ENABLE_FAKEDNS) { true }

    var rulesProvider by configurationStore.stringToInt(Key.RULES_PROVIDER)
    var logLevel by configurationStore.stringToInt(Key.LOG_LEVEL)
    var logBufSize by configurationStore.int(Key.LOG_BUF_SIZE) { 0 }
    var acquireWakeLock by configurationStore.boolean(Key.ACQUIRE_WAKE_LOCK)

    // hopefully hashCode = mHandle doesn't change, currently this is true from KitKat to Nougat
    private val userIndex by lazy { Binder.getCallingUserHandle().hashCode() }
    var mixedPort: Int
        get() = getLocalPort(Key.MIXED_PORT, 2080)
        set(value) = saveLocalPort(Key.MIXED_PORT, value)

    fun initGlobal() {
        if (configurationStore.getString(Key.MIXED_PORT) == null) {
            mixedPort = mixedPort
        }
    }


    private fun getLocalPort(key: String, default: Int): Int {
        return parsePort(configurationStore.getString(key), default + userIndex)
    }

    private fun saveLocalPort(key: String, value: Int) {
        configurationStore.putString(key, "$value")
    }

    var ipv6Mode by configurationStore.stringToInt(Key.IPV6_MODE) { IPv6Mode.ENABLE }
    var appLanguage by configurationStore.string(Key.APP_LANGUAGE) { "" }
    var autoCheckUpdates by configurationStore.boolean(Key.AUTO_CHECK_UPDATES) { true }
    var lastAutoUpdateCheck by configurationStore.long(Key.LAST_AUTO_UPDATE_CHECK) { 0L }
    var ignoredUpdateTag by configurationStore.string(Key.IGNORED_UPDATE_TAG) { "" }

    @Synchronized
    internal fun claimAutoUpdateCheck(now: Long): Boolean {
        val enabled = autoCheckUpdates
        val last = lastAutoUpdateCheck
        val due = shouldAutoCheckUpdate(enabled, last, now)
        // Count failed attempts too. If the device clock moved back, restart the cooldown.
        if (due || (enabled && now > 0 && last > now)) lastAutoUpdateCheck = now
        return due
    }

    var meteredNetwork by configurationStore.boolean(Key.METERED_NETWORK)
    var metaAutoRouting: Boolean
        get() = resolveMetaAutoRouting(
            saved = configurationStore.getBoolean(Key.META_AUTO_ROUTING),
            legacyMode = configurationStore.getString(Key.APP_ROUTING_MODE)
        )
        set(value) {
            configurationStore.putBoolean(Key.META_AUTO_ROUTING, value)
        }
    var metaRuleSource by configurationStore.string(Key.META_RULE_SOURCE) { "metacubex" }
    var metaRoutingMode by configurationStore.string(Key.META_ROUTING_MODE) { "bypass_cn" }
    var metaBlockAds by configurationStore.boolean(Key.META_BLOCK_ADS) { false }
    internal var vpnAppRouting: VpnAppRouting
        get() {
            configurationStore.getString(Key.VPN_APP_ROUTING)?.let { return VpnAppRouting.decode(it) }
            return VpnAppRouting.fromLegacy(
                configurationStore.getBoolean(Key.PROXY_APPS), configurationStore.getBoolean(Key.BYPASS_MODE),
                configurationStore.getString(Key.INDIVIDUAL), configurationStore.getBoolean(Key.PROXY_APPS_INITIALIZED) == true,
                configurationStore.getString(Key.APP_ROUTING_MODE), DefaultAppRouting::autoSelectPackages
            )
        }
        set(value) = configurationStore.putString(Key.VPN_APP_ROUTING, value.encode())
    var showDirectSpeed by configurationStore.boolean(Key.SHOW_DIRECT_SPEED) { true }

    val persistAcrossReboot by configurationStore.boolean(Key.PERSIST_ACROSS_REBOOT) { false }

    var appendHttpProxy by configurationStore.boolean(Key.APPEND_HTTP_PROXY)
    var connectionTestURL by configurationStore.string(Key.CONNECTION_TEST_URL) { CONNECTION_TEST_URL }
    var connectionTestConcurrent by configurationStore.int("connectionTestConcurrent") { 5 }
    var alwaysShowAddress by configurationStore.boolean(Key.ALWAYS_SHOW_ADDRESS)

    var tunImplementation by configurationStore.stringToInt(Key.TUN_IMPLEMENTATION) { TunImplementation.MIXED }
    var profileTrafficStatistics by configurationStore.boolean(Key.PROFILE_TRAFFIC_STATISTICS) { true }

    var yacdURL by configurationStore.string(Key.YACD_URL) { "http://127.0.0.1:9090/ui" }

    // Liquid Glass & Motion
    var classicUi by configurationStore.boolean(Key.CLASSIC_UI)
    var liquidHaptics by configurationStore.boolean(Key.LIQUID_HAPTICS) { true }

    @Volatile
    private var liquidLevelsChecked = false

    fun ensureLiquidLevelsMigrated() {
        if (liquidLevelsChecked) return
        synchronized(this) {
            if (liquidLevelsChecked) return
            if (configurationStore.getBoolean(Key.LIQUID_LEVELS_V154_MIGRATED) != true) {
                val migrated = resolveLiquidLevelsV154(
                    legacyJellyMode = configurationStore.getString(Key.LIQUID_JELLY_MODE)?.toIntOrNull(),
                    legacyDialogBlur = configurationStore.getBoolean(Key.LIQUID_DIALOG_BLUR),
                    legacyAmbientGlow = configurationStore.getBoolean(Key.LIQUID_AMBIENT_GLOW),
                    legacyScrollEffect = configurationStore.getBoolean(Key.LIQUID_SCROLL_EFFECT),
                )
                configurationStore.putString(Key.LIQUID_JELLY_MODE, migrated.jellyLevel.toString())
                configurationStore.putInt(Key.LIQUID_DIALOG_BLUR_LEVEL, migrated.dialogBlurLevel)
                configurationStore.putInt(Key.LIQUID_AMBIENT_GLOW_LEVEL, migrated.ambientGlowLevel)
                configurationStore.putInt(Key.LIQUID_SCROLL_EFFECT_LEVEL, migrated.scrollEffectLevel)
                configurationStore.putBoolean(Key.LIQUID_LEVELS_V154_MIGRATED, true)
            }
            liquidLevelsChecked = true
        }
    }

    var liquidJellyMode: Int
        get() {
            ensureLiquidLevelsMigrated()
            return (configurationStore.getString(Key.LIQUID_JELLY_MODE)?.toIntOrNull() ?: 1).coerceIn(0, 5)
        }
        set(value) {
            ensureLiquidLevelsMigrated()
            configurationStore.putString(Key.LIQUID_JELLY_MODE, value.coerceIn(0, 5).toString())
        }

    var liquidDialogBlurLevel: Int
        get() {
            ensureLiquidLevelsMigrated()
            return (configurationStore.getInt(Key.LIQUID_DIALOG_BLUR_LEVEL) ?: 3).coerceIn(0, 5)
        }
        set(value) {
            ensureLiquidLevelsMigrated()
            val clamped = value.coerceIn(0, 5)
            configurationStore.putInt(Key.LIQUID_DIALOG_BLUR_LEVEL, clamped)
            configurationStore.putBoolean(Key.LIQUID_DIALOG_BLUR, clamped > 0)
        }

    var liquidAmbientGlowLevel: Int
        get() {
            ensureLiquidLevelsMigrated()
            return (configurationStore.getInt(Key.LIQUID_AMBIENT_GLOW_LEVEL) ?: 1).coerceIn(0, 5)
        }
        set(value) {
            ensureLiquidLevelsMigrated()
            val clamped = value.coerceIn(0, 5)
            configurationStore.putInt(Key.LIQUID_AMBIENT_GLOW_LEVEL, clamped)
            configurationStore.putBoolean(Key.LIQUID_AMBIENT_GLOW, clamped > 0)
        }

    var liquidScrollEffectLevel: Int
        get() {
            ensureLiquidLevelsMigrated()
            return (configurationStore.getInt(Key.LIQUID_SCROLL_EFFECT_LEVEL) ?: 1).coerceIn(0, 5)
        }
        set(value) {
            ensureLiquidLevelsMigrated()
            val clamped = value.coerceIn(0, 5)
            configurationStore.putInt(Key.LIQUID_SCROLL_EFFECT_LEVEL, clamped)
            configurationStore.putBoolean(Key.LIQUID_SCROLL_EFFECT, clamped > 0)
        }

    var liquidDialogBlur: Boolean
        get() = liquidDialogBlurLevel > 0
        set(value) {
            liquidDialogBlurLevel = if (value) 3 else 0
        }

    var liquidAmbientGlow: Boolean
        get() = liquidAmbientGlowLevel > 0
        set(value) {
            liquidAmbientGlowLevel = if (value) 1 else 0
        }

    var liquidScrollEffect: Boolean
        get() = liquidScrollEffectLevel > 0
        set(value) {
            liquidScrollEffectLevel = if (value) 1 else 0
        }

    // protocol

    var globalAllowInsecure by configurationStore.boolean(Key.GLOBAL_ALLOW_INSECURE) { false }

    // old cache, DO NOT ADD

    var dirty by profileCacheStore.boolean(Key.PROFILE_DIRTY)
    var editingId by profileCacheStore.long(Key.PROFILE_ID)
    var editingGroup by profileCacheStore.long(Key.PROFILE_GROUP)
    var profileName by profileCacheStore.string(Key.PROFILE_NAME)
    var serverAddress by profileCacheStore.string(Key.SERVER_ADDRESS)
    var serverPort by profileCacheStore.stringToInt(Key.SERVER_PORT)
    var serverPorts by profileCacheStore.string("serverPorts")
    var serverUsername by profileCacheStore.string(Key.SERVER_USERNAME)
    var serverPassword by profileCacheStore.string(Key.SERVER_PASSWORD)
    var serverPassword1 by profileCacheStore.string(Key.SERVER_PASSWORD1)
    var serverMethod by profileCacheStore.string(Key.SERVER_METHOD)

    var sharedStorage by profileCacheStore.string("sharedStorage")

    var serverProtocol by profileCacheStore.string(Key.SERVER_PROTOCOL)
    var serverObfs by profileCacheStore.string(Key.SERVER_OBFS)

    var serverNetwork by profileCacheStore.string(Key.SERVER_NETWORK)
    var serverHost by profileCacheStore.string(Key.SERVER_HOST)
    var serverPath by profileCacheStore.string(Key.SERVER_PATH)
    var serverSNI by profileCacheStore.string(Key.SERVER_SNI)
    var serverEncryption by profileCacheStore.string(Key.SERVER_ENCRYPTION)
    var serverALPN by profileCacheStore.string(Key.SERVER_ALPN)
    var serverCertificates by profileCacheStore.string(Key.SERVER_CERTIFICATES)
    var serverMTU by profileCacheStore.stringToInt(Key.SERVER_MTU)
    var serverHeaders by profileCacheStore.string(Key.SERVER_HEADERS)
    var serverAllowInsecure by profileCacheStore.boolean(Key.SERVER_ALLOW_INSECURE)

    var serverAuthType by profileCacheStore.stringToInt(Key.SERVER_AUTH_TYPE)
    var serverUploadSpeed by profileCacheStore.stringToInt(Key.SERVER_UPLOAD_SPEED)
    var serverDownloadSpeed by profileCacheStore.stringToInt(Key.SERVER_DOWNLOAD_SPEED)
    var serverStreamReceiveWindow by profileCacheStore.stringToIntIfExists(Key.SERVER_STREAM_RECEIVE_WINDOW)
    var serverConnectionReceiveWindow by profileCacheStore.stringToIntIfExists(Key.SERVER_CONNECTION_RECEIVE_WINDOW)
    var serverDisableMtuDiscovery by profileCacheStore.boolean(Key.SERVER_DISABLE_MTU_DISCOVERY)
    var serverHopInterval by profileCacheStore.stringToInt(Key.SERVER_HOP_INTERVAL) { 10 }

    var protocolVersion by profileCacheStore.stringToInt(Key.PROTOCOL_VERSION) { 2 } // default is SOCKS5

    var serverProtocolInt by profileCacheStore.stringToInt(Key.SERVER_PROTOCOL)
    var serverPrivateKey by profileCacheStore.string(Key.SERVER_PRIVATE_KEY)
    var serverInsecureConcurrency by profileCacheStore.stringToInt(Key.SERVER_INSECURE_CONCURRENCY)

    var serverUDPRelayMode by profileCacheStore.string(Key.SERVER_UDP_RELAY_MODE)
    var serverCongestionController by profileCacheStore.string(Key.SERVER_CONGESTION_CONTROLLER)
    var serverDisableSNI by profileCacheStore.boolean(Key.SERVER_DISABLE_SNI)
    var serverReduceRTT by profileCacheStore.boolean(Key.SERVER_REDUCE_RTT)

    var routeName by profileCacheStore.string(Key.ROUTE_NAME)
    var routeDomain by profileCacheStore.string(Key.ROUTE_DOMAIN)
    var routeIP by profileCacheStore.string(Key.ROUTE_IP)
    var routePort by profileCacheStore.string(Key.ROUTE_PORT)
    var routeSourcePort by profileCacheStore.string(Key.ROUTE_SOURCE_PORT)
    var routeNetwork by profileCacheStore.string(Key.ROUTE_NETWORK)
    var routeSource by profileCacheStore.string(Key.ROUTE_SOURCE)
    var routeProtocol by profileCacheStore.string(Key.ROUTE_PROTOCOL)
    var routeOutbound by profileCacheStore.stringToInt(Key.ROUTE_OUTBOUND)
    var routeOutboundRule by profileCacheStore.long(Key.ROUTE_OUTBOUND + "Long")
    var routePackages by profileCacheStore.string(Key.ROUTE_PACKAGES)

    var frontProxy by profileCacheStore.long(Key.GROUP_FRONT_PROXY + "Long")
    var landingProxy by profileCacheStore.long(Key.GROUP_LANDING_PROXY + "Long")
    var frontProxyTmp by profileCacheStore.stringToInt(Key.GROUP_FRONT_PROXY)
    var landingProxyTmp by profileCacheStore.stringToInt(Key.GROUP_LANDING_PROXY)

    var serverConfig by profileCacheStore.string(Key.SERVER_CONFIG)
    var serverCustom by profileCacheStore.string(Key.SERVER_CUSTOM)
    var serverCustomOutbound by profileCacheStore.string(Key.SERVER_CUSTOM_OUTBOUND)

    var groupName by profileCacheStore.string(Key.GROUP_NAME)
    var groupType by profileCacheStore.stringToInt(Key.GROUP_TYPE)
    var groupOrder by profileCacheStore.stringToInt(Key.GROUP_ORDER)
    var groupIsSelector by profileCacheStore.boolean(Key.GROUP_IS_SELECTOR)

    var subscriptionLink by profileCacheStore.string(Key.SUBSCRIPTION_LINK)
    var subscriptionForceResolve by profileCacheStore.boolean(Key.SUBSCRIPTION_FORCE_RESOLVE)
    var subscriptionDeduplication by profileCacheStore.boolean(Key.SUBSCRIPTION_DEDUPLICATION)
    var subscriptionUpdateWhenConnectedOnly by profileCacheStore.boolean(Key.SUBSCRIPTION_UPDATE_WHEN_CONNECTED_ONLY)
    var subscriptionUserAgent by profileCacheStore.string(Key.SUBSCRIPTION_USER_AGENT)
    var subscriptionAutoUpdate by profileCacheStore.boolean(Key.SUBSCRIPTION_AUTO_UPDATE)
    var subscriptionAutoUpdateDelay by profileCacheStore.stringToInt(Key.SUBSCRIPTION_AUTO_UPDATE_DELAY) { 360 }

    var rulesFirstCreate by profileCacheStore.boolean("rulesFirstCreate")

    override fun onPreferenceDataStoreChanged(store: PreferenceDataStore, key: String) {
    }
}

internal data class LiquidLevelsV154(
    val jellyLevel: Int,
    val dialogBlurLevel: Int,
    val ambientGlowLevel: Int,
    val scrollEffectLevel: Int,
)

/**
 * One-time v1.5.4 migration: defaults motion/glow/scroll to Light (level 1) for lag-free fluidity
 * and keeps backdrop glass blur at the current Standard default (level 3), while respecting any
 * explicit Off choices from earlier versions.
 */
internal fun resolveLiquidLevelsV154(
    legacyJellyMode: Int?,
    legacyDialogBlur: Boolean?,
    legacyAmbientGlow: Boolean?,
    legacyScrollEffect: Boolean?,
): LiquidLevelsV154 = LiquidLevelsV154(
    jellyLevel = if (legacyJellyMode == 0) 0 else 1,
    dialogBlurLevel = if (legacyDialogBlur == false) 0 else 3,
    ambientGlowLevel = if (legacyAmbientGlow == false) 0 else 1,
    scrollEffectLevel = if (legacyScrollEffect == false) 0 else 1,
)

internal fun resolveMetaAutoRouting(saved: Boolean?, legacyMode: String?): Boolean {
    if (saved != null) return saved
    return when (legacyMode) {
        "OFF" -> false
        else -> true
    }
}
