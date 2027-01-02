package it.lumina.domain

import kotlinx.serialization.encodeToString
import kotlin.test.*

class MatchingTest {
    @Test fun duplicatePartnersPreservedOnlyOnHistoricalRestore() {
        val q=Activity(type=ActivityType.MATCH,prompt="Abbina",options=listOf(
            Option(text="Rosa",match="Fiore"),Option(text="Viola",match="Fiore")
        ),answers=listOf("Fiore","Fiore"))
        val course=Adventure(title="Fiori",subject="Scienze",
            chapters=listOf(Chapter(units=listOf(UnitContent(activities=listOf(q))))))
        assertTrue(Validator.adventure(course).isNotEmpty())
        assertTrue(Validator.adventure(course,historical=true).isEmpty())
        assertTrue(Validator.adventure(course.copy(title=""),historical=true).isNotEmpty())
    }


    private val spec = ScriptSpec(topic = "Paesi europei", units = 1, readings = 1,
        mix = true, single = 0, multiple = 0, binary = 0, matching = 1, matchPairs = 2)
    private val index = """@LUMINA 2
@REGNO Geografia
@AVVENTURA Europa
@CAPITOLO I paesi
@AMBIENTE Biblioteca arcana
@NARRAZIONE Sfoglia l’atlante.
@TAPPA Capitali
@FINE_TAPPA
@FINE_CAPITOLO
@FINE_AVVENTURA
@FINE_REGNO
@FINE_LUMINA"""
    private val quiz = """@ABBINAMENTO Unisci ciascun paese alla sua capitale.
@COPPIA Italia | Roma
@COPPIA Francia | Parigi
@SPIEGAZIONE Roma è la capitale italiana e Parigi quella francese.
@AIUTO 1 Ricorda il viaggio.
@AIUTO 2 Roma è in una penisola.
@AIUTO 3 Parigi è sulla Senna.
@AIUTO 4 Italia e Roma, Francia e Parigi.
@CONCETTO Capitale
@DIFFICOLTA 2
@FINE_ABBINAMENTO"""
    private val other = quiz.replace("Italia", "Spagna").replace("Roma", "Madrid")
        .replace("Francia", "Germania").replace("Parigi", "Berlino")
        .replace("italiana", "spagnola").replace("francese", "tedesca").replace("Senna", "Sprea")
    private fun step(body: String) = """@LUMINA 2
@TAPPA Capitali
@LETTURA Un viaggio
@TESTO Le capitali di Italia, Francia, Spagna e Germania sono Roma, Parigi, Madrid e Berlino.
@CONCETTO Capitale | Città sede del governo
@FINE_LETTURA
$body
@FINE_TAPPA
@FINE_LUMINA"""

    private fun parse() = LuminaScript.read(quiz, spec.copy(scope = "Quiz"))
        .adventures.single().activities().single()

    @Test fun guidedStepCountsOneQuizForTheWholeBoard() {
        val synonyms = spec.copy(matchRelation = MatchRelation.SYNONYM)
        assertContains(synonyms.prompt(), "Sinonimi")
        assertContains(DidacticJson.prompt(synonyms), "Sinonimi")
        val plan = AdventurePlan.start(spec).accept(index)
        assertContains(plan.prompt(), "1 @ABBINAMENTO")
        assertContains(plan.prompt(), "@COPPIA termine | elemento associato")
        assertContains(plan.prompt(), "@FINE_ABBINAMENTO")
        val preview = plan.preview(step(quiz).replace("\n", " "))
        val scan = assertNotNull(preview.scan)
        assertEquals(1, scan.quizzes)
        assertContains(scan.summary(plan), "Soluzioni 1/1")
        assertContains(scan.summary(plan), "Coppie 2/2")
        val done = assertNotNull(preview.next, preview.problem)
        val restored = LuminaJson.decodeFromString<AdventurePlan>(LuminaJson.encodeToString(done))
        assertTrue(restored.done)
        val course = assertNotNull(restored.draft)
        assertTrue(Validator.adventure(course).isEmpty())
        assertTrue(AiAuthoring.structureErrors(course).isEmpty())
        val q = course.activities().last()
        assertEquals(ActivityType.MATCH, q.type)
        assertEquals(listOf("Roma", "Parigi"), q.answers)
        assertEquals(4, q.hints.size)
        assertContains(AnswerReview.solution(q), "Italia → Roma")
        assertEquals(q.id, ScriptReviewEngine.repair(quiz, q).id)
    }

    @Test fun invalidPairsCannotAdvanceTheCheckpoint() {
        val plan = AdventurePlan.start(spec).accept(index)
        for (bad in listOf(
            quiz.replace("Francia | Parigi", "Francia"), quiz.replace("Francia | Parigi", "Francia | "),
            quiz.replace("Francia | Parigi", "Francia | Parigi | Londra"),
            quiz.replace("Francia | Parigi", "ITALIA | Parigi"), quiz.replace("Francia | Parigi", "Francia | roma "),
            quiz.replace("@COPPIA Italia | Roma", ""), quiz.replace("@AIUTO 3", "@SOLUZIONE"),
            quiz.replace("@FINE_ABBINAMENTO", "@FINE_QUIZ"), quiz.replace("@FINE_ABBINAMENTO", ""),
            quiz.replace("@AIUTO 4 Italia e Roma, Francia e Parigi.", ""),
            quiz.replace("@COPPIA Italia | Roma", "@COPPIA Italia | Roma\n@COPPIA Grecia | Atene")
        )) assertNull(plan.preview(step(bad)).next, bad)
        assertEquals(0, plan.completed)
        assertFailsWith<IllegalArgumentException> { AdventurePlan.start(spec.copy(matchPairs = 1)) }
        assertFailsWith<IllegalArgumentException> { AdventurePlan.start(spec.copy(matching = -1, single = 2)) }
        assertFailsWith<IllegalArgumentException> { AdventurePlan.start(spec.copy(matching = Int.MAX_VALUE, single = 1)) }
    }

    @Test fun multiplayerUsesDistinctPairsEvenWithAGenericInstruction() {
        val plan = AdventurePlan.start(spec.copy(multiplayer = true)).accept(index)
        assertContains(plan.prompt(), "2 @ABBINAMENTO")
        val unit = plan.accept(step("$quiz\n$other")).draft!!.units().single()
        val (a, b) = Multiplayer.split(unit, 1)
        assertEquals(a.single().prompt, b.single().prompt)
        assertNotEquals(questionKey(a.single()), questionKey(b.single()))
        assertNotEquals(a.single().answers, b.single().answers)
        val repeated = a.single().copy(id = newId(), prompt = "Metti in coppia", options = a.single().options.reversed(),
            answers = a.single().answers.reversed())
        assertFailsWith<IllegalArgumentException> { Multiplayer.split(unit.copy(activities = a + repeated), 1) }
        assertNull(plan.preview(step("$quiz\n" + other.replace("DIFFICOLTA 2", "DIFFICOLTA 3"))).next)
    }

    @Test fun linkingIsOneToOneAndDoesNotDependOnDisplayOrder() {
        val q = parse()
        val board = Matching(q.options, 7)
        assertNotEquals(board.left, board.right)
        val wrong = board.connect(emptyMap(), 1, 0)
        assertEquals(listOf("", "Roma"), wrong)
        assertEquals(false, Evaluator.check(q, wrong).correct)
        val moved = board.connect(board.links(wrong), 0, 0)
        assertEquals(listOf("Roma", ""), moved)
        assertContains(Evaluator.check(q, moved).feedback, "1/2")
        val complete = board.connect(board.links(moved), 1, 1)
        assertEquals(true, Evaluator.check(q, complete).correct)
        val restored = Matching(q.options, 45).links(complete)
        assertEquals(moved, board.connect(restored, 1, null))
        assertEquals(listOf("", "Roma"), board.connect(restored, 1, 0))
    }

    @Test fun strictJsonChecksBothColumnsAndConfiguredPairCount() {
        val settings = spec.copy(scope = "Quiz")
        val source = """{"formato":"lumina-didattica-1","ambito":"Quiz","quiz":[{
            "tipo":"ABBINAMENTO","domanda":"Abbina le capitali.",
            "coppie":[{"termine":"Italia","associato":"Roma"},{"termine":"Francia","associato":"Parigi"}],
            "spiegazione":"Sono le capitali.","aiuti":["A","B","C","D"],"concetto":"Capitale","difficolta":2}]}"""
        fun check(text: String, request: ScriptSpec = settings, counts: Boolean = true) =
            DidacticJson.check(text, request, counts, setOf("Capitale")).validDrafts().single().activities().single()
        assertContains(DidacticJson.prompt(settings), "ABBINAMENTO 1")
        assertEquals(parse().answers, check(source).answers)
        assertFailsWith<IllegalArgumentException> { check(source, settings.copy(matchPairs = 3)) }
        assertEquals(parse().answers, check(source, settings.copy(matchPairs = 3), false).answers)
        assertFailsWith<IllegalArgumentException> { check(source.replace("Parigi", "roma"), counts = false) }
        assertFailsWith<IllegalArgumentException> { check(source.replace("Italia", " Francia ")) }
        assertFailsWith<IllegalArgumentException> { check(source.replace("\"tipo\":", "\"soluzioni\":[1],\"tipo\":")) }
    }
}
