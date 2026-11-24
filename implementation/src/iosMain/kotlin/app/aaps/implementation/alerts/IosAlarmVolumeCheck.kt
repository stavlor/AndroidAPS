package app.aaps.implementation.alerts

import app.aaps.core.interfaces.alerts.AlarmVolumeCheck
import app.aaps.core.interfaces.alerts.AlarmVolumeReading
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import platform.AVFAudio.AVAudioSession

/**
 * The output volume is the volume `IosAlarmSoundPlayer` plays at. The Ring/Silent switch cannot be
 * read on iOS (see `AlarmSoundPlayer`), so silent mode is never reported here.
 */
@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
class IosAlarmVolumeCheck : AlarmVolumeCheck {

    override fun read(): AlarmVolumeReading =
        AlarmVolumeReading(volume = AVAudioSession.sharedInstance().outputVolume, silentMode = false)

    // An iPhone app can open only its own settings page, not the sound settings.
    override val canOpenSoundSettings: Boolean = false

    override fun openSoundSettings() = Unit
}
