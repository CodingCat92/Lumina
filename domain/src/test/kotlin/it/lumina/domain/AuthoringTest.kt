package it.lumina.domain
import kotlinx.serialization.encodeToString
import org.junit.Test
import org.junit.Assert.*
class AuthoringTest {
    private fun quiz(n:Int)=Activity(prompt="Domanda $n",options=listOf(Option(id="a$n",text="Sì"),Option(id="b$n",text="No")),answers=listOf("a$n"))
    private fun course()=Adventure(title="Nuovo",subject="Materia",chapters=listOf(Chapter(units=listOf(UnitContent(activities=listOf(Activity(type=ActivityType.TEXT,prompt="Leggi",body="Una lettura abbastanza lunga"))+List(6) { quiz(it) })))) )
    @Test fun `AI roundtrip remaps identities without rejecting longer readings`() {
        val a=course(); val text=LuminaJson.encodeToString(AiDocument(adventures=listOf(a)))
        val imported=AiAuthoring.parse("```json\n$text\n```").single()
        assertNotEquals(a.id,imported.id); assertEquals(a.activities().first().body,imported.activities().first().body)
        assertEquals(UnlockMode.COMPLETION,imported.rules.unlock)
    }
    @Test fun `unsupported AI activity is rejected`() {
        val a=course(); val c=a.chapters.single(); val u=c.units.single()
        val invalid=a.copy(chapters=listOf(c.copy(units=listOf(u.copy(activities=u.activities+Activity(type=ActivityType.OPEN,prompt="Scrivi"))))))
        assertThrows(IllegalArgumentException::class.java) { AiAuthoring.parse(LuminaJson.encodeToString(AiDocument(adventures=listOf(invalid)))) }
    }
    @Test fun `multiplayer never shares ids or duplicated prompts`() {
        val u=course().units().single(); val (a,b)=Multiplayer.split(u,3)
        assertEquals(3,a.size); assertTrue(a.map { it.id }.intersect(b.map { it.id }.toSet()).isEmpty())
        val duplicate=u.copy(activities=List(6) { quiz(it).copy(prompt="La stessa domanda?") })
        assertThrows(IllegalArgumentException::class.java) { Multiplayer.split(duplicate,2) }
    }
    @Test fun `completion does not confuse errors with mastery`() {
        val u=UnitContent(activities=listOf(quiz(1)))
        assertTrue(Progression.canAdvance(u,u.activities.map { it.id }.toSet(),emptyMap(),LearningRules()))
        assertNull(MemoryEngine.estimate(listOf(Evidence("q",true,4,0))).score)
    }
}
