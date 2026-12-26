package it.lumina.app.ui

import it.lumina.app.data.RewardRow
import it.lumina.domain.*
import org.junit.Assert.*
import org.junit.Test

class StarPowerTest {
    private val values=Points(400,375,200,130,10)
    private val kit=mapOf(62 to 2,63 to 1,40 to 1,42 to 1)
    private val vault=Vault(owned=kit,worn=kit.keys)
    private val economy=Economy()

    @Test fun allFifteenEngravingsHaveDistinctGeometryAndDescriptions() {
        val atlas=Guardian.entries.flatMap { g -> (1..3).map { AstralAtlas.create(g,it) } }
        assertEquals(15,atlas.distinctBy { it.description }.size)
        assertEquals(15,atlas.distinctBy { it.lines }.size)
        atlas.forEach { a ->
            assertTrue(a.jewels.isNotEmpty())
            assertTrue(a.lines.flatten().all { it.x in 0..1000 && it.y in 0..700 })
        }
    }

    @Test fun previewIncludesTheLostSetBonusButDoesNotSpendEarnedXp() {
        assertTrue(vault.valid())
        val m=StarPower(values,vault,economy)
        assertEquals(listOf(415,413,240,165),m.totals)
        assertEquals(1233,m.power)
        assertEquals(62,m.pieces.getValue(0).id)
        assertTrue(m.links(0,0))
        assertTrue(m.links(0,1))
        assertTrue(m.links(6,0))
        assertFalse(m.links(6,3))
        val after=m.trial(VaultAction.Wear(62))
        assertEquals(1180,after.power)
        assertFalse(after.links(6,0))
        assertTrue(62 in m.vault.worn)
        assertEquals(m.points,after.points)
        assertEquals(1105,after.points.xp)
    }

    @Test fun sharedBonusesAndCourseRelicsFollowVault() {
        val e=economy.copy(setBonus=91)
        val owned=listOf(0,10,20,30,50).associateWith { 1 }
        val v=Vault(owned=owned,worn=setOf(0,10,20,30),relics=mapOf("x" to Relic("Stella",stat=2)),relicKey="x")
        assertTrue(v.valid())
        val m=StarPower(values,v,e)
        assertEquals(mapOf(0 to 15,2 to 25,3 to 91),m.setBonuses(0))
        assertTrue(m.links(1,3))
        assertTrue(m.links(5,2))
        assertEquals("Stella",m.name(5))
        val swapped=m.trial(VaultAction.Wear(50))
        assertNull(swapped.relic)
        assertEquals(Treasury.items[50].name,swapped.name(5))
        assertEquals(v.wear(50).stats(e),swapped.bonus)
        assertEquals(v.auto(e,1),m.trial(VaultAction.Auto(1)).vault)
    }

    @Test fun growthOnlyIncludesEarnedPointsForSelectedOwnerAndQuality() {
        val rewards=listOf(
            RewardRow("a","unit:t",effort=25,at=100L),
            RewardRow("b","unit:t",effort=25,at=99L),
            RewardRow("a","review:t",effort=15,at=98L),
            RewardRow("a","correct:t",intelligence=10,at=102L),
            RewardRow("a","chest:1",crystals=-25,at=101L)
        )
        assertEquals(listOf(GrowthStar(100L,"Tappa",25,40),GrowthStar(98L,"Ripasso",15,15)),
            growthStars(rewards,"a",1))
    }
}
