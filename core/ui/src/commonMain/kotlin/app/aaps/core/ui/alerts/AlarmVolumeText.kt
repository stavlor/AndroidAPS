package app.aaps.core.ui.alerts

import app.aaps.core.interfaces.alerts.AlarmVolumeState
import app.aaps.core.keys.interfaces.TextRef
import app.aaps.core.keys.interfaces.TextRef.Companion.withArgs
import app.aaps.core.ui.CoreUiStrings

/**
 * The warning for an alarm volume problem, or null when there is none. The same text is used for the
 * notification and in the CGM alarm settings, so the user reads one message in both places.
 */
val AlarmVolumeState.warning: TextRef?
    get() = when (this) {
        is AlarmVolumeState.Low        -> CoreUiStrings.alarm_volume_low.withArgs(percent)
        AlarmVolumeState.Muted         -> CoreUiStrings.alarm_volume_muted
        AlarmVolumeState.SilentMode    -> CoreUiStrings.alarm_volume_silent_mode
        AlarmVolumeState.Ok            -> null
    }
