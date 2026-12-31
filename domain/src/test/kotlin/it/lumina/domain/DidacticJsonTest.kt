package it.lumina.domain

import kotlinx.serialization.json.*
import kotlin.test.*

class DidacticJsonTest {
    private val source: String = requireNotNull(javaClass.getResourceAsStream("/Manzoni.json"))
        .bufferedReader().use { it.readText() }
    private val spec = ScriptSpec()
    private val root: JsonObject = Json.parseToJsonElement(source).jsonObject
    private val chapter: JsonObject = root.getValue("avventure").jsonArray.single().jsonObject
        .getValue("capitoli").jsonArray.single().jsonObject
    private val units: JsonArray = chapter.getValue("tappe").jsonArray
    private val questions: List<JsonObject> = units.first().jsonObject.getValue("quiz").jsonArray.map { it.jsonObject }
    private val single: JsonObject = questions.first()
    private val multiple: JsonObject = questions.single { it.getValue("tipo").jsonPrimitive.content == "MULTIPLA" }
    private val binary: JsonObject = questions.single { it.getValue("tipo").jsonPrimitive.content == "VERO_FALSO" }

    // Change a single JSON object, keeping every sibling and the surrounding syntax intact.
    private fun change(target: JsonObject, edit: MutableMap<String, JsonElement>.() -> Unit): String {
        val updated = JsonObject(target.toMutableMap().apply(edit))
        val modified = root.toString().replaceFirst(target.toString(), updated.toString())
        assertNotEquals(root.toString(), modified)
        return modified
    }

    private fun reject(input: String, request: ScriptSpec = spec, matchCounts: Boolean = true): String {
        val error = assertFailsWith<IllegalArgumentException> { DidacticJson.check(input, request, matchCounts) }
        return error.message.orEmpty().also { assertTrue(it.isNotBlank()) }
    }

    @Test fun manzoniBecomesACompleteEditableAdventure() {
        val report = DidacticJson.check(source, spec)
        assertFalse(report.structural)
        assertTrue(report.invalidIds.isEmpty())
        val course = report.validDrafts().single()
        assertTrue(Validator.adventure(course).isEmpty())
        assertEquals("Italiano", course.subject)
        val chapter = course.chapters.single()
        assertEquals("Biblioteca arcana", chapter.setting)
        assertTrue(chapter.narrative.isNotBlank())
        assertEquals(6, chapter.concepts.size)
        assertEquals(3, chapter.units.size)
        val concepts = chapter.concepts.associateBy { it.id }
        for (unit in chapter.units) {
            assertEquals(7, unit.activities.size)
            val readings = unit.activities.take(2)
            val quizzes = unit.activities.drop(2)
            assertTrue(readings.all { it.type == ActivityType.TEXT && AiAuthoring.words(it.body) == 100 })
            val introduced = readings.map { it.concepts.single() }
            assertTrue(introduced.all { concepts.getValue(it).definition.isNotBlank() })
            assertEquals(3, quizzes.count { it.type == ActivityType.SINGLE })
            assertEquals(1, quizzes.count { it.type == ActivityType.MULTIPLE })
            assertEquals(1, quizzes.count { it.type == ActivityType.TRUE_FALSE })
            assertTrue(quizzes.all { it.concepts.single() in introduced && it.explanation.isNotBlank() && it.hints.size == 4 })
        }
        assertTrue(course.activities().first().body.contains("\n\n"))
    }

    @Test fun answersAreOneBasedAndMappedToFreshIds() {
        fun Adventure.ids() = listOf(id) + chapters.map { it.id } + units().map { it.id } +
            chapters.flatMap { it.concepts }.map { it.id } + activities().map { it.id } +
            activities().flatMap { quiz -> quiz.options.map { it.id } }
        val course = DidacticJson.check(source, spec).validDrafts().single()
        val second = DidacticJson.check(source, spec).validDrafts().single()
        assertTrue(course.ids().intersect(second.ids().toSet()).isEmpty())
        val quizzes = course.units().first().activities.drop(2)
        val first = quizzes.first()
        assertEquals("1827", first.options.single { it.id in first.answers }.text)
        assertEquals(false, Evaluator.check(first, listOf(first.options.first().id)).correct)
        val binary = quizzes.single { it.type == ActivityType.TRUE_FALSE }
        assertEquals("Falso", binary.options.single { it.id in binary.answers }.text)
        val multi = quizzes.single { it.type == ActivityType.MULTIPLE }
        assertEquals(true, Evaluator.check(multi, listOf(multi.options.last().id, multi.options.first().id)).correct)
        assertEquals(false, Evaluator.check(multi, listOf(multi.options.first().id)).correct)
    }

    @Test fun malformedAndLegacyInputsAreNeverReinterpreted() {
        reject(source.trimEnd().dropLast(1))
        reject("```json\n$source\n```")
        reject("""{"formato":"lumina-didattica-1","formato":"lumina-didattica-1","ambito":"Avventura","materia":"Italiano","avventure":${root.getValue("avventure")}}""")
        reject(change(root) { this["formato"] = JsonPrimitive("lumina-didattica-2") })
        reject(change(root) { this["ambito"] = JsonPrimitive("Indice") })
        reject("""{"format":"lumina-authoring-1","adventures":[]}""")
        reject("@LUMINA 2\n@FINE_LUMINA")
    }

    @Test fun fieldsMustBeCompleteKnownAndTyped() {
        reject(change(root) { this["regole"] = JsonObject(emptyMap()) })
        reject(change(chapter) { remove("narrazione") })
        reject(change(single) { this["xp"] = JsonPrimitive(300) })
        reject(change(single) { this["domanda"] = JsonPrimitive("   ") })
        reject(change(single) { this["tipo"] = JsonPrimitive("APERTA") })
        reject(change(single) { this["difficolta"] = JsonPrimitive("1") })
        reject(change(single) { this["difficolta"] = JsonPrimitive(4) })
        reject(change(single) { this["spiegazione"] = JsonNull })
        reject(change(single) { this["concetto"] = JsonPrimitive("Nucleo mai definito") })
        reject(change(single) { this["aiuti"] = JsonArray(getValue("aiuti").jsonArray.dropLast(1)) })
    }

    @Test fun ambiguousOptionsAndInvalidAnswersAreRejected() {
        fun badAnswers(question: JsonObject, array: String) {
            reject(change(question) { this["soluzioni"] = Json.parseToJsonElement(array) })
        }
        for (a in listOf("[]", "[0]", "[5]", "[1,2]", """["3"]""", "[true]")) badAnswers(single, a)
        for (a in listOf("[1]", "[1,1,4]", "[1,2,3,4]")) badAnswers(multiple, a)
        badAnswers(binary, "[1,2]")
        reject(change(single) { this["soluzioni"] = Json.parseToJsonElement("[5]") }, matchCounts = false)
        reject(change(multiple) { this["soluzioni"] = Json.parseToJsonElement("[1,2,3,4]") }, matchCounts = false)
        reject(change(binary) { this["opzioni"] = Json.parseToJsonElement("""["Sì","No"]""") })
        reject(change(single) { this["opzioni"] = Json.parseToJsonElement("""["a","b","a","d"]""") })
    }

    @Test fun noPartialDraftWhenLastQuestionIsInvalid() {
        val last = units.last().jsonObject.getValue("quiz").jsonArray.last().jsonObject
        val input = change(last) { remove("soluzioni") }
        val message = reject(input)
        assertTrue("avventure[0].capitoli[0].tappe[2].quiz[4].soluzioni" in message, message)
        reject(input, matchCounts = false)
    }

    @Test fun settingsApplyToEveryUnitAndReadingLengthRemainsAdvisory() {
        reject(source, spec.copy(units = 4))
        reject(source, spec.copy(quizzes = 6))
        reject(source, spec.copy(readings = 1))
        reject(source, spec.copy(alternatives = 3))
        reject(source, spec.copy(mix = true, single = 2, multiple = 2))
        val report = DidacticJson.check(source, spec.copy(mix = true, length = 30))
        assertEquals(6, report.validDrafts().single().activities().count {
            it.type == ActivityType.TEXT && AiAuthoring.words(it.body) == 100
        })
        val external = DidacticJson.check(source, spec.copy(units = 4, quizzes = 2), matchCounts = false)
        assertEquals(21, external.validDrafts().single().activities().size)
    }

    @Test fun promptAndSchemaRequestTheSameVersion() {
        val request = spec.copy(subject = "Italiano", topic = "Manzoni e il romanzo storico")
        val prompt = DidacticJson.prompt(request)
        val schema = Json.parseToJsonElement(DidacticJson.schema(request)).jsonObject
        assertEquals(schema, Json.parseToJsonElement(prompt.lineSequence().last()))
        assertTrue(prompt.contains(request.topic))
        assertTrue(prompt.contains("lumina-didattica-1"))
        assertTrue(schema.toString().contains("lumina-didattica-1"))
        assertEquals(JsonPrimitive(false), schema["additionalProperties"])
        assertFalse(prompt.contains("Mai JSON"))
        assertFalse(prompt.contains("@LUMINA 2"))
    }
}
