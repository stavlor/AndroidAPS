package app.aaps.implementation.alerts

import app.aaps.core.interfaces.alerts.AlarmVolumeCheck
import app.aaps.core.interfaces.alerts.AlarmVolumeReading
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Desktop alarms are a single system beep, and Java has no way to read the system volume. So there is
 * nothing to read and no warning is shown - visibly absent, not a check that always says "fine".
 */
@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
class DesktopAlarmVolumeCheck : AlarmVolumeCheck {

    override fun read(): AlarmVolumeReading? = null

    override val canOpenSoundSettings: Boolean = false

    override fun openSoundSettings() = Unit
}
