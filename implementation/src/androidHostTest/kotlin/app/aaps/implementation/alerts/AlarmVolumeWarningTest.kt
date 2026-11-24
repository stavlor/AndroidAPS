package app.aaps.implementation.alerts

import app.aaps.core.interfaces.alerts.AlarmVolumeCheck
import app.aaps.core.interfaces.alerts.AlarmVolumeReading
import app.aaps.core.interfaces.alerts.CgmAlarmType
import app.aaps.core.interfaces.configuration.Config
import app.aaps.core.interfaces.notifications.NotificationId
import app.aaps.core.interfaces.notifications.NotificationManager
import app.aaps.core.interfaces.plugin.ActivePlugin
import app.aaps.core.interfaces.profile.ProfileUtil
import app.aaps.core.interfaces.source.BgSource
import app.aaps.core.interfaces.source.CgmSensorAlertProvider
import app.aaps.core.keys.BooleanKey
import app.aaps.core.keys.interfaces.AppPlatform
import app.aaps.core.keys.interfaces.TextRef
import app.aaps.core.ui.CoreUiStrings
import app.aaps.implementation.alerts.cgm.CgmAlarmKeys
import app.aaps.implementation.maintenance.migration.FileKeyValueStore
import app.aaps.implementation.sharedPreferences.PreferencesImpl
import app.aaps.shared.tests.TestBase
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mock
import org.mockito.Mockito.mockingDetails
import org.mockito.invocation.Invocation
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/**
 * [AlarmVolumeWarning] with real preferences (in memory), so the "does any alarm have a sound" rule
 * reads the same alarm settings as the alarms themselves.
 */
class AlarmVolumeWarningTest : TestBase() {

    @Mock lateinit var alarmVolumeCheck: AlarmVolumeCheck
    @Mock lateinit var activePlugin: ActivePlugin
    @Mock lateinit var notificationManager: NotificationManager
    @Mock lateinit var profileUtil: ProfileUtil
    @Mock lateinit var plainSource: BgSource

    private lateinit var preferences: PreferencesImpl
    private lateinit var sut: AlarmVolumeWarning

    private var reading: AlarmVolumeReading? = LOUD

    @BeforeEach
    fun setup() {
        val config = mock<Config>()
        whenever(config.APS).thenReturn(true)
        whenever(config.platform).thenReturn(AppPlatform.Android)
        preferences = PreferencesImpl(FileKeyValueStore(), { profileUtil }, { mock() }, { mock() }, mock(), config, mock())
        whenever(activePlugin.activeBgSource).thenReturn(plainSource)
        whenever(alarmVolumeCheck.read()).thenAnswer { reading }
        // Urgent low always has a sound when it is on.
        preferences.put(BooleanKey.AlertUrgentLow, true)
        sut = AlarmVolumeWarning(alarmVolumeCheck, preferences, activePlugin, notificationManager, aapsLogger)
    }

    @Test
    fun `a loud enough volume posts nothing`() {
        sut.check()

        assertThat(posts()).isEmpty()
    }

    @Test
    fun `a low volume posts the warning with its percent`() {
        reading = AlarmVolumeReading(volume = 0.2f, silentMode = false)

        sut.check()

        assertThat(posts()).hasSize(1)
        assertThat(posts().single().arguments[1]).isEqualTo(TextRef.Named("coreUi", "alarm_volume_low", listOf(20)))
    }

    /** Checked every few minutes: a user who closed the notification must not get it back each time. */
    @Test
    fun `the same problem is posted only once`() {
        reading = AlarmVolumeReading(volume = 0.2f, silentMode = false)

        sut.check()
        reading = AlarmVolumeReading(volume = 0.1f, silentMode = false)
        sut.check()

        assertThat(posts()).hasSize(1)
    }

    @Test
    fun `a new problem posts again`() {
        reading = AlarmVolumeReading(volume = 0.2f, silentMode = false)
        sut.check()

        reading = AlarmVolumeReading(volume = 0f, silentMode = false)
        sut.check()

        assertThat(posts()).hasSize(2)
        assertThat(posts().last().arguments[1]).isEqualTo(CoreUiStrings.alarm_volume_muted)
    }

    @Test
    fun `the same problem posts again after it was fixed in between`() {
        reading = AlarmVolumeReading(volume = 0.2f, silentMode = false)
        sut.check()
        reading = LOUD
        sut.check()
        reading = AlarmVolumeReading(volume = 0.2f, silentMode = false)
        sut.check()

        assertThat(posts()).hasSize(2)
    }

    /** The notification removes itself through its validity check once the volume is turned up. */
    @Test
    fun `the warning goes away when the volume is fixed`() {
        reading = AlarmVolumeReading(volume = 0f, silentMode = true)
        sut.check()
        val stillValid = validityCheckOf(posts().single())

        assertThat(stillValid()).isTrue()
        reading = LOUD
        assertThat(stillValid()).isFalse()
    }

    @Test
    fun `no warning while no CGM alarm would make a sound`() {
        CgmAlarmType.entries.forEach { preferences.put(CgmAlarmKeys.of(it).enabled, false) }
        reading = AlarmVolumeReading(volume = 0f, silentMode = false)

        sut.check()

        assertThat(posts()).isEmpty()
    }

    /**
     * Sensor failed and sensor ended are on with a sound by default, but they only go off for a source
     * that reports its sensor state. For any other source they must not cause a warning.
     */
    @Test
    fun `the sensor alarms count only for a source that reports its sensor state`() {
        preferences.put(BooleanKey.AlertUrgentLow, false)
        reading = AlarmVolumeReading(volume = 0f, silentMode = false)

        sut.check()
        assertThat(posts()).isEmpty()

        whenever(activePlugin.activeBgSource).thenReturn(mock<BgSource>(extraInterfaces = arrayOf(CgmSensorAlertProvider::class)))
        sut.check()
        assertThat(posts()).hasSize(1)
    }

    /** Desktop cannot read the volume. It must say nothing rather than guess. */
    @Test
    fun `no reading posts nothing`() {
        reading = null

        sut.check()

        assertThat(posts()).isEmpty()
    }

    private fun posts(): List<Invocation> =
        mockingDetails(notificationManager).invocations.filter { it.method.name == "post" && it.arguments[0] == NotificationId.ALARM_VOLUME_LOW }

    @Suppress("UNCHECKED_CAST")
    private fun validityCheckOf(post: Invocation): () -> Boolean = post.arguments.last() as () -> Boolean

    private companion object {

        val LOUD = AlarmVolumeReading(volume = 0.8f, silentMode = false)
    }
}
