package app.aaps.pump.common.defs

import app.aaps.core.keys.interfaces.TextRef
import app.aaps.pump.common.PumpCommonStringsValues
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

internal class PumpHistoryEntryGroupTest {

    @Test
    fun `every group has its own English text`() {
        val texts = PumpHistoryEntryGroup.entries.map { group ->
            val name = assertIs<TextRef.Named>(group.text).name
            val text = PumpCommonStringsValues.textOf(name, null)
            assertTrue(!text.isNullOrBlank(), "no text for $group")
            text
        }

        assertEquals(texts.size, texts.toSet().size)
    }

    @Test
    fun `the groups of every pump leave out the groups of one pump`() {
        val expected = PumpHistoryEntryGroup.entries -
            setOf(PumpHistoryEntryGroup.AllNoUnknowns, PumpHistoryEntryGroup.EventsOnly, PumpHistoryEntryGroup.EventsNoStat)

        assertEquals(expected, PumpHistoryEntryGroup.groupsFor())
    }

    // A pump gets the groups of every pump and its own groups, never the groups of another pump.
    @Test
    fun `the groups of one pump add only its own groups`() {
        val all = PumpHistoryEntryGroup.groupsFor(PumpTypeGroupConfig.All)

        assertEquals(
            all + listOf(PumpHistoryEntryGroup.EventsOnly, PumpHistoryEntryGroup.EventsNoStat),
            PumpHistoryEntryGroup.groupsFor(PumpTypeGroupConfig.YpsoPump)
        )
        assertEquals(setOf(PumpHistoryEntryGroup.AllNoUnknowns), PumpHistoryEntryGroup.groupsFor(PumpTypeGroupConfig.tMobi).toSet() - all.toSet())
        assertEquals(all, PumpHistoryEntryGroup.groupsFor(PumpTypeGroupConfig.Medtronic))
    }
}
