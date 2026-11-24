package app.aaps.implementation.alerts

import app.aaps.core.interfaces.alerts.AlarmVolumeCheck
import app.aaps.core.interfaces.alerts.AlarmVolumeState
import app.aaps.core.interfaces.alerts.CgmAlarmType
import app.aaps.core.interfaces.logging.AAPSLogger
import app.aaps.core.interfaces.logging.LTag
import app.aaps.core.interfaces.notifications.NotificationId
import app.aaps.core.interfaces.notifications.NotificationManager
import app.aaps.core.interfaces.plugin.ActivePlugin
import app.aaps.core.interfaces.source.CgmSensorAlertProvider
import app.aaps.core.keys.interfaces.Preferences
import app.aaps.core.ui.alerts.warning
import app.aaps.implementation.alerts.cgm.CgmAlarmKeys
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Tells the user when the CGM alarms would be quiet or silent because of a phone setting: the volume
 * they play at is low or off, or the phone is on silent and the alarms follow it ([AlarmVolumeState]).
 *
 * Checked by `PeriodicMaintenance` every few minutes, so the user is told in the evening, before the
 * night, and not only when an alarm goes off.
 *
 * - Only while at least one CGM alarm that can go off has a sound. With no sound there is nothing to
 *   hear. The sensor alarms count only when the active BG source reports its sensor state
 *   ([CgmSensorAlertProvider]), because for any other source they never go off.
 * - Posted once per problem. A user who closes the notification is not asked again every few
 *   minutes; only a new problem (for example from low volume to off) posts it again.
 * - It removes itself once the problem is fixed.
 */
@SingleIn(AppScope::class)
@Inject
class AlarmVolumeWarning(
    private val alarmVolumeCheck: AlarmVolumeCheck,
    private val preferences: Preferences,
    private val activePlugin: ActivePlugin,
    private val notificationManager: NotificationManager,
    private val aapsLogger: AAPSLogger
) {

    /** The kind of problem the last notification was posted for. Null when there was none since. */
    private var warnedFor: AlarmVolumeState? = null

    fun check() {
        val state = currentState()
        val text = state.warning
        if (text == null) {
            warnedFor = null
            return
        }
        if (warnedFor?.let { it::class == state::class } == true) return
        warnedFor = state
        aapsLogger.debug(LTag.CORE, "Alarm volume warning: $state")
        notificationManager.post(NotificationId.ALARM_VOLUME_LOW, text, validityCheck = { currentState().isProblem })
    }

    /** The alarm volume state, or [AlarmVolumeState.Ok] while no CGM alarm would make a sound anyway. */
    internal fun currentState(): AlarmVolumeState =
        if (hasAlarmWithSound()) AlarmVolumeState.of(alarmVolumeCheck.read()) else AlarmVolumeState.Ok

    private fun hasAlarmWithSound(): Boolean {
        val sensorAlarmsCanGoOff = activePlugin.activeBgSource is CgmSensorAlertProvider
        return CgmAlarmType.entries
            .filter { it.isGlucose || sensorAlarmsCanGoOff }
            .any { type -> CgmAlarmKeys.settings(preferences, type).let { it.enabled && it.sound != null } }
    }
}
