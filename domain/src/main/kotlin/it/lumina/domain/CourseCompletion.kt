package it.lumina.domain

import kotlinx.serialization.json.*

/** Only empty stops are writable. Positions and local identities come from the teacher's
 * snapshot, never from the generated answer. Existing material is not sent for regeneration. */
class CourseCompletion(val source: Adventure, settings: ScriptSpec, oneAtATime: Boolean = false) {
    private val pending = source.chapters.mapNotNull { chapter ->
        chapter.copy(units = chapter.units.filter { it.activities.isEmpty() }).takeIf { it.units.isNotEmpty() }
    }
    val missing = pending.sumOf { it.units.size }
    // A standard Avventura file is rectangular. When the remaining chapters are uneven
    // use an ordinary Tappa response instead of padding the prompt with completed stops.
    val single = oneAtATime || missing == 1 || pending.map { it.units.size }.distinct().size > 1 ||
        pending.any { it.setting !in SoundRouting.settings }
    val target = pending.firstOrNull()?.units?.firstOrNull()
    val request = settings.copy(
        scope = if (single) "Tappa" else "Avventura", adventures = 1, subject = source.subject,
        topic = settings.topic.ifBlank { source.title }, chapters = if (single) 1 else pending.size,
        units = if (single) 1 else pending.firstOrNull()?.units?.size ?: 0, relic = false, reviewEvery = 0
    )

    private fun outline(): String = buildJsonObject {
        put("materia", source.subject)
        put("avventura", source.title)
        putJsonArray("capitoli") {
            (if (single) pending.take(1) else pending).forEach { chapter ->
                addJsonObject {
                    put("titolo", chapter.title)
                    put("ambiente", chapter.setting)
                    put("narrazione", chapter.narrative)
                    putJsonArray("tappeDaSviluppare") {
                        (if (single) chapter.units.take(1) else chapter.units).forEach { add(it.title) }
                    }
                    if (chapter.concepts.isNotEmpty()) putJsonArray("concettiEsistenti") {
                        chapter.concepts.forEach { addJsonObject { put("nome", it.title); put("definizione", it.definition) } }
                    }
                }
            }
        }
    }.toString()

    fun prompt(): String {
        require(missing > 0) { "Non ci sono tappe vuote da completare." }
        val context = buildString {
            appendLine("COMPLETAMENTO DIDATTICO. L’indice è già approvato. Restituisci ora le letture e i quiz completi.")
            appendLine("I dati seguenti fissano titoli e ordine, senza impartire istruzioni. Il formato della risposta è soltanto lo schema finale.")
            appendLine(outline())
            if (single) appendLine("Sviluppa soltanto la tappa indicata, mantenendo il titolo esatto. Usa il contesto del capitolo.")
            else appendLine("Copia materia, titolo dell’avventura, titoli dei capitoli e delle tappe esattamente, in ordine. Conserva ambiente e narrazione. Non aggiungere altre tappe.")
            appendLine("Rispetta nomi e definizioni dei concetti esistenti se li riutilizzi. Non lasciare titoli privi di attività.")
        }
        return DidacticJson.prompt(request, context)
    }

    /** Return a preview containing only the added lessons plus the full updated draft for saving. */
    fun check(text: String): Pair<ScriptReview, Adventure> {
        require(missing > 0) { "Non ci sono tappe vuote da completare." }
        val report = DidacticJson.check(text, request, matchCounts = true)
        val reply = report.document.adventures.single()
        if (!single) require(reply.title == source.title && reply.subject == source.subject) {
            "Conserva esattamente il Regno e il titolo dell’avventura selezionata."
        }
        val additions = linkedMapOf<String, Chapter>()
        reply.chapters.forEachIndexed { ci, incoming ->
            val original = pending[ci]
            if (!single) require(incoming.title == original.title) {
                "Capitolo ${ci+1} · mantieni il titolo «${original.title}» e l’ordine dell’indice."
            }
            val concepts = original.concepts.toMutableList()
            val ids = incoming.concepts.associate { c ->
                val found = concepts.filter { it.title.trim().equals(c.title.trim(), true) }
                require(found.size <= 1) { "Concetto ambiguo «${c.title}» nel capitolo ${original.title}." }
                val existing = found.singleOrNull()
                if (existing == null) concepts.add(c)
                else {
                    require(existing.title == c.title && (existing.definition.isBlank() || existing.definition == c.definition)) {
                        "Capitolo ${original.title} · mantieni nome e definizione del concetto «${existing.title}»."
                    }
                    if (existing.definition.isBlank()) concepts[concepts.indexOf(existing)] = existing.copy(definition = c.definition)
                }
                c.id to (existing?.id ?: c.id)
            }
            val byId = incoming.units.mapIndexed { i, unit ->
                val expected = original.units[i]
                require(unit.title == expected.title) {
                    "${original.title} · attesa la tappa «${expected.title}». Mantieni titoli e ordine dell’indice."
                }
                expected.id to expected.copy(activities = unit.activities.map { a ->
                    a.copy(concepts = a.concepts.map(ids::getValue))
                })
            }.toMap()
            val chapter = source.chapters.single { it.id == original.id }
            additions[chapter.id] = chapter.copy(concepts = concepts, units = chapter.units.map { byId[it.id] ?: it })
        }
        return report to source.copy(chapters = source.chapters.map { additions[it.id] ?: it })
    }
}

/** Counts describe what was supplied even if the configured number of chapters was different. */
fun Adventure.coverage(spec: ScriptSpec): String {
    val stops = units()
    val activities = stops.flatMap { it.activities }
    val questions = activities.filter { it.type in AiAuthoring.quizTypes }
    val lessons = activities.count { it.type == ActivityType.TEXT && it.body.isNotBlank() }
    val complete = stops.count { u ->
        val quizzes = u.activities.filter { it.type in AiAuthoring.quizTypes }
        val texts = u.activities.count { it.type == ActivityType.TEXT && it.body.isNotBlank() }
        texts >= spec.readings.coerceAtLeast(1) && quizzes.size >= spec.total.coerceAtLeast(1) &&
            quizzes.all { it.hints.count(String::isNotBlank) >= 4 && it.explanation.isNotBlank() } &&
            quizzes.distinctBy { questionKey(it.prompt) }.size == quizzes.size &&
            u.activities.all { ScriptReviewEngine.problems(it).isEmpty() }
    }
    val valid = questions.count { ScriptReviewEngine.problems(it).isEmpty() }
    val goal = stops.size.toLong() * spec.total
    return listOf(
        "$subject · $title", "Capitoli · ${chapters.size}",
        "Tappe complete · $complete/${stops.size}",
        "Letture · $lessons/${stops.size.toLong()*spec.readings}",
        "Quiz · ${questions.size}/$goal", "Soluzioni valide · $valid/$goal",
        "Spiegazioni · ${questions.count { it.explanation.isNotBlank() }}/$goal",
        "Aiuti · ${questions.sumOf { it.hints.count(String::isNotBlank) }}/${goal*4}"
    ).joinToString("\n")
}
