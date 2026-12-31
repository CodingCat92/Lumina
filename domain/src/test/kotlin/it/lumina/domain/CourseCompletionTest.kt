package it.lumina.domain

import kotlinx.serialization.json.*
import kotlin.test.*

class CourseCompletionTest {
    private val spec = ScriptSpec()
    private fun resource(name: String) = requireNotNull(javaClass.getResourceAsStream("/$name"))
        .bufferedReader().use { it.readText() }

    private val outline by lazy {
        assertNotNull(OutlineRecovery.detect(resource("Verga-indice.txt").trim(), spec))
    }
    private val manzoni by lazy { Json.parseToJsonElement(resource("Manzoni.json")).jsonObject }
    private val sampleUnits by lazy {
        manzoni.getValue("avventure").jsonArray.single().jsonObject
            .getValue("capitoli").jsonArray.single().jsonObject.getValue("tappe").jsonArray
    }

    // Reuse the validated fixture to exercise the structure of the reply without calling a model.
    private fun lesson(title: String, index: Int) =
        JsonObject(sampleUnits[index].jsonObject + ("titolo" to JsonPrimitive(title)))

    private fun batch() = buildJsonObject {
        put("formato", DidacticJson.FORMAT)
        put("ambito", "Avventura")
        put("materia", outline.subject)
        putJsonArray("avventure") {
            addJsonObject {
                put("titolo", outline.title)
                putJsonArray("capitoli") {
                    outline.chapters.forEach { c ->
                        addJsonObject {
                            put("titolo", c.title)
                            put("ambiente", c.setting)
                            put("narrazione", c.narrative)
                            putJsonArray("tappe") {
                                c.units.forEachIndexed { index, unit -> add(lesson(unit.title, index)) }
                            }
                        }
                    }
                }
            }
        }
    }.toString()

    private fun step(title: String, index: Int) = buildJsonObject {
        put("formato", DidacticJson.FORMAT)
        put("ambito", "Tappa")
        put("tappa", lesson(title, index))
    }.toString()

    @Test fun vergaPromptUsesTheSixDiscoveredUnitsAndTheConfiguredLessonTargets() {
        val completion = CourseCompletion(outline, spec)
        assertFalse(completion.single)
        assertEquals(6, completion.missing)
        assertEquals("Avventura", completion.request.scope)
        assertEquals(2, completion.request.chapters)
        assertEquals(3, completion.request.units)
        val prompt = completion.prompt()
        assertTrue(prompt.endsWith(DidacticJson.schema(completion.request)))
        for (u in outline.units()) {
            assertContains(prompt, u.title)
            assertFalse(prompt.contains(u.id))
        }
        val summary = outline.coverage(spec)
        for (line in listOf("Capitoli · 2", "Tappe complete · 0/6", "Letture · 0/12", "Quiz · 0/30",
            "Soluzioni valide · 0/30", "Spiegazioni · 0/30", "Aiuti · 0/120")) assertContains(summary, line)
        assertContains(outline.coverage(spec.copy(readings = 1, quizzes = 2, multiplayer = true)), "Quiz · 0/24")
    }

    @Test fun fullReplyFillsEveryStopWithoutReplacingLocalIdentities() {
        val (report, draft) = CourseCompletion(outline, spec).check(batch())
        assertEquals(42, report.validDrafts().single().activities().size)
        assertEquals(outline.id, draft.id)
        assertEquals(outline.chapters.map { it.id }, draft.chapters.map { it.id })
        assertEquals(outline.units().map { it.id }, draft.units().map { it.id })
        assertEquals(outline.units().map { it.title }, draft.units().map { it.title })
        assertTrue(Validator.adventure(draft).isEmpty())
        assertTrue(outline.activities().isEmpty())
        val summary = draft.coverage(spec)
        for (line in listOf("Tappe complete · 6/6", "Letture · 12/12", "Quiz · 30/30", "Soluzioni valide · 30/30",
            "Spiegazioni · 30/30", "Aiuti · 120/120")) assertContains(summary, line)
        val done = CourseCompletion(draft, spec)
        assertEquals(0, done.missing)
        assertFailsWith<IllegalArgumentException> { done.prompt() }
        assertFailsWith<IllegalArgumentException> { done.check(batch()) }
    }

    @Test fun stepByStepTargetsOnlyTheFirstGapAndKeepsTheVerifiedLesson() {
        val first = CourseCompletion(outline, spec, oneAtATime = true)
        assertTrue(first.single)
        assertEquals("Tappa", first.request.scope)
        val units = outline.units()
        assertEquals(units[0], first.target)
        assertFalse(first.prompt().contains(units[1].title))
        assertFailsWith<IllegalArgumentException> { first.check(step(units[1].title, 1)) }
        val (preview, afterOne) = first.check(step(units[0].title, 0))
        assertEquals(1, preview.validDrafts().single().units().size)
        assertEquals(units.drop(1), afterOne.units().drop(1))
        assertContains(afterOne.coverage(spec), "Aiuti · 20/120")
        val next = CourseCompletion(afterOne, spec)
        assertTrue(next.single) // Two empty stops in chapter 1 and three in chapter 2.
        assertEquals(5, next.missing)
        assertEquals(units[1], next.target)
        assertFalse(next.prompt().contains(afterOne.activities().first().body))
        val (_, afterTwo) = next.check(step(units[1].title, 1))
        assertEquals(afterOne.units().first(), afterTwo.units().first())
        assertEquals(units[1].id, afterTwo.units()[1].id)
        assertEquals(units.drop(2), afterTwo.units().drop(2))
        assertContains(afterTwo.coverage(spec), "Tappe complete · 2/6")
    }

    @Test fun missingMiddleUnitReusesExistingConceptIdsAndProtectsTeacherDefinitions() {
        val original = DidacticJson.check(manzoni.toString(), spec).validDrafts().single()
        val chapter = original.chapters.single()
        val gap = chapter.units[1].copy(activities = emptyList())
        val partial = original.copy(chapters = listOf(chapter.copy(units = listOf(chapter.units.first(), gap, chapter.units.last()))))
        val completion = CourseCompletion(partial, spec)
        val reply = step(gap.title, 1)
        val concept = chapter.concepts.single { it.id == chapter.units[1].activities.first().concepts.single() }
        val altered = reply.replace(JsonPrimitive(concept.definition).toString(), "\"Definizione diversa\"")
        assertFailsWith<IllegalArgumentException> { completion.check(altered) }
        val (_, draft) = completion.check(reply)
        assertEquals(chapter.concepts, draft.chapters.single().concepts)
        assertEquals(chapter.units.first(), draft.units().first())
        assertEquals(chapter.units.last(), draft.units().last())
        assertEquals(chapter.units[1].activities.map { it.concepts }, draft.units()[1].activities.map { it.concepts })
        assertTrue(Validator.adventure(draft).isEmpty())
    }

    @Test fun mismatchedTitlesOrAnIncompleteLastUnitRejectTheEntireBatch() {
        val completion = CourseCompletion(outline, spec)
        val reply = batch()
        for (title in listOf(outline.subject, outline.title, outline.chapters.last().title, outline.units().last().title)) {
            val wrong = reply.replace(JsonPrimitive(title).toString(), "\"Altro titolo\"")
            assertFailsWith<IllegalArgumentException> { completion.check(wrong) }
        }
        val last = lesson(outline.units().last().title, 2)
        val short = JsonObject(last + ("quiz" to JsonArray(last.getValue("quiz").jsonArray.dropLast(1))))
        assertFailsWith<IllegalArgumentException> { completion.check(reply.replace(last.toString(), short.toString())) }
        assertTrue(outline.activities().isEmpty())
    }
}
