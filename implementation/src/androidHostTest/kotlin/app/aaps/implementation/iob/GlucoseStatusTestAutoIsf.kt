package app.aaps.implementation.iob

import app.aaps.core.data.iob.InMemoryGlucoseValue
import app.aaps.core.data.model.GV
import app.aaps.core.data.model.SourceSensor
import app.aaps.core.data.model.TrendArrow
import app.aaps.core.data.time.T
import app.aaps.core.interfaces.aps.AutosensDataStore
import app.aaps.core.interfaces.aps.GlucoseStatusAutoIsf
import app.aaps.core.keys.IntKey
import app.aaps.plugins.aps.openAPS.DeltaCalculator
import app.aaps.plugins.aps.openAPSAutoISF.GlucoseStatusCalculatorAutoIsf
import app.aaps.plugins.aps.openAPSAutoISF.extensions.asRounded
import app.aaps.plugins.aps.openAPSAutoISF.extensions.log
import app.aaps.shared.tests.TestBaseWithProfile
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mock
import org.mockito.kotlin.whenever

/**
 * Created by mike on 26.03.2018.
 */
class GlucoseStatusTestAutoIsf : TestBaseWithProfile() {

    @Mock lateinit var autosensDataStore: AutosensDataStore

    @BeforeEach
    fun prepare() {
        whenever(dateUtil.now()).thenReturn(1514766900000L + T.mins(1).msecs())
        whenever(iobCobCalculator.ads).thenReturn(autosensDataStore)
        whenever(autosensDataStore.getBgReadingsDataTableCopy()).thenReturn(generateDummyLibreData())
        // shortest parabola for a 1 minute CGM at its default, as in the original AutoISF
        whenever(preferences.get(IntKey.ApsAutoIsfParabolaMinMinutes)).thenReturn(10)
    }

    @Test fun toStringShouldBeOverloaded() {
        val glucoseStatus = GlucoseStatusAutoIsf(glucose = 0.0, noise = 0.0, delta = 0.0, shortAvgDelta = 0.0, longAvgDelta = 0.0, date = 0)
        assertThat(glucoseStatus.log(decimalFormatter)).contains("Delta")
    }

    @Test fun roundTest() {
        val glucoseStatus = GlucoseStatusAutoIsf(glucose = 100.11111, noise = 0.0, delta = 0.0, shortAvgDelta = 0.0, longAvgDelta = 0.0, date = 0)
        assertThat(glucoseStatus.asRounded().glucose).isWithin(0.0001).of(100.1)
    }

    @Test fun calculateValidGlucoseStatusAutoIsf() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateValidBgData())
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(false)!!
        assertThat(glucoseStatus.glucose).isWithin(0.001).of(214.0)
        assertThat(glucoseStatus.delta).isWithin(0.001).of(-2.0)
        assertThat(glucoseStatus.shortAvgDelta).isWithin(0.001).of(-2.5) // -2 -2.5 -3 deltas are relative to current value
        assertThat(glucoseStatus.longAvgDelta).isWithin(0.001).of(-2.0) // -2 -2 -2 -2
        assertThat(glucoseStatus.date).isEqualTo(1514766900000L) // latest date

        assertThat(glucoseStatus.duraISFminutes).isEqualTo(35.0) // plateau size records in minutes
        assertThat(glucoseStatus.duraISFaverage).isWithin(0.1).of(221.5) // average during above time window
        assertThat(glucoseStatus.parabolaMinutes).isWithin(0.1).of(35.0) // parabola size records in minutes
        assertThat(glucoseStatus.deltaPl).isWithin(0.1).of(-2.56) // last delta
        assertThat(glucoseStatus.deltaPn).isWithin(0.1).of(-2.77) // next delta
        assertThat(glucoseStatus.bgAcceleration).isWithin(0.01).of(-0.21) // glucose acceleration
        assertThat(glucoseStatus.a0).isWithin(0.1).of(214.0) //
        assertThat(glucoseStatus.a1).isWithin(0.0001).of(-2.6786) //
        assertThat(glucoseStatus.a2).isWithin(0.0001).of(-0.10714285714285714) //
        assertThat(glucoseStatus.corrSqu).isWithin(0.001).of(0.9642857142857144) // parabola fit quality
    }

    @Test fun oneRecordShouldProduceZeroDeltas() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateOneCurrentRecordBgData())
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(false)!!
        assertThat(glucoseStatus.glucose).isWithin(0.001).of(214.0)
        assertThat(glucoseStatus.delta).isWithin(0.001).of(0.0)
        assertThat(glucoseStatus.shortAvgDelta).isWithin(0.001).of(0.0) // -2 -2.5 -3 deltas are relative to current value
        assertThat(glucoseStatus.longAvgDelta).isWithin(0.001).of(0.0) // -2 -2 -2 -2
        assertThat(glucoseStatus.date).isEqualTo(1514766900000L) // latest date

        assertThat(glucoseStatus.duraISFminutes).isEqualTo(0.0) // size records in minutes
        assertThat(glucoseStatus.duraISFaverage).isWithin(0.01).of(214.0) // last value
        assertThat(glucoseStatus.parabolaMinutes).isWithin(0.001).of(0.0) // size records in minutes
        assertThat(glucoseStatus.bgAcceleration).isWithin(0.001).of(0.0) //
        assertThat(glucoseStatus.a0).isWithin(0.001).of(214.0) // last value
        assertThat(glucoseStatus.corrSqu).isWithin(0.001).of(0.0) //
    }

    @Test fun insufficientDataShouldReturnNull() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateInsufficientBgData())
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(false)
        assertThat(glucoseStatus).isNull()
    }

    @Test fun oldDataShouldReturnNull() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateOldBgData())
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(false)
        assertThat(glucoseStatus).isNull()
    }

    @Test fun returnOldDataIfAllowed() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateOldBgData())
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(true)
        assertThat(glucoseStatus).isNotNull()
    }

    // #3688 / #5148: a fast but off-phase source leaves most 5 minute buckets interpolated, which
    // filledGap flags - and this calculator refuses those for the fit. The grid below is entirely
    // filledGap, so the old bucketed-only path gives zero. A trusted fast raw stream is used instead.
    @Test fun aThreeMinuteTrustedNonLibreSourceUsesTheRawStreamNotTheStarvedGrid() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateFullyGapFlaggedBgData())
        whenever(autosensDataStore.getBgReadingsDataTableCopy()).thenReturn(generateThreeMinuteRawStream())
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(false)!!
        assertThat(glucoseStatus.duraISFminutes).isGreaterThan(0.0)
        assertThat(glucoseStatus.parabolaMinutes).isGreaterThan(0.0)
        assertThat(glucoseStatus.corrSqu).isGreaterThan(0.0)
        assertThat(glucoseStatus.bgAcceleration).isNotEqualTo(0.0)
    }

    // Fast is not enough: an untrusted source stays on the starved grid, same as before.
    @Test fun aThreeMinuteUntrustedSourceStaysOnTheStarvedGrid() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateFullyGapFlaggedBgData())
        whenever(autosensDataStore.getBgReadingsDataTableCopy()).thenReturn(generateThreeMinuteRawStream(sourceSensor = SourceSensor.UNKNOWN))
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(false)!!
        assertThat(glucoseStatus.duraISFminutes).isEqualTo(0.0)
        assertThat(glucoseStatus.parabolaMinutes).isEqualTo(0.0)
        assertThat(glucoseStatus.bgAcceleration).isEqualTo(0.0)
    }

    // A trusted source that has recently been slower than ~4 minutes must not switch to the raw path.
    @Test fun aSlowTrustedSourceStaysOnTheBucketedGridEvenWithRawReadingsPresent() {
        whenever(autosensDataStore.getBucketedDataTableCopy()).thenReturn(generateValidBgData())
        whenever(autosensDataStore.getBgReadingsDataTableCopy()).thenReturn(
            listOf(
                GV(id = 0, timestamp = 1514766900000, raw = 0.0, value = 214.0, trendArrow = TrendArrow.FLAT, noise = 0.0, sourceSensor = SourceSensor.DEXCOM_G6),
                GV(id = 0, timestamp = 1514766900000 - T.mins(6).msecs(), raw = 0.0, value = 226.0, trendArrow = TrendArrow.FLAT, noise = 0.0, sourceSensor = SourceSensor.DEXCOM_G6),
                GV(id = 0, timestamp = 1514766900000 - T.mins(12).msecs(), raw = 0.0, value = 228.0, trendArrow = TrendArrow.FLAT, noise = 0.0, sourceSensor = SourceSensor.DEXCOM_G6),
            )
        )
        val glucoseStatus = GlucoseStatusCalculatorAutoIsf(aapsLogger, iobCobCalculator, dateUtil, deltaCalculator, preferences).getGlucoseStatusData(false)!!
        assertThat(glucoseStatus.bgAcceleration).isWithin(0.01).of(-0.21)
        assertThat(glucoseStatus.duraISFminutes).isEqualTo(35.0)
    }

    private fun generateValidBgData(): MutableList<InMemoryGlucoseValue> {
        val list: MutableList<InMemoryGlucoseValue> = ArrayList()
        list.add(InMemoryGlucoseValue(value = 214.0, timestamp = 1514766900000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        list.add(InMemoryGlucoseValue(value = 216.0, timestamp = 1514766600000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        list.add(InMemoryGlucoseValue(value = 219.0, timestamp = 1514766300000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        list.add(InMemoryGlucoseValue(value = 223.0, timestamp = 1514766000000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        list.add(InMemoryGlucoseValue(value = 222.0, timestamp = 1514765700000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        list.add(InMemoryGlucoseValue(value = 224.0, timestamp = 1514765400000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        list.add(InMemoryGlucoseValue(value = 226.0, timestamp = 1514765100000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        list.add(InMemoryGlucoseValue(value = 228.0, timestamp = 1514764800000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        return list
    }

    private fun generateInsufficientBgData(): MutableList<InMemoryGlucoseValue> {
        return ArrayList()
    }

    private fun generateOldBgData(): MutableList<InMemoryGlucoseValue> {
        val list: MutableList<InMemoryGlucoseValue> = ArrayList()
        list.add(InMemoryGlucoseValue(value = 228.0, timestamp = 1514764800000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        return list
    }

    private fun generateOneCurrentRecordBgData(): MutableList<InMemoryGlucoseValue> {
        val list: MutableList<InMemoryGlucoseValue> = ArrayList()
        list.add(InMemoryGlucoseValue(value = 214.0, timestamp = 1514766900000, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        return list
    }

    private fun generateDummyLibreData(): MutableList<GV> {
        val origData: MutableList<GV> = ArrayList()
        origData.add(GV(timestamp = 1514766900000, value = 214.0, raw = 0.0, noise = 0.0, trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN))
        return origData
    }

    private fun generateFullyGapFlaggedBgData(): MutableList<InMemoryGlucoseValue> {
        val list: MutableList<InMemoryGlucoseValue> = ArrayList()
        for (i in 0 until 8) {
            list.add(
                InMemoryGlucoseValue(
                    value = 214.0 + i * 2, timestamp = 1514766900000 - T.mins((i * 5).toLong()).msecs(),
                    trendArrow = TrendArrow.FLAT, sourceSensor = SourceSensor.UNKNOWN, filledGap = true
                )
            )
        }
        return list
    }

    /** 20 readings 3 minutes apart, not Libre, curving so the fit has real acceleration to find. */
    private fun generateThreeMinuteRawStream(sourceSensor: SourceSensor = SourceSensor.DEXCOM_G6): List<GV> {
        val newest = 1514766900000L
        return (0 until 20).map { k ->
            GV(
                id = 0, timestamp = newest - T.mins((k * 3).toLong()).msecs(),
                raw = 0.0, value = 200.0 + 0.4 * k * k, trendArrow = TrendArrow.FLAT, noise = 0.0, sourceSensor = sourceSensor
            )
        }
    }
}
