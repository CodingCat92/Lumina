package it.lumina.domain

import kotlin.test.*
import kotlinx.serialization.json.*

class DidacticScopesTest {
    private val source = requireNotNull(javaClass.getResourceAsStream("/Manzoni.json")).bufferedReader().use { it.readText() }
    private val course = Json.parseToJsonElement(source).jsonObject.getValue("avventure").jsonArray.first().jsonObject
    private val chapter = course.getValue("capitoli").jsonArray.single().jsonObject
    private val unit = chapter.getValue("tappe").jsonArray.first().jsonObject

    private fun fragment(scope: String, key: String, value: JsonElement) = buildJsonObject {
        put("formato", DidacticJson.FORMAT)
        put("ambito", scope)
        put(key, value)
    }.toString()

    @Test fun chapterUnitAndReadingFragmentsKeepTheRequestedBoundary() {
        for ((scope, field, value) in listOf(
            Triple("Capitolo", "capitolo", chapter),
            Triple("Tappa", "tappa", unit),
            Triple("Letture", "letture", unit.getValue("letture"))
        )) {
            val result = DidacticJson.check(fragment(scope, field, value), ScriptSpec(scope = scope))
            val imported = result.validDrafts().single()
            assertEquals(if (scope == "Capitolo") 3 else 1, imported.units().size)
            assertEquals(if (scope == "Letture") 2 else 7, imported.units().first().activities.size)
            assertTrue(Validator.adventure(imported).isEmpty())
        }
    }

    @Test fun quizImportsOnlyReferenceConceptsFromSelectedReadings() {
        val original = DidacticJson.check(source, ScriptSpec()).validDrafts().single()
        val dest = original.chapters.first()
        val target = dest.units.first()
        val spec = ScriptSpec(scope = "Quiz")
        val input = fragment(spec.scope, "quiz", unit.getValue("quiz"))
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(input, spec) }
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(input, spec, readingConcepts = setOf("Nuovo")) }
        val allowed = dest.concepts.take(2).map { it.title }.toSet()
        val incoming = DidacticJson.check(input, spec, readingConcepts = allowed).validDrafts().single()
        assertFailsWith<IllegalArgumentException> { mergeDidactic(original, incoming, "Quiz", dest.id, target.id, false) }
        val updated = mergeDidactic(original, incoming, "Quiz", dest.id, target.id, true)
        assertEquals(dest.concepts, updated.chapters.first().concepts)
        assertEquals(target.activities.take(2), updated.units().first().activities.take(2))
        assertEquals(target.activities.map { it.concepts }, updated.units().first().activities.map { it.concepts })
        assertTrue(Validator.adventure(updated).isEmpty())
    }

    @Test fun indexAndRealmCannotBeConfusedAndRelicHasNoCustomPrice() {
        val header = """{"formato":"lumina-didattica-1","ambito":"Indice","materia":"Storia","avventure":["""
        val body = """{"titolo":"Roma","capitoli":[{"titolo":"Le origini","ambiente":"Rovine dimenticate","narrazione":"Indaga.","tappe":[{"titolo":"Il Tevere"}]}],"reliquia":{"titolo":"Sigillo","storia":"Dal fiume","caratteristica":"Impegno"}}"""
        val index = header + body + "]}"
        val spec = ScriptSpec(scope = "Indice", units = 1, relic = true)
        val a = DidacticJson.check(index, spec).validDrafts().single()
        assertTrue(a.activities().isEmpty())
        assertEquals(1, a.relic?.stat)
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(index, spec.copy(relic = false)) }
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(index.replace("\"Impegno\"", "\"Impegno\",\"prezzo\":1"), spec) }
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(index.replace("Indice","Regno"), spec.copy(scope = "Regno")) }
        val second = JsonObject(course + ("titolo" to JsonPrimitive("Un altro percorso")))
        val realm = header.replace("Indice", "Regno").replace("Storia", "Italiano") + course + "," + second + "]}"
        val paths = DidacticJson.check(realm, ScriptSpec(scope = "Regno", adventures = 2)).validDrafts()
        assertEquals(2, paths.size)
        assertTrue(paths.all { it.subject == "Italiano" })
        assertNotEquals(paths.first().units().first().id, paths.last().units().first().id)
    }

    @Test fun pairedQuestionsAndDuplicateChecksSurviveRelaxedCounts() {
        val spec = ScriptSpec(scope = "Tappa", multiplayer = true, quizzes = 1)
        val first = unit.getValue("quiz").jsonArray.first().jsonObject
        fun input(q: JsonObject) = fragment("Tappa", "tappa", JsonObject(unit + ("quiz" to JsonArray(listOf(first, q)))))
        val next = JsonObject(first + ("domanda" to JsonPrimitive("Quale città è legata alle sue origini?")))
        val u = DidacticJson.check(input(next), spec).validDrafts().single().units().single()
        val (left, right) = Multiplayer.split(u, 1)
        assertNotEquals(left.single().id, right.single().id)
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(input(first), spec, false) }
        val different = JsonObject(next + ("difficolta" to JsonPrimitive(1 + first.getValue("difficolta").jsonPrimitive.int % 3)))
        assertFailsWith<IllegalArgumentException> { DidacticJson.check(input(different), spec, false) }
    }

    @Test fun changingReadingsCannotOrphanQuizzesOrReplaceAnUnrelatedIndex() {
        val original = DidacticJson.check(source, ScriptSpec()).validDrafts().single()
        val chapter = original.chapters.single()
        val target = chapter.units.first()
        val other = original.copy(chapters = listOf(chapter.copy(units = listOf(chapter.units.last()))))
        assertFailsWith<IllegalArgumentException> {
            mergeDidactic(original, other, "Letture", chapter.id, target.id, true)
        }
        val outline = original.copy(chapters = listOf(chapter.copy(units = listOf(target.copy(activities = emptyList())))))
        for (scope in listOf("Capitolo", "Tappa")) {
            assertFailsWith<IllegalArgumentException> {
                mergeDidactic(outline, other, scope, chapter.id, target.id, true)
            }
        }
    }

    @Test fun operatorsArePartOfTheQuestion() {
        assertNotEquals(questionKey("Quanto fa 8 + 2?"), questionKey("Quanto fa 8 − 2?"))
        assertEquals(questionKey("Quanto fa 8 + 2?"), questionKey("quanto   fa 8 + 2 !"))
        assertNotEquals(questionKey("È maggiore di 1,5?"), questionKey("È maggiore di 15?"))
    }
}
