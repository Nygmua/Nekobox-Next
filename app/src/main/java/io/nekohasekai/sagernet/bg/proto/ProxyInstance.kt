package io.nekohasekai.sagernet.bg.proto

import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.bg.ServiceNotification
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProxyEntity
import io.nekohasekai.sagernet.database.VpnAppRouting
import io.nekohasekai.sagernet.fmt.buildConfig
import kotlinx.coroutines.runBlocking

class ProxyInstance(profile: ProxyEntity, var service: BaseService.Interface? = null) :
    BoxInstance(profile) {

    internal lateinit var vpnApps: VpnAppRouting
        private set
    private var metaRouting = false
    var displayProfileName = ServiceNotification.genTitle(profile)
    var looper: TrafficLooper? = null

    override fun buildConfig() {
        vpnApps = DataStore.vpnAppRouting
        metaRouting = DataStore.metaAutoRouting
        config = buildConfig(profile, metaAutoRouting = metaRouting)
    }

    fun hasChangedAppRouting(): Boolean {
        val current = DataStore.vpnAppRouting
        return metaRouting != DataStore.metaAutoRouting || vpnApps.scope != current.scope ||
            vpnApps.selected != current.selected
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
