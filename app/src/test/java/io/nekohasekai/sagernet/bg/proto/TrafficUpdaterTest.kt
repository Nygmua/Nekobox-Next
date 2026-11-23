package io.nekohasekai.sagernet.bg.proto

import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class TrafficUpdaterTest {
    @Test
    fun readsEachActiveTagOnceAndKeepsTotalsWhenSelectingAnotherNode() {
        val direct = TrafficUpdater.TrafficLooperData("direct")
        val proxy = TrafficUpdater.TrafficLooperData("proxy", tx = 10)
        val chained = TrafficUpdater.TrafficLooperData("proxy")
        val alternate = TrafficUpdater.TrafficLooperData("candidate", ignore = true)
        var now = 1000L
        var counters = longArrayOf(25, 50, 100, 200)
        val requests = mutableListOf<String>()
        val updater = TrafficUpdater(
            queryStats = { tags ->
                requests.add(tags)
                ByteBuffer.allocate(counters.size * Long.SIZE_BYTES)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .apply { counters.forEach { putLong(it) } }
                    .array()
            },
            items = listOf(direct, proxy, chained, alternate),
            elapsedTime = { now },
        )

        now += 250
        updater.updateAll()
        assertEquals(listOf("direct\nproxy"), requests)
        assertEquals(50L, direct.rx)
        assertEquals(110L, proxy.tx)
        assertEquals(400L, proxy.txRate)
        assertEquals(100L, chained.tx)
        assertEquals(0L, alternate.tx)

        proxy.ignore = true
        chained.ignore = true
        alternate.tag = "proxy"
        alternate.ignore = false
        updater.updateTags()
        counters = longArrayOf(5, 10, 60, 120)
        now += 1000
        updater.updateAll()

        assertEquals(listOf("direct\nproxy", "direct\nproxy"), requests)
        assertEquals(60L, direct.rx)
        assertEquals(110L, proxy.tx)
        assertEquals(100L, chained.tx)
        assertEquals(60L, alternate.txRate)
        assertEquals(120L, alternate.rx)
    }
}
