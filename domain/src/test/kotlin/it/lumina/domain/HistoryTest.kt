package it.lumina.domain
import org.junit.Test
import kotlin.test.*

class HistoryTest {
    @Test fun `both adventures use all ten families and remain separate in the same realm`() {
        val courses=listOf("ww1","ww2").map(HistoryCourses::adventure)
        assertEquals(2,courses.map { it.id }.distinct().size)
        courses.forEach { a ->
            assertEquals("Storia",a.subject); assertEquals(3,a.chapters.size); assertEquals(15,a.units().size)
            assertEquals(ActivityType.entries.toSet(),a.activities().map { it.type }.toSet())
            assertTrue(Validator.adventure(a).isEmpty())
            assertEquals(a,ContentPackage.read(ContentPackage.write(a)))
            assertTrue(Validator.adventure(a.independentCopy()).isEmpty())
            a.activities().filter { it.type.graded }.forEach { assertEquals(true,Evaluator.check(it,it.answers).correct); assertEquals(4,it.hints.size) }
        }
    }
    @Test fun `cumulative reviews only refer to already introduced concepts`() {
        listOf("ww1","ww2").map(HistoryCourses::adventure).forEach { a ->
            val seen=mutableSetOf<String>()
            a.chapters.forEachIndexed { index,c ->
                c.units.forEach { u -> u.activities.forEach { activity ->
                    if(activity.type==ActivityType.TEXT) seen.addAll(activity.concepts)
                    else assertTrue(activity.concepts.all { it in seen },activity.id)
                } }
                if(index>0) assertTrue(c.units.last().activities.any { activity -> activity.concepts.any { id -> id !in c.concepts.map { it.id } } })
            }
        }
    }
}
