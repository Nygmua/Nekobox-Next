package io.nekohasekai.sagernet.ui

import io.nekohasekai.sagernet.TunImplementation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerSaverStateTest {

    @Test
    fun countsActiveSwitchesAndMasterState() {
        val allOn = PowerSaverSnapshot(true, true, true, true)
        assertEquals(4, allOn.activeCount)
        assertTrue(allOn.isAllEnabled)
        assertTrue(allOn.isAnyEnabled)

        val partial = PowerSaverSnapshot(true, false, true, false)
        assertEquals(2, partial.activeCount)
        assertFalse(partial.isAllEnabled)
        assertTrue(partial.isAnyEnabled)

        val allOff = PowerSaverSnapshot(false, false, false, false)
        assertEquals(0, allOff.activeCount)
        assertFalse(allOff.isAllEnabled)
        assertFalse(allOff.isAnyEnabled)
    }

    @Test
    fun mapsTunImplementationCleanlyBetweenKernelAndGvisor() {
        assertTrue(PowerSaverSnapshot.isKernelTun(TunImplementation.MIXED))
        assertTrue(PowerSaverSnapshot.isKernelTun(TunImplementation.SYSTEM))
        assertFalse(PowerSaverSnapshot.isKernelTun(TunImplementation.GVISOR))

        assertEquals(
            TunImplementation.MIXED,
            PowerSaverSnapshot.tunForToggle(enabled = true, currentImplementation = TunImplementation.GVISOR)
        )
        assertEquals(
            TunImplementation.SYSTEM,
            PowerSaverSnapshot.tunForToggle(enabled = true, currentImplementation = TunImplementation.SYSTEM)
        )
        assertEquals(
            TunImplementation.GVISOR,
            PowerSaverSnapshot.tunForToggle(enabled = false, currentImplementation = TunImplementation.MIXED)
        )
    }
}
