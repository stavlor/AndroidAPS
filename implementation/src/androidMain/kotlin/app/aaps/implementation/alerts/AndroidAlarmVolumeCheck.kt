package app.aaps.implementation.alerts

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import app.aaps.core.interfaces.alerts.AlarmVolumeCheck
import app.aaps.core.interfaces.alerts.AlarmVolumeReading
import app.aaps.core.interfaces.logging.AAPSLogger
import app.aaps.core.interfaces.logging.LTag
import app.aaps.core.keys.BooleanKey
import app.aaps.core.keys.interfaces.Preferences
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Reads the stream that `AlarmSoundPlayerImpl` plays the alarms on: the alarm stream when "Override
 * Do Not Disturb mode" is on, the notification stream when it is off. Keep the two choices the same,
 * or the check reads a stream the alarms do not use.
 */
@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
class AndroidAlarmVolumeCheck(
    private val context: Context,
    private val preferences: Preferences,
    private val aapsLogger: AAPSLogger
) : AlarmVolumeCheck {

    override fun read(): AlarmVolumeReading? {
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return null
        val overrideDnd = preferences.get(BooleanKey.AlertOverrideDoNotDisturb)
        val stream = if (overrideDnd) AudioManager.STREAM_ALARM else AudioManager.STREAM_NOTIFICATION
        val max = audioManager.getStreamMaxVolume(stream)
        if (max <= 0) return null
        val volume = audioManager.getStreamVolume(stream).toFloat() / max
        // The notification stream is turned off by silent and vibrate mode. The alarm stream is not.
        val silentMode = !overrideDnd && audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL
        return AlarmVolumeReading(volume, silentMode)
    }

    override val canOpenSoundSettings: Boolean = true

    override fun openSoundSettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            aapsLogger.error(LTag.CORE, "No sound settings screen on this phone", e)
        }
    }
}
