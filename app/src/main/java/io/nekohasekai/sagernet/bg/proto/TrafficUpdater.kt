package io.nekohasekai.sagernet.bg.proto

import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder

class TrafficUpdater(
    private val queryStats: (String) -> ByteArray?,
    private val items: List<TrafficLooperData>,
    private val elapsedTime: () -> Long = SystemClock::elapsedRealtime,
) {

    class TrafficLooperData(
        // Don't associate proxyEntity
        var tag: String,
        var tx: Long = 0,
        var rx: Long = 0,
        var txBase: Long = 0,
        var rxBase: Long = 0,
        var txRate: Long = 0,
        var rxRate: Long = 0,
        var ignore: Boolean = false,
    )

    private var lastUpdate = elapsedTime()
    private var activeTags = ""
    private var activeItems: Collection<List<TrafficLooperData>> = emptyList()

    init {
        updateTags()
    }

    fun updateTags() {
        val groups = items.filterNot { it.ignore }.groupBy { it.tag }
        activeTags = groups.keys.joinToString("\n")
        activeItems = groups.values
    }

    fun updateAll() {
        if (activeItems.isEmpty()) return
        val data = queryStats(activeTags) ?: return
        if (data.size != activeItems.size * 2 * Long.SIZE_BYTES) return
        val totals = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val now = elapsedTime()
        val interval = now - lastUpdate
        lastUpdate = now
        for (group in activeItems) {
            val tx = totals.long
            val rx = totals.long
            val txRate = if (interval > 0) tx * 1000 / interval else 0L
            val rxRate = if (interval > 0) rx * 1000 / interval else 0L
            for (item in group) {
                item.tx += tx
                item.rx += rx
                item.txRate = txRate
                item.rxRate = rxRate
            }
        }
    }
}
