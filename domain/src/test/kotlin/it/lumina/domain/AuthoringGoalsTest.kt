package it.lumina.domain

import kotlin.test.*

class AuthoringGoalsTest {
    private val request = ScriptSpec(subject="Italiano", topic="Verga", chapters=2)

    @Test fun requestedOutputIsExplicitBeforeAnyExamples() {
        for ((scope,goal) in listOf("Regno" to "REGNO COMPLETO", "Avventura" to "AVVENTURA COMPLETA",
            "Capitolo" to "CAPITOLO COMPLETO", "Tappa" to "TAPPA COMPLETA", "Letture" to "SOLO LETTURE",
            "Quiz" to "SOLO QUIZ", "Indice" to "SOLO INDICE")) {
            val spec = request.copy(scope=scope)
            val json = DidacticJson.prompt(spec)
            assertTrue(json.startsWith(goal))
            assertTrue(json.endsWith(DidacticJson.schema(spec)))
            assertTrue(spec.prompt().startsWith(goal))
            if (scope=="Indice") assertFalse(json.contains("quiz con soluzioni"))
            if (scope=="Avventura") {
                for (line in listOf("tappe complete = 6","letture = 12","quiz = 30","aiuti = 120")) {
                    assertContains(json,line)
                    assertContains(spec.prompt(),line)
                }
            }
        }
    }

    @Test fun studioRequestsOnlyTheNextDeliverable() {
        val start = AdventurePlan.start(request)
        assertContains(start.prompt(),"Fase 1 di 2")
        val index = requireNotNull(javaClass.getResourceAsStream("/Verga-indice.txt")).bufferedReader().use { it.readText() }
        val step = start.accept(index).prompt()
        assertContains(step,"Fase 2 di 2")
        assertContains(step,"tappa 1 di 6")
        assertContains(step,"@TAPPA La vita di Giovanni Verga")
        assertContains(step,"letture = 2")
        assertContains(step,"quiz = 5")
        assertContains(step,"aiuti = 20")
        assertFalse(step.contains("SOLO INDICE"))
    }

    @Test fun vergaFileWorksBothAsAnIndependentCourseAndAsTheRequestedCompletion() {
        fun read(name:String) = requireNotNull(javaClass.getResourceAsStream("/$name")).bufferedReader().use { it.readText() }
        val example = read("Verga.json")
        val requestWithMix = request.copy(mix=true)
        val standalone = DidacticJson.check(example,requestWithMix)
        assertTrue(standalone.issues.isEmpty(), standalone.summary)
        val index = assertNotNull(OutlineRecovery.detect(read("Verga-indice.txt"),ScriptSpec()))
        val (_,draft) = CourseCompletion(index,ScriptSpec()).check(example)
        assertEquals(index.units().map { it.id }, draft.units().map { it.id })
        assertTrue(Validator.adventure(draft).isEmpty())
        assertContains(draft.coverage(request),"Tappe complete · 6/6")
        assertContains(draft.coverage(request.copy(quizzes=6)),"Tappe complete · 0/6")
        assertEquals(12,draft.chapters.sumOf { it.concepts.size })
        assertEquals(120,draft.activities().sumOf { it.hints.size })
    }

    @Test fun multiplayerAndMixedTypesHaveExactTotals() {
        val mixed = request.copy(multiplayer=true, mix=true, single=1, multiple=1, binary=2)
        val prompt = DidacticJson.prompt(mixed)
        assertContains(prompt,"quiz = 48")
        assertContains(prompt,"aiuti = 192")
        assertContains(prompt,"SINGOLA 2, MULTIPLA 2, VERO_FALSO 4")
    }
}
