package it.lumina.domain

import org.junit.Assert.*
import org.junit.Test

class TreasuryTest {
    private val e=Economy()
    private val p=Points(crystals=500)
    @Test fun poolAndStats() {
        assertEquals(120,Treasury.items.map { it.name }.toSet().size)
        for(i in 0..5) assertEquals(20,Treasury.items.count { it.rank==i })
        val v=Vault(owned=(0..119).associateWith { 1 }).auto(e,-1)
        assertEquals(8,v.worn.size)
        assertEquals(8,v.worn.map { Treasury.items[it].slot }.distinct().size)
        assertTrue(v.stats(e).sum()>=800)
        assertEquals(0,p.xp)
        assertEquals(15,Treasury.names.flatten().distinct().size)
    }
    @Test fun pickAndForge() {
        val pick=VaultAction.Pick(0,25)
        val v=Vault(ore=10).applyAction(pick,e,p).next
        assertThrows(IllegalArgumentException::class.java) { v.applyAction(pick,e,p) }
        assertThrows(IllegalArgumentException::class.java) { Vault().applyAction(pick,e,Points()) }
        assertThrows(IllegalArgumentException::class.java) { Vault().applyAction(VaultAction.Pick(4,25),e,p) }
        val forged=(1..4).fold(v.wear(0)) { acc,i -> acc.applyAction(VaultAction.Upgrade(0,i,i*10),e,p).next }
        assertEquals(0,forged.ore)
        assertEquals(9,forged.stats(e).sum())
        assertThrows(IllegalArgumentException::class.java) { forged.applyAction(VaultAction.Upgrade(0,4,40),e,p) }
        val free=Vault(tickets=listOf(1,1)).applyAction(VaultAction.Pick(20,0),e,Points())
        assertEquals(0,free.cost)
        assertEquals(listOf(1),free.next.tickets)
    }
    @Test fun everyPaidForgeStepIncreasesPower() {
        val item=Treasury.items.first()
        for(base in 1..1000) {
            val settings=e.copy(power=List(6) { base })
            val values=(1..5).map { item.bonus(settings,it) }
            assertEquals(base,values.first())
            assertTrue(values.zipWithNext().all { (a,b) -> a<b })
        }
    }
    @Test fun openingsAreBoundedByAvailableChoices() {
        val remaining=Vault(owned=(20..37).associateWith { 1 },tickets=listOf(1))
        assertEquals(remaining,remaining.gift(e.copy(treasures=false),1))
        val last=remaining.gift(e,1)
        assertEquals(listOf(1,1),last.tickets)
        assertEquals(last.copy(ore=1),last.gift(e,1))
        assertEquals(remaining.copy(ore=1),remaining.gift(e.copy(hidden=setOf(39)),1))
    }

    @Test fun gearAndEvolution() {
        val v=Vault(owned=mapOf(0 to 1,80 to 1,50 to 1),relics=mapOf("a" to Relic("Anello")))
        assertEquals(setOf(80),v.wear(0).wear(80).worn)
        val linked=v.wear(50).applyAction(VaultAction.Link("a"),e,p).next
        assertTrue(linked.worn.isEmpty())
        assertEquals(20,linked.stats(e).sum())
        assertNull(linked.wear(50).relicKey)
        assertEquals(listOf(1,2,2,3),listOf(9,10,24,25).map(e::stage))
        assertThrows(IllegalArgumentException::class.java) { v.applyAction(VaultAction.Skin(2),e,p) }
        assertFalse(e.copy(ancient=8).valid())
    }
}
