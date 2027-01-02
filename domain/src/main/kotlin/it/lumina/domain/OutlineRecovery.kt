package it.lumina.domain

import kotlinx.serialization.json.JsonPrimitive

/**
 * Recognises a single, intact outline for the teacher's explicit recovery flow.
 * Never treats a failed activity, a truncated response or a complete course as an outline.
 */
object OutlineRecovery {
    private val inlineStart = Regex("""^@LUMINA\s+2\s+@REGNO\s""", RegexOption.IGNORE_CASE)
    private val marker = Regex("""\s@(\S*)""")
    private val outlineTags = setOf("REGNO", "AVVENTURA", "RELIQUIA", "CAPITOLO", "AMBIENTE",
        "NARRAZIONE", "TAPPA", "FINE_TAPPA", "FINE_CAPITOLO", "FINE_AVVENTURA", "FINE_REGNO", "FINE_LUMINA")

    /** Some assistants flatten an entire index into one paragraph. Never split lessons or JSON. */
    fun expandInlineIndex(text: String): String {
        if (text.length > LuminaScript.LIMIT || !inlineStart.containsMatchIn(text) ||
            '\n' in text || '\r' in text || !text.endsWith("@FINE_LUMINA", ignoreCase = true)) return text
        if (marker.findAll(text).any { it.groupValues[1].uppercase() !in outlineTags }) return text
        return marker.replace(text) { "\n@" + it.groupValues[1] }
    }

    fun detect(text: String, spec: ScriptSpec): Adventure? {
        if (spec.partial || text.length > LuminaScript.LIMIT || '\u0000' in text) return null
        val courseSpec = spec.copy(scope = "Avventura")
        return try {
            val course = when (text.firstOrNull { !it.isWhitespace() && it != '\uFEFF' }) {
                '{' -> json(text, courseSpec)
                '@', '`' -> LuminaScript.read(text, spec.copy(scope = "Indice"), strictStep = true)
                    .adventures.singleOrNull()
                else -> null
            } ?: return null
            if (course.units().none { it.activities.isEmpty() }) return null
            if (course.chapters.distinctBy { it.title.trim().lowercase() }.size != course.chapters.size) return null
            if (course.chapters.any { chapter ->
                    chapter.setting !in SoundRouting.settings || chapter.narrative.isBlank() ||
                        chapter.units.distinctBy { it.title.trim().lowercase() }.size != chapter.units.size ||
                        !intact(chapter, spec.multiplayer)
                }) return null
            val review = ScriptReviewEngine.check(ScriptDocument(listOf(course)), courseSpec, includeReadingLength = false)
            course.takeUnless { review.issues.any { it.error } }
        } catch (_: IllegalArgumentException) {
            null // Let the normal importer expose the original diagnostic.
        }
    }

    private fun json(text: String, spec: ScriptSpec): Adventure? {
        val root = StrictJsonReader.read(text)
        val scope = when (root["ambito"]) {
            JsonPrimitive("Indice") -> "Indice"
            JsonPrimitive("Avventura") -> "Avventura"
            else -> return null
        }
        val request = spec.copy(scope = scope)
        didacticContract(request, matchCounts = false, allowEmptyUnits = true).check(root, "$")
        return DidacticImport(request, matchCounts = false, readingConcepts = null).convert(root).singleOrNull()
    }

    /** Empty stops are the only gap recovery may accept. Keep all existing activities or reject. */
    private fun intact(chapter: Chapter, multiplayer: Boolean): Boolean {
        val defined = chapter.concepts.filter { it.definition.isNotBlank() }.mapTo(hashSetOf()) { it.id }
        return chapter.units.all { unit ->
            if (unit.activities.isEmpty()) return@all true
            val readings = unit.activities.takeWhile { it.type == ActivityType.TEXT }
            val questions = unit.activities.drop(readings.size)
            val introduced = readings.flatMapTo(hashSetOf()) { it.concepts }
            readings.isNotEmpty() && questions.isNotEmpty() &&
                readings.all { it.concepts.isNotEmpty() && it.concepts.all(defined::contains) } &&
                questions.all { q ->
                    q.type in AiAuthoring.quizTypes && q.hints.filter(String::isNotBlank).distinct().size == 4 &&
                        q.explanation.isNotBlank() && (q.type == ActivityType.MATCH || q.answers.size < q.options.size) &&
                        q.concepts.isNotEmpty() && q.concepts.all(introduced::contains)
                } && (!multiplayer || questions.chunked(2).all { pair ->
                    pair.size == 2 && pair[0].type == pair[1].type && pair[0].difficulty == pair[1].difficulty &&
                        pair[0].concepts == pair[1].concepts
                })
        }
    }
}
