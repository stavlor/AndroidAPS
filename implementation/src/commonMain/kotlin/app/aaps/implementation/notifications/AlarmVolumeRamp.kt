package app.aaps.implementation.notifications

import kotlin.math.pow

/**
 * The volume curve an AAPS alarm ramps along when "Gradually increase notification volume" is on.
 * One copy for every platform: the Android and the iOS player both use it.
 *
 * The alarm starts at [START_VOLUME], so it is heard from the first second, and rises once a
 * second in equal steps in decibels to full volume after [STEPS] steps (30 s). Equal steps in
 * decibels sound like an even rise to the ear.
 *
 * The old curve started from silence and was logarithmic in the wrong direction: the volume stayed
 * under 3 % for about 50 s and reached full only after about 2 minutes. Many alarms were acknowledged
 * or replaced before they were ever loud, so the alarms seemed quiet.
 *
 * Kept apart from the players so it can be tested without an audio device.
 */
internal class AlarmVolumeRamp {

    /** 0 after [start]; then 1..[STEPS] as [next] is called. */
    var level: Int = 0
        private set

    fun start() {
        level = 0
    }

    /** Advances one step and returns the volume for it, in [START_VOLUME]..1f. */
    fun next(): Float {
        if (level < STEPS) level++
        return volumeAt(level)
    }

    /** True while there are steps left; once false the alarm is at full volume. */
    fun hasMore(): Boolean = level < STEPS

    /** Milliseconds to wait before the next step. */
    fun delayMillis(): Long = STEP_MS

    companion object {

        /** The volume the alarm starts at, before the first step. About -10 dB. */
        const val START_VOLUME = 0.3f

        const val STEPS = 30
        const val STEP_MS = 1_000L

        /** The volume at [step]: [START_VOLUME] at 0, full at [STEPS], equal steps in dB between. */
        fun volumeAt(step: Int): Float {
            val share = step.coerceIn(0, STEPS).toDouble() / STEPS
            return (START_VOLUME * (1.0 / START_VOLUME).pow(share)).toFloat().coerceAtMost(1f)
        }
    }
}
