package io.nekohasekai.sagernet.bg

import io.nekohasekai.sagernet.bg.proto.shouldPollTraffic
import org.junit.Assert.assertEquals
import org.junit.Test

class PowerSettingsTest {
    @Test
    fun trafficPollingPausesOnlyWhenEnabledAndHidden() {
        for (pause in listOf(false, true)) {
            assertEquals(!pause, shouldPollTraffic(pause, screenOn = false, hasForeground = false))
            assertEquals(true, shouldPollTraffic(pause, screenOn = true, hasForeground = false))
            assertEquals(true, shouldPollTraffic(pause, screenOn = false, hasForeground = true))
        }
    }

    @Test
    fun dozeSleepAndWakeResetAreIndependent() {
        for (sleep in listOf(false, true)) for (reset in listOf(false, true)) {
            val calls = mutableListOf<String>()
            val policy = DozeCorePolicy()
            for (idle in listOf(true, false)) {
                policy.update(idle, sleep, reset,
                    setSleeping = { calls.add(if (it) "sleep" else "wake") },
                    resetConnections = { calls.add("reset") },
                )
            }
            val expected = if (sleep) mutableListOf("sleep", "wake") else mutableListOf()
            if (reset) expected.add("reset")
            assertEquals(expected, calls)
        }
    }

    @Test
    fun disablingDozeSleepCompletesTheActiveSleepCycle() {
        val policy = DozeCorePolicy()
        val states = mutableListOf<Boolean>()
        fun update(idle: Boolean, enabled: Boolean) {
            policy.update(idle, enabled, false, { states.add(it) }, {})
        }
        update(true, true)
        update(false, false)
        update(true, false)
        update(false, false)
        assertEquals(listOf(true, false), states)
    }
}
