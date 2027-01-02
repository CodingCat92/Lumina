package it.lumina.domain

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class DuelTest {
    private fun start(config:EncounterConfig=EncounterConfig(0),count:Int=4,missing:Int=0)=
        requireNotNull(DuelState.start(config,count,Points(),Preferences(),missing))

    @Test fun oldChaptersStayPeacefulAndFinalesFollowReordering() {
        val plain=LuminaJson.decodeFromString<Adventure>("""{"chapters":[{"units":[{"id":"a"},{"id":"b"}]}]}""")
        assertNull(plain.duelFor("b"))
        assertFalse("encounter" in LuminaJson.encodeToString(plain))
        val chapter=plain.chapters.single()
        val local=chapter.units.first().copy(encounter=EncounterConfig(2))
        val withChapter=chapter.copy(units=listOf(local,chapter.units.last()),encounter=EncounterConfig(1))
        val a=plain.copy(chapters=listOf(withChapter),encounter=EncounterConfig(0))
        assertEquals(2,a.duelFor("a")?.boss)
        assertEquals(0,a.duelFor("b")?.boss)
        assertEquals(1,a.copy(encounter=null).duelFor("b")?.boss)
        assertEquals(0,a.copy(chapters=listOf(withChapter.copy(units=withChapter.units.reversed()))).duelFor("a")?.boss)
        assertNull(a.duelFor("missing"))
    }

    @Test fun everyBossIsBeatableAndEveryMissLeavesAPathForward() {
        assertTrue(bestiary.size>=12)
        for(i in bestiary.indices) for (difficulty in 1..3) for(count in listOf(1,2,3,7,40)) {
            val config=EncounterConfig(i,difficulty,turns=0)
            var hit=start(config,count)
            var miss=hit
            repeat(count) {
                hit=hit.answer(true)
                miss=miss.answer(false)
            }
            assertTrue(hit.won)
            assertFalse(miss.won)
            assertTrue(miss.life>=1)
            assertEquals(hit,hit.answer(false))
        }
    }

    @Test fun limitsCombosAndSerialization() {
        val seed=start(EncounterConfig(0,3),missing=20)
        assertEquals(1,seed.start)
        assertEquals(85,seed.life)
        val state=seed.answer(true).answer(false).answer(true)
        assertEquals(2,state.charge)
        assertEquals(2,state.phase)
        val restored=LuminaJson.decodeFromString<DuelState>(LuminaJson.encodeToString(state))
        assertEquals(ActionKind.ULTIMATE,restored.answer(true).action)
        assertTrue(restored.answer(true).won)
        assertFalse(EncounterConfig(999).valid())
        assertNull(DuelState.start(EncounterConfig(1),5,Points(),Preferences(economy=Economy(encounters=false)),0))
        assertNull(DuelState.start(EncounterConfig(1),0,Points(),Preferences(),0))
    }
}
