package app.aaps.implementation.notifications

import kotlin.math.ln
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins the alarm volume curve.
 *
 * The numbers matter more than they look. This is the ramp on a glucose alarm: too slow and a
 * sleeping user is not woken, too fast and every alarm starts at full volume. It runs on every
 * platform, because Android and iOS share this one curve.
 */
class AlarmVolumeRampTest {

    /** An alarm must be heard from the start, but not at full volume. */
    @Test
    fun `it starts audible but not at full volume`() {
        assertEquals(AlarmVolumeRamp.START_VOLUME, AlarmVolumeRamp.volumeAt(0), absoluteTolerance = 0.001f)
        assertTrue(AlarmVolumeRamp.START_VOLUME >= 0.2f, "the start should be clearly audible")
        assertTrue(AlarmVolumeRamp.START_VOLUME <= 0.5f, "the start should not be full volume")
    }

    @Test
    fun `volume only ever rises`() {
        val ramp = AlarmVolumeRamp()
        ramp.start()
        var previous = AlarmVolumeRamp.START_VOLUME

        while (ramp.hasMore()) {
            val next = ramp.next()
            assertTrue(next > previous, "volume did not rise from $previous to $next at level ${ramp.level}")
            previous = next
        }
    }

    /** The point of the ramp is that it arrives at full volume, not near it. */
    @Test
    fun `it reaches full volume by the last step`() {
        val ramp = AlarmVolumeRamp()
        ramp.start()
        var last = 0f
        while (ramp.hasMore()) last = ramp.next()

        assertFalse(ramp.hasMore())
        assertEquals(1f, last, absoluteTolerance = 0.001f)
    }

    /** The old curve took about 2 minutes. A missed low must be loud well within a minute. */
    @Test
    fun `it reaches full volume within 30 seconds`() {
        val ramp = AlarmVolumeRamp()
        ramp.start()
        var elapsedMs = 0L
        while (ramp.hasMore()) {
            elapsedMs += ramp.delayMillis()
            ramp.next()
        }

        assertTrue(elapsedMs <= 30_000L, "full volume only after $elapsedMs ms")
    }

    /** Equal steps in decibels sound even to the ear: no long quiet stretch and no jump at the end. */
    @Test
    fun `every step is the same size in decibels`() {
        val ramp = AlarmVolumeRamp()
        ramp.start()
        var previous = AlarmVolumeRamp.START_VOLUME
        val steps = mutableListOf<Double>()
        while (ramp.hasMore()) {
            val next = ramp.next()
            steps.add(ln(next.toDouble() / previous))
            previous = next
        }

        val first = steps.first()
        steps.forEach { assertEquals(first, it, absoluteTolerance = 0.001) }
    }

    /** Calling next() after the end keeps full volume instead of running past it. */
    @Test
    fun `it stays at full volume after the last step`() {
        val ramp = AlarmVolumeRamp()
        ramp.start()
        repeat(AlarmVolumeRamp.STEPS + 5) { ramp.next() }

        assertEquals(AlarmVolumeRamp.STEPS, ramp.level)
        assertEquals(1f, ramp.next(), absoluteTolerance = 0.001f)
    }
}
