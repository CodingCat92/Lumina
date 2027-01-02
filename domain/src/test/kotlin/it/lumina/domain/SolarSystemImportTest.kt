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

    @Test fun oneParagraphPreservesTwentyQuestionsAndTenMultiplayerPairs() {
        val settings = spec.copy(chapters = 1, multiplayer = true, quizzes = 10, alternatives = 5)
        val title = "Il Sole e le stelle, dalla composizione alla produzione di energia"
        val index = """@LUMINA 2 @REGNO Scienze @AVVENTURA Viaggio ai confini del Sistema Solare
            |@CAPITOLO Il cuore luminoso @AMBIENTE Terre di fuoco @NARRAZIONE Osserva il Sole.
            |@TAPPA $title @FINE_TAPPA @FINE_CAPITOLO @FINE_AVVENTURA @FINE_REGNO @FINE_LUMINA""".trimMargin()
        val plan = AdventurePlan.start(settings).accept(index)
        val keys = "C A D B VERO FALSO A,C B,D E B VERO FALSO B,E A,C,E D A A,C,E B,C,D E C".split(' ')
        val passage = "Il Sole è una stella, cioè un corpo celeste capace di produrre luce ed energia."
        val step = buildString {
            appendLine("@LUMINA 2\n@TAPPA $title\n@LETTURA Il segreto delle stelle\n$passage")
            appendLine("@CONCETTO Stella | Corpo celeste che produce luce propria.\n@FINE_LETTURA")
            for ((i, key) in keys.withIndex()) {
                val kind = when {
                    ',' in key -> "QUIZ_MULTIPLO"
                    key.length == 1 -> "QUIZ"
                    else -> "VERO_FALSO"
                }
                appendLine("@$kind Domanda $i sul Sole?")
                if (kind != "VERO_FALSO") for (c in 'A'..'E') appendLine("$c) Opzione $c per $i")
                appendLine("@SOLUZIONE $key\n@SPIEGAZIONE La risposta A) va confrontata con B) e C).")
                for (n in 1..4) appendLine("@AIUTO $n Indizio $n per $i.")
                appendLine("@CONCETTO Stella\n@DIFFICOLTA " + (i/8+1) + "\n@FINE_QUIZ")
            }
            append("@FINE_TAPPA\n@FINE_LUMINA")
        }
        val flat = step.replace("\n", " ")
        val preview = plan.preview(flat)
        assertNull(preview.problem, preview.problem)
        assertEquals("Letture 1/1 · Quiz 20/20\nSoluzioni 20/20 · Aiuti 80/80", preview.scan!!.summary(plan))
        val activities = preview.next!!.draft!!.activities()
        assertEquals("Il segreto delle stelle", activities.first().title)
        assertEquals(passage, activities.first().body)
        for ((i, q) in activities.drop(1).withIndex()) {
            assertEquals("Domanda $i sul Sole?", q.prompt)
            assertEquals("La risposta A) va confrontata con B) e C).", q.explanation)
            assertEquals((1..4).map { "Indizio $it per $i." }, q.hints)
            val answers = q.options.filter { it.id in q.answers }.map { it.text }
            val key = keys[i]
            if (key == "VERO" || key == "FALSO") assertEquals(key, answers.single().uppercase())
            else assertEquals(key.split(',').map { "Opzione $it per $i" }, answers)
        }
        rejected(plan, flat.replace("@AIUTO 3 Indizio 3 per 19.", ""), "Quiz 20")
        rejected(plan, flat.replace("@SOLUZIONE B,D", "@SOLUZIONE B,Z"), "soluzione")
    }
}
