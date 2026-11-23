package io.nekohasekai.sagernet.bg.proto

import io.nekohasekai.sagernet.BuildConfig
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.bg.ServiceNotification
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.ktx.Logs
import kotlinx.coroutines.runBlocking
import moe.matsuri.nb4a.utils.JavaUtil

class ProxyInstance(profile: ProxyEntity, var service: BaseService.Interface? = null) :
    BoxInstance(profile) {

    var notTmp = true

    var lastSelectorGroupId = -1L
    var displayProfileName = ServiceNotification.genTitle(profile)
    private data class RoutingSnapshot(
        val metaAutoRouting: Boolean,
        val proxyApps: Boolean,
        val bypass: Boolean,
        val individual: String,
    )
    private var lastAppRouting: RoutingSnapshot? = null

    // for TrafficLooper
    var looper: TrafficLooper? = null

    override fun buildConfig() {
        lastAppRouting = appRouting()
        super.buildConfig()
        lastSelectorGroupId = super.config.selectorGroupId
        //
        if (notTmp) Logs.d(config.config)
        if (notTmp && BuildConfig.DEBUG) Logs.d(JavaUtil.gson.toJson(config.trafficMap))
    }

    fun hasChangedAppRouting() = lastAppRouting != appRouting()

    private fun appRouting(): RoutingSnapshot = RoutingSnapshot(
        metaAutoRouting = DataStore.metaAutoRouting,
        proxyApps = DataStore.proxyApps,
        bypass = if (DataStore.proxyApps) DataStore.bypass else false,
        individual = if (DataStore.proxyApps) DataStore.individual else "",
    )

    // only use this in temporary instance
    fun buildConfigTmp() {
        notTmp = false
        buildConfig()
    }

    override suspend fun init() {
        super.init()
        pluginConfigs.forEach { (_, plugin) ->
            val (_, content) = plugin
            Logs.d(content)
        }
    }

    override suspend fun loadConfig() {
        super.loadConfig()
    }

    override fun launch() {
        box.setAsMain()
        val data = service?.data
        val traffic = data?.let { TrafficLooper(it, it.binder).apply { prepare(this@ProxyInstance) } }
        super.launch() // start box
        looper = traffic
        traffic?.start()
    }

    override fun close() {
        val runningLooper = looper
        looper = null
        try {
            runBlocking { runningLooper?.stop() }
        } finally {
            super.close()
        }
    }
}
