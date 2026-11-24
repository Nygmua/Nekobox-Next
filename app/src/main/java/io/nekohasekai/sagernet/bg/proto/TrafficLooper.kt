package io.nekohasekai.sagernet.bg.proto

import android.os.IBinder
import io.nekohasekai.sagernet.aidl.SpeedDisplayData
import io.nekohasekai.sagernet.aidl.TrafficData
import io.nekohasekai.sagernet.bg.BaseService
import io.nekohasekai.sagernet.bg.SagerConnection
import io.nekohasekai.sagernet.database.DataStore
import io.nekohasekai.sagernet.database.ProfileManager
import io.nekohasekai.sagernet.fmt.TAG_BYPASS
import io.nekohasekai.sagernet.fmt.TAG_PROXY
import io.nekohasekai.sagernet.ktx.Logs
import io.nekohasekai.sagernet.ktx.runOnDefaultDispatcher
import kotlinx.coroutines.*

internal fun shouldPollTraffic(pauseOnScreenOff: Boolean, screenOn: Boolean, hasForeground: Boolean) =
    !pauseOnScreenOff || screenOn || hasForeground

class TrafficLooper
    (
    val data: BaseService.Data, private val sc: CoroutineScope
) {

    private var job: Job? = null
    private var trafficUpdater: TrafficUpdater? = null
    private val idMap = mutableMapOf<Long, TrafficUpdater.TrafficLooperData>() // id to 1 data
    private val tagMap = mutableMapOf<String, TrafficUpdater.TrafficLooperData>() // tag to 1 data
    private val displayInterval = DataStore.speedInterval.toLong()
    private val itemBypass = TrafficUpdater.TrafficLooperData(tag = TAG_BYPASS)

    suspend fun stop() {
        job?.cancelAndJoin()
        job = null
        // finally traffic post
        if (!DataStore.profileTrafficStatistics) return
        synchronized(this) { trafficUpdater?.updateAll() }
        val traffic = mutableMapOf<Long, TrafficData>()
        data.proxy?.config?.trafficMap?.forEach { (_, ents) ->
            for (ent in ents) {
                val item = idMap[ent.id] ?: return@forEach
                ent.rx = item.rx
                ent.tx = item.tx
                ProfileManager.updateProfile(ent) // update DB
                traffic[ent.id] = TrafficData(
                    id = ent.id,
                    rx = ent.rx,
                    tx = ent.tx,
                )
            }
        }
        data.binder.broadcast { b ->
            for (t in traffic) {
                b.cbTrafficUpdate(t.value)
            }
        }
        Logs.d("finally traffic post done")
    }

    fun prepare(proxy: ProxyInstance) {
        if (displayInterval <= 0) return
        idMap[-1] = itemBypass
        val tags = hashSetOf(TAG_PROXY, TAG_BYPASS)
        proxy.config.trafficMap.forEach { (tag, ents) ->
            tags.add(tag)
            for (ent in ents) {
                val item = TrafficUpdater.TrafficLooperData(
                    tag = tag,
                    rx = ent.rx,
                    tx = ent.tx,
                    rxBase = ent.rx,
                    txBase = ent.tx,
                    ignore = proxy.config.selectorGroupId >= 0L,
                )
                idMap[ent.id] = item
                tagMap[tag] = item
                Logs.d("traffic count $tag to ${ent.id}")
            }
        }
        if (proxy.config.selectorGroupId >= 0L) selectMain(proxy.config.mainEntId)
        trafficUpdater = TrafficUpdater(proxy.box::queryTrafficStats, idMap.values.toList())
        proxy.box.setV2rayStats(tags.joinToString("\n"))
    }

    fun start() {
        if (trafficUpdater != null) job = sc.launch(Dispatchers.Default) { loop() }
    }

    var selectorNowId = -114514L
    var selectorNowFakeTag = ""

    @Synchronized
    fun selectMain(id: Long) {
        Logs.d("select traffic count $TAG_PROXY to $id, old id is $selectorNowId")
        val oldData = idMap[selectorNowId]
        val newData = idMap[id] ?: return
        if (selectorNowId == id) return
        trafficUpdater?.updateAll()
        oldData?.apply {
            tag = selectorNowFakeTag
            ignore = true
            // post traffic when switch
            if (DataStore.profileTrafficStatistics) {
                data.proxy?.config?.trafficMap?.get(tag)?.firstOrNull()?.let {
                    it.rx = rx
                    it.tx = tx
                    runOnDefaultDispatcher {
                        ProfileManager.updateProfile(it) // update DB
                    }
                }
            }
        }
        selectorNowFakeTag = newData.tag
        selectorNowId = id
        newData.apply {
            tag = TAG_PROXY
            ignore = false
        }
        trafficUpdater?.updateTags()
    }

    private suspend fun loop() {
        val showDirectSpeed = DataStore.showDirectSpeed
        val profileTrafficStatistics = DataStore.profileTrafficStatistics

        val delivered = mutableMapOf<IBinder, MutableMap<Long, TrafficData>>()
        val callbacks = data.binder.callbackIdMap
        val foregroundId = SagerConnection.CONNECTION_ID_MAIN_ACTIVITY_FOREGROUND
        var refreshPolicy = true
        var pauseOnScreenOff = true
        while (currentCoroutineContext().isActive) {
            // Read the preference on visibility or service events, outside regular polling ticks.
            if (data.trafficUpdates.tryReceive().isSuccess || refreshPolicy) {
                pauseOnScreenOff = DataStore.powerPauseTrafficScreenOff
            }
            delivered.keys.retainAll(callbacks.keys)
            val hasForeground = callbacks.containsValue(foregroundId)
            if (data.state != BaseService.State.Connected ||
                !shouldPollTraffic(pauseOnScreenOff, data.notification?.listenPostSpeed == true, hasForeground)
            ) {
                data.trafficUpdates.receive()
                refreshPolicy = true
                continue
            }
            synchronized(this) { trafficUpdater?.updateAll() }
            if (!currentCoroutineContext().isActive) return

            // add all non-bypass to "main"
            var mainTxRate = 0L
            var mainRxRate = 0L
            var mainTx = 0L
            var mainRx = 0L
            tagMap.forEach { (_, it) ->
                if (!it.ignore) {
                    mainTxRate += it.txRate
                    mainRxRate += it.rxRate
                }
                mainTx += it.tx - it.txBase
                mainRx += it.rx - it.rxBase
            }

            // speed
            val speed = SpeedDisplayData(
                mainTxRate,
                mainRxRate,
                if (showDirectSpeed) itemBypass.txRate else 0L,
                if (showDirectSpeed) itemBypass.rxRate else 0L,
                mainTx,
                mainRx
            )

            // broadcast (MainActivity)
            if (hasForeground && data.state == BaseService.State.Connected) {
                data.binder.broadcast { b ->
                    val key = b.asBinder()
                    if (callbacks[key] != foregroundId) return@broadcast
                    b.cbSpeedUpdate(speed)
                    if (profileTrafficStatistics) {
                        val last = delivered.getOrPut(key) { mutableMapOf() }
                        idMap.forEach { (id, item) ->
                            val previous = last[id]
                            val rx = item.rx
                            val tx = item.tx
                            if (rx != (previous?.rx ?: item.rxBase) || tx != (previous?.tx ?: item.txBase)) {
                                val update = TrafficData(id = id, rx = rx, tx = tx)
                                b.cbTrafficUpdate(update)
                                last[id] = update
                            }
                        }
                    }
                }
            }

            // ServiceNotification
            data.notification?.apply {
                if (listenPostSpeed) postNotificationSpeedUpdate(speed)
            }

            refreshPolicy = withTimeoutOrNull(displayInterval) { data.trafficUpdates.receive() } != null
        }
    }
}
