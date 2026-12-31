package it.lumina.domain

import kotlin.test.*

class OutlineRecoveryTest {
    private val request = ScriptSpec(topic = "Verga")
    private val verga = resource("Verga-indice.txt").trim()
    private fun resource(name: String) = requireNotNull(javaClass.getResourceAsStream("/$name"))
        .bufferedReader().use { it.readText() }

    @Test fun vergaOnOneLineAndWithBreaksKeepsTheEntireOutline() {
        val expected = listOf("La vita di Giovanni Verga", "Il Verismo e i suoi principi", "Lo stile narrativo di Verga",
            "Rosso Malpelo e lo sfruttamento minorile", "I Malavoglia e l'ideale dell'ostrica",
            "Mastro-don Gesualdo e il desiderio di ricchezza")
        val multiline = verga.replace(" @", "\n@")
        assertEquals(multiline, OutlineRecovery.expandInlineIndex(verga))
        for (text in listOf(verga, multiline)) {
            val result = assertNotNull(OutlineRecovery.detect(text, request))
            assertEquals("La letteratura italiana", result.subject)
            assertEquals("Giovanni Verga e il Verismo", result.title)
            assertEquals(listOf("Alla scoperta di Giovanni Verga", "Il mondo degli umili"), result.chapters.map { it.title })
            assertEquals(listOf("Biblioteca arcana", "Rovine dimenticate"), result.chapters.map { it.setting })
            assertTrue(result.chapters.last().narrative.endsWith("personaggi verghiani."))
            assertTrue(result.units().all { it.activities.isEmpty() })
            assertEquals(expected, result.units().map { it.title })
            assertEquals(expected, LuminaScript.read(text).adventures.single().units().map { it.title })
            val plan = AdventurePlan.start(request.copy(chapters = 2)).accept(text)
            assertEquals(expected, plan.draft!!.units().map { it.title })
            assertFalse(plan.done)
        }
    }

    @Test fun rejectsBrokenOrAmbiguousScriptsAndNeverReshapesLessons() {
        for (bad in listOf(
            verga.dropLast(1), verga.replaceFirst("@FINE_TAPPA", ""), verga.replaceFirst("@AMBIENTE", "@SPAZIO"),
            verga.replace("Il Verismo e i suoi principi", "La vita di Giovanni Verga"),
            verga.replace("@FINE_REGNO", "@AVVENTURA Altra @FINE_AVVENTURA @FINE_REGNO"),
            verga.replaceFirst("@FINE_TAPPA", "@LETTURA Una pagina @FINE_LETTURA @FINE_TAPPA")
        )) assertNull(OutlineRecovery.detect(bad, request))
        val prose = "Leggi @TAPPA solo come esempio. Invia a verga@example.org"
        assertEquals(prose, OutlineRecovery.expandInlineIndex(prose))
        val collapsed = verga.replaceFirst("@FINE_TAPPA", "@QUIZ Q @FINE_QUIZ @FINE_TAPPA")
        assertEquals(collapsed, OutlineRecovery.expandInlineIndex(collapsed))
        assertNull(OutlineRecovery.detect(verga, request.copy(scope = "Quiz")))
    }

    private fun json(units: String, scope: String = "Avventura") = """
        {"formato":"lumina-didattica-1","ambito":"$scope","materia":"Italiano","avventure":[
        {"titolo":"Verga","capitoli":[{"titolo":"Il Verismo","ambiente":"Biblioteca arcana",
        "narrazione":"Leggiamo insieme.","tappe":[$units]}]}]}
    """.trimIndent()
    private val empty = """{"titolo":"Verga"}"""
    private val blank = """{"titolo":"Il mondo degli umili","letture":[],"quiz":[]}"""
    private val full = """{"titolo":"Il romanzo","letture":[{"titolo":"Il mare","testo":"La famiglia vive di pesca.",
        "concetto":"Pesca","definizione":"Un mestiere."}],"quiz":[{"tipo":"VERO_FALSO",
        "domanda":"I personaggi vivono di pesca.","opzioni":["Vero","Falso"],"soluzioni":[1],
        "spiegazione":"Si legge nella prima frase.","aiuti":["Uno","Due","Tre","Quattro"],
        "concetto":"Pesca","difficolta":1}]}"""

    @Test fun partialJsonKeepsValidatedWorkAndNormalImportStaysStrict() {
        val mixed = json("$empty,$full,$blank")
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(mixed, request, matchCounts = false) }
        val course = assertNotNull(OutlineRecovery.detect(mixed, request))
        assertEquals(listOf(0, 2, 0), course.units().map { it.activities.size })
        val quiz = course.activities().last()
        assertEquals(quiz.options.first().id, quiz.answers.single())
        assertEquals("Pesca", course.chapters.single().concepts.single { it.id in quiz.concepts }.title)
        assertEquals(2, OutlineRecovery.detect(json("$empty,$blank", "Indice"), request)?.units()?.size)
        assertNull(OutlineRecovery.detect(resource("Manzoni.json"), request))
        assertNull(OutlineRecovery.detect(json(full), request))
    }

    @Test fun oneEmptyStopCannotHideDamagedData() {
        val mixed = json("$empty,$full")
        for (bad in listOf(
            mixed.dropLast(1), mixed.replace("[1]", "[3]"), mixed.replace("Uno", "Due"),
            mixed.replaceFirst("Pesca", "Commercio"), mixed.replace("Avventura", "Indice"),
            mixed.replace("lumina-didattica-1", "lumina-authoring-1"),
            json("""{"titolo":"Verga","quiz":[]}"""), json("""{"titolo":"Verga","letture":[],"quiz":null}"""),
            json("""{"titolo":"Verga","titolo":"Altro"}"""), json("""{"titolo":"Verga","extra":2}"""),
            json("$empty,$empty")
        )) assertNull(OutlineRecovery.detect(bad, request))
    }
}
