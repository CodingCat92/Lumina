package it.lumina.domain

import kotlinx.serialization.Serializable

@Serializable
enum class EncounterPlacement(val label: String) {
    NONE("Nessuno scontro"), ADVENTURE("Fine dell’avventura"),
    CHAPTER("Fine di ogni capitolo"), UNIT("Fine di ogni tappa")
}

/** Only the teacher selects fights. Their placement and rewards are never part
 * of the generation prompt or accepted from the generated index. */
private fun Adventure.withEncounters(spec: ScriptSpec): Adventure {
    var next = 0
    fun encounter() = EncounterConfig(boss = spec.encounterBoss ?: (next++ % bestiary.size))
    return when (spec.encounterPlacement) {
        EncounterPlacement.NONE -> this
        EncounterPlacement.ADVENTURE -> copy(encounter = encounter())
        EncounterPlacement.CHAPTER -> copy(chapters = chapters.map { it.copy(encounter = encounter()) })
        EncounterPlacement.UNIT -> copy(chapters = chapters.map { chapter ->
            chapter.copy(units = chapter.units.map { it.copy(encounter = encounter()) })
        })
    }
}

/** An accepted index fixes the order and local IDs. Only a fully checked step changes the draft. */
@Serializable
@ConsistentCopyVisibility
data class AdventurePlan private constructor(
    val spec: ScriptSpec,
    val id: String,
    val draft: Adventure? = null,
    val completed: Int = 0
) {
    val total get() = spec.chapters * spec.units
    val done get() = completed == total
    private val chapterIndex get() = completed / spec.units
    private val unitIndex get() = completed % spec.units
    val label: String get() = when {
        done -> "Avventura completa"
        draft == null -> "Indice dell’avventura"
        else -> "Capitolo ${chapterIndex+1} · Tappa ${unitIndex+1} · ${draft.chapters[chapterIndex].units[unitIndex].title}"
    }

    companion object {
        fun start(spec: ScriptSpec): AdventurePlan {
            require(spec.scope == "Avventura") { "Seleziona l’ambito Avventura." }
            require(spec.encounterBoss == null || spec.encounterBoss in bestiary.indices) {
                "Seleziona un avversario del bestiario."
            }
            require(spec.chapters.toLong() * spec.units <= Int.MAX_VALUE) { "Riduci il numero di capitoli o tappe." }
            spec.prompt() // Validate the reading and quiz settings before requesting even the index.
            return AdventurePlan(spec, newId()).also { it.prompt() }
        }
    }

    private fun stepSpec(): ScriptSpec {
        require(!done) { "Tutte le tappe sono già complete." }
        return if (draft == null) spec.copy(scope = "Indice", adventures = 1)
        else spec.copy(scope = "Tappa", reviewEvery = 0)
    }

    fun prompt(): String {
        val step = stepSpec()
        val request = if (draft == null) {
            val instructions = buildString {
                appendLine("Progetto guidato di Lumina · Fase 1 di 2. Questa risposta prepara solo l’indice della singola avventura.")
                appendLine("Nella fase 2 Lumina chiederà le $total tappe una alla volta. In questa risposta fermati dopo la chiusura dell’indice.")
                appendLine("Usa titoli distinti per identificare le tappe. Inserisci sempre un @AMBIENTE e una @NARRAZIONE prima delle tappe di ciascun capitolo.")
                if (!spec.relic) appendLine("Ometti @RELIQUIA.")
            }
            instructions + step.prompt()
        } else {
            "Progetto guidato di Lumina · Fase 2 di 2. L’indice è già approvato. Sviluppa la tappa ${completed + 1} di $total. " +
                "Non ripetere l’indice né le altre tappe.\n" + step.prompt(context(draft))
        }
        require(request.toByteArray(Charsets.UTF_8).size < 64_000) {
            "La richiesta supera il limite di 64.000 byte. Accorcia le istruzioni o i titoli."
        }
        return request
    }

    private fun context(course: Adventure): String = buildString {
        // Bound both the number of excerpts and their size, even in a very long adventure.
        val chapter = course.chapters[chapterIndex]
        val target = chapter.units[unitIndex]
        appendLine("Avventura ${course.subject.take(120)} / ${course.title.take(180)}")
        appendLine("Capitoli vicini in ordine:")
        for (i in maxOf(0, chapterIndex-5)..minOf(course.chapters.lastIndex, chapterIndex+5)) {
            appendLine("${i+1}. ${course.chapters[i].title.take(150)}")
        }
        appendLine("Capitolo ${chapterIndex+1} di ${spec.chapters} · ${chapter.title.take(220)}")
        appendLine("Ambiente ${chapter.setting.take(120)} · ${chapter.narrative.take(600)}")
        appendLine("Argomenti delle tappe vicine nel capitolo:")
        for (i in maxOf(0, unitIndex-6)..minOf(chapter.units.lastIndex, unitIndex+6)) {
            appendLine("${i+1}. ${chapter.units[i].title.take(150)}")
        }
        if (completed > 0) {
            appendLine("Riepilogo delle tappe già svolte:")
            for (i in maxOf(0, completed-3) until completed) {
                val previous = course.chapters[i/spec.units].units[i%spec.units]
                appendLine(previous.title.take(150))
                previous.activities.asSequence().filter { it.type == ActivityType.TEXT }.take(3).forEach {
                    appendLine("${it.prompt.take(100)} · ${it.body.take(350)}")
                }
            }
        }
        chapter.concepts.takeLast(8).forEach { appendLine("Già introdotto · ${it.title.take(100)} | ${it.definition.take(160)}") }
        appendLine("Tappa ${unitIndex+1} di ${spec.units}, posizione ${completed+1} di $total nell’avventura.")
        if (completed > 0 && spec.reviewEvery > 0 && (completed+1) % spec.reviewEvery == 0) {
            appendLine("Tappa di ripasso. Usa solo argomenti già trattati, con nuove domande.")
        }
        appendLine("Non anticipare le tappe successive. Dopo @LUMINA 2 scrivi esattamente questa riga:")
        append("@TAPPA ${target.title}")
    }

    fun preview(text: String): GuidedPreview {
        var scan: GuidedScan? = null
        return try {
            val next = checked(text) { scan = it }
            GuidedPreview(scan, next, null)
        } catch (e: IllegalArgumentException) {
            GuidedPreview(scan, null, e.message ?: "Controlla la struttura della risposta.")
        }
    }

    fun accept(text: String): AdventurePlan = checked(text, null)

    private fun checked(text: String, inspect: ((GuidedScan) -> Unit)?): AdventurePlan {
        val step = stepSpec()
        val doc = LuminaScript.parse(text, step, strictStep = true, inspect = inspect)
        val review = ScriptReviewEngine.check(doc, step, includeReadingLength = false)
        require(review.issues.isEmpty()) {
            review.issues.take(4).joinToString("\n") { "${it.place} · ${it.reason}" }
        }
        val incoming = doc.adventures.single()
        if (draft == null) {
            require((incoming.relic != null) == spec.relic) {
                if (spec.relic) "Manca @RELIQUIA dopo il titolo dell’avventura." else "Rimuovi @RELIQUIA dall’indice."
            }
            incoming.chapters.forEachIndexed { index, chapter ->
                require(chapter.setting.isNotBlank() && chapter.narrative.isNotBlank()) {
                    "Capitolo ${index+1} · inserisci @AMBIENTE e @NARRAZIONE prima delle tappe."
                }
            }
            return copy(draft = incoming.withEncounters(spec))
        }

        val chapter = draft.chapters[chapterIndex]
        val target = chapter.units[unitIndex]
        val source = incoming.chapters.single()
        val unit = source.units.single()
        fun title(value: String) = value.trim().replace(Regex("""\s+"""), " ")
        require(title(unit.title).equals(title(target.title), ignoreCase = true)) {
            "Tappa errata. Scrivi @TAPPA ${target.title}."
        }
        if (spec.multiplayer) {
            val quizzes = unit.activities.filter { it.type in AiAuthoring.quizTypes }
            quizzes.chunked(2).forEachIndexed { i, pair ->
                require(pair[0].type == pair[1].type && pair[0].difficulty == pair[1].difficulty &&
                    pair[0].concepts == pair[1].concepts) {
                    "Coppia ${i+1} · i due quiz devono avere la stessa tipologia, difficoltà e concetto."
                }
            }
        }
        val normalized = incoming.copy(chapters = listOf(source.copy(units = listOf(unit.copy(title = target.title)))))
        val merged = mergeScript(draft, normalized, "Tappa", chapter.id, target.id, replace = true)
        val next = copy(draft = merged, completed = completed + 1)
        if (next.done) {
            val problems = Validator.adventure(merged)
            require(problems.isEmpty()) { problems.take(4).joinToString("\n") }
        }
        return next
    }
}
