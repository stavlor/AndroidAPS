package app.aaps.core.interfaces.alerts

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AlarmVolumeStateTest {

    /** A platform that cannot read the volume must not warn: no warning is better than a wrong one. */
    @Test
    fun `no reading is no problem`() {
        assertEquals(AlarmVolumeState.Ok, AlarmVolumeState.of(null))
        assertFalse(AlarmVolumeState.of(null).isProblem)
    }

    @Test
    fun `a loud enough volume is no problem`() {
        assertEquals(AlarmVolumeState.Ok, AlarmVolumeState.of(AlarmVolumeReading(volume = 0.3f, silentMode = false)))
        assertEquals(AlarmVolumeState.Ok, AlarmVolumeState.of(AlarmVolumeReading(volume = 1f, silentMode = false)))
    }

    @Test
    fun `a volume under the limit is low, with its percent`() {
        val state = AlarmVolumeState.of(AlarmVolumeReading(volume = 0.2f, silentMode = false))

        assertEquals(AlarmVolumeState.Low(20), state)
        assertTrue(state.isProblem)
    }

    /** A volume just above 0 must not be shown as "0 %", which reads as off. */
    @Test
    fun `a very low volume is shown as at least 1 percent`() {
        assertEquals(AlarmVolumeState.Low(1), AlarmVolumeState.of(AlarmVolumeReading(volume = 0.001f, silentMode = false)))
    }

    @Test
    fun `a volume of 0 is muted`() {
        assertEquals(AlarmVolumeState.Muted, AlarmVolumeState.of(AlarmVolumeReading(volume = 0f, silentMode = false)))
    }

    /** In silent mode the volume does not matter: the alarms make no sound at all. */
    @Test
    fun `silent mode wins over the volume`() {
        assertEquals(AlarmVolumeState.SilentMode, AlarmVolumeState.of(AlarmVolumeReading(volume = 1f, silentMode = true)))
        assertEquals(AlarmVolumeState.SilentMode, AlarmVolumeState.of(AlarmVolumeReading(volume = 0f, silentMode = true)))
    }
}
