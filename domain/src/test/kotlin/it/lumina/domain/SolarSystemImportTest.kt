package it.lumina.domain

import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class SolarSystemImportTest {
    private val planets = listOf("Mercurio", "Venere")
    private val spec = ScriptSpec(subject = "Scienze", topic = "Sistema Solare",
        chapters = 2, units = 1, readings = 1, quizzes = 20)

    private fun indexedPlan() = AdventurePlan.start(spec).accept(buildString {
        appendLine("@LUMINA 2\n@REGNO Scienze\n@AVVENTURA Sistema Solare")
        for (planet in planets) {
            appendLine("@CAPITOLO Il viaggio verso $planet\n@AMBIENTE Spazio")
            appendLine("@NARRAZIONE Osserviamo il moto di $planet.")
            appendLine("@TAPPA $planet\n@FINE_TAPPA\n@FINE_CAPITOLO")
        }
        append("@FINE_AVVENTURA\n@FINE_REGNO\n@FINE_LUMINA")
    })

    private fun step(planet: String) = buildString {
        appendLine("@LUMINA 2\r\n@TAPPA $planet\u2028@LETTURA L’anno di $planet")
        appendLine("Un anno su $planet dura un giro intorno al Sole.\u2029@FINE_LETTURA")
        for (n in 1..20) {
            appendLine("@QUIZ Dopo $n giri completi di $planet intorno al Sole, quanti anni locali sono passati?")
            appendLine("A) ${n-1}\nB) $n\nC) ${n+1}\nD) ${n+2}")
            appendLine("@SOLUZIONE B\n@SPIEGAZIONE Ogni giro corrisponde a un anno locale.")
            appendLine("@AIUTO 1 Rileggi la definizione.\n@AIUTO 2 Considera solo i giri completi.")
            appendLine("@AIUTO 3 Conta un anno per giro.\n@AIUTO 4 I giri sono $n.")
            appendLine("@FINE_QUIZ")
        }
        append("@FINE_TAPPA\n@FINE_LUMINA")
    }

    private fun rejected(plan: AdventurePlan, input: String, reason: String) {
        val before = LuminaJson.encodeToString(plan)
        val error = assertThrows(IllegalArgumentException::class.java) { plan.accept(input) }
        assertTrue(error.message, error.message.orEmpty().contains(reason, ignoreCase = true))
        assertEquals(before, LuminaJson.encodeToString(plan))
    }

    @Test fun joinedClosingsPreserveBothChaptersAndEachStepIsAcceptedOnce() {
        var plan = indexedPlan()
        val endings = listOf("@FINE_QUIZ @FINE_TAPPA @FINE_LUMINA", "@FINE_QUIZ\u200B@FINE_TAPPA\u00A0\uFEFF@FINE_LUMINA")
        for ((i, planet) in planets.withIndex()) {
            val input = step(planet).replace("@FINE_QUIZ\n@FINE_TAPPA\n@FINE_LUMINA", endings[i])
            plan = plan.accept(input)
            assertEquals(i + 1, plan.completed)
            rejected(plan, input, if (plan.done) "complete" else "Tappa errata")
        }
        assertTrue(plan.done)
        val chapters = requireNotNull(plan.draft).chapters
        assertEquals(planets, chapters.map { it.units.single().title })
        for ((i, chapter) in chapters.withIndex()) {
            val activities = chapter.units.single().activities
            val reading = activities.single { it.type == ActivityType.TEXT }
            assertEquals("Un anno su ${planets[i]} dura un giro intorno al Sole.", reading.body)
            val quizzes = activities.filter { it.type == ActivityType.SINGLE }
            assertEquals(20, quizzes.size)
            assertEquals(20, quizzes.count { it.answers == listOf(it.options[1].id) })
            assertEquals(80, quizzes.sumOf { it.hints.count(String::isNotBlank) })
        }
    }

    @Test fun invalidStepsKeepTheDraftAtTheExpectedChapter() {
        var plan = indexedPlan()
        for ((i, planet) in planets.withIndex()) {
            val input = step(planet).replace("\n@FINE_LUMINA", " @FINE_LUMINA")
            rejected(plan, input.replace("@AIUTO 4 I giri sono 20.", ""), "aiuti")
            rejected(plan, input.replaceFirst("@SOLUZIONE B", "@SOLUZIONE Z"), "soluzione")
            rejected(plan, input.replace("@TAPPA $planet", "@TAPPA Marte"), "Tappa errata")
            rejected(plan, input.dropLast(2), "@FINE_LUMINA")
            rejected(plan, "${step(planet)}\n@FINE_LUMINA", "@FINE_LUMINA")
            assertEquals(i, plan.completed)
            plan = plan.accept(input)
        }
        assertTrue(plan.done)
    }
}
