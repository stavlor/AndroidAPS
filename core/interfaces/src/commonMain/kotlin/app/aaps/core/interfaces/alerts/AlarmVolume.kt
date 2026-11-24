package app.aaps.core.interfaces.alerts

import kotlin.math.roundToInt

/**
 * The phone setting that decides how loud an AAPS alarm can be.
 *
 * The alarm player can make an alarm quieter than the phone volume, never louder. So when this
 * volume is low, every AAPS alarm is quiet, whatever the alarm settings say.
 *
 * @param volume the volume of the sound stream the alarms play on, as a share of its maximum (0f..1f).
 *   On Android this is the alarm stream when "Override Do Not Disturb mode" is on, and the
 *   notification stream when it is off - the same choice the alarm player makes.
 * @param silentMode true when the phone is on silent or vibrate and the alarms follow that setting,
 *   so they make no sound at all.
 */
data class AlarmVolumeReading(val volume: Float, val silentMode: Boolean)

/** What an [AlarmVolumeReading] means for the user. See [of]. */
sealed interface AlarmVolumeState {

    /** Loud enough, or the platform cannot tell. Nothing to warn about. */
    data object Ok : AlarmVolumeState

    /** Under [LOW_VOLUME]. [percent] is the volume in % of the maximum. */
    data class Low(val percent: Int) : AlarmVolumeState

    /** The volume is at 0. */
    data object Muted : AlarmVolumeState

    /** Silent or vibrate mode, and the alarms follow it. */
    data object SilentMode : AlarmVolumeState

    val isProblem: Boolean get() = this != Ok

    companion object {

        /** Under this share of the maximum, the alarm volume counts as low. */
        const val LOW_VOLUME = 0.3f

        /**
         * Silent mode first: then the volume does not matter. A reading of null means the platform
         * cannot tell, and that is [Ok], because no warning is better than a wrong one.
         */
        fun of(reading: AlarmVolumeReading?): AlarmVolumeState = when {
            reading == null              -> Ok
            reading.silentMode           -> SilentMode
            reading.volume <= 0f         -> Muted
            reading.volume < LOW_VOLUME  -> Low((reading.volume * 100).roundToInt().coerceAtLeast(1))
            else                         -> Ok
        }
    }
}

/**
 * Reads the phone volume that AAPS alarms play at, so the user can be told when the alarms would be
 * quiet or silent.
 *
 * Do Not Disturb is not part of it. With "Override Do Not Disturb mode" off, the user chose that Do
 * Not Disturb keeps the alarms quiet, often every night, and a warning about it would only nag.
 */
interface AlarmVolumeCheck {

    /** The current reading, or null where the platform cannot read the volume (desktop). */
    fun read(): AlarmVolumeReading?

    /**
     * True where [openSoundSettings] can open the phone's sound settings. False on iOS (an app can
     * open only its own settings page) and on desktop. Then the button is not shown at all.
     */
    val canOpenSoundSettings: Boolean

    /** Opens the phone's sound settings. Does nothing where [canOpenSoundSettings] is false. */
    fun openSoundSettings()
}
