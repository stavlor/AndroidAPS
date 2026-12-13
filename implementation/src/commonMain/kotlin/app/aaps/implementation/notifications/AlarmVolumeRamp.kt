package app.aaps.implementation.notifications

import kotlin.math.pow

/**
 * The volume curve of an AAPS alarm when "Gradually increase notification volume" is on.
 * The Android and the iOS player both use it.
 *
 * The alarm starts at [START_VOLUME], so the user hears it immediately. Then the volume goes up
 * once a second in equal steps in decibels, and it is full after [STEPS] steps (30 s). Equal
 * steps in decibels sound like an even rise to the ear.
 *
 * Upstream (#5705) also starts at 25 %, but it is full only after two minutes and stays under
 * 30 % for the first minute. This fork keeps the 30 s ramp, because many alarms were
 * acknowledged or replaced before they were loud.
 *
 * Kept apart from the players so that a test can check it without an audio device.
 */
internal class AlarmVolumeRamp {

    /** 0 after [start], then 1..[STEPS] after each [next]. */
    var level: Int = 0
        private set

    /** Goes back to the start. Returns the volume for the start of the sound. Call [next] after [FIRST_STEP_MS]. */
    fun start(): Float {
        level = 0
        return START_VOLUME
    }

    /** Goes one step up. Returns the volume of that step, in [START_VOLUME]..1f. */
    fun next(): Float {
        if (level < STEPS) level++
        return volumeAt(level)
    }

    /** True while there are more steps. When it is false, the alarm is at full volume. */
    fun hasMore(): Boolean = level < STEPS

    /** The time before the next step, in milliseconds. */
    fun delayMillis(): Long = STEP_MS

    companion object {

        /** A quarter of the full volume, the same start as upstream. */
        const val START_VOLUME = 0.25f

        const val STEPS = 30
        const val STEP_MS = 1_000L

        /** The time that the sound stays at [START_VOLUME] before the first step. */
        const val FIRST_STEP_MS = STEP_MS

        /** The volume at [step]: [START_VOLUME] at 0, full at [STEPS], equal steps in dB between. */
        fun volumeAt(step: Int): Float {
            val share = step.coerceIn(0, STEPS).toDouble() / STEPS
            return (START_VOLUME * (1.0 / START_VOLUME).pow(share)).toFloat().coerceAtMost(1f)
        }
    }
}
