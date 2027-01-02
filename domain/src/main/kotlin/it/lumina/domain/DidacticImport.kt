package it.lumina.domain

import kotlinx.serialization.json.*

/** Only called after structural validation. Map names and 1-based positions to fresh internal
 * IDs, checking references within each tappa before the teacher can preview any of the file. */
internal class DidacticImport(
    private val spec: ScriptSpec, private val matchCounts: Boolean, private val readingConcepts: Set<String>?
) {
    private fun JsonObject.text(name: String) = getValue(name).jsonPrimitive.content
    private fun JsonObject.list(name: String) = getValue(name).jsonArray
    private fun JsonObject.strings(name: String) = list(name).map { it.jsonPrimitive.content }

    fun convert(root: JsonObject): List<Adventure> {
        if (spec.partial) {
            val part = if (spec.scope == "Capitolo") chapter(root.getValue("capitolo").jsonObject, "$.capitolo")
            else {
                val concepts = linkedMapOf<String, Concept>()
                val unit = if (spec.fragment) unit(root, "$", concepts)
                    else unit(root.getValue("tappa").jsonObject, "$.tappa", concepts)
                Chapter(title = spec.scope, units = listOf(unit), concepts = concepts.values.toList())
            }
            return listOf(Adventure(title = part.units.singleOrNull()?.title ?: part.title,
                subject = spec.subject.ifBlank { "Destinazione selezionata" }, chapters = listOf(part)))
        }
        return root.list("avventure").mapIndexed { index, item ->
            val adventure = item.jsonObject
            val path = "$.avventure[$index]"
            val chapters = adventure.list("capitoli").mapIndexed { i, c -> chapter(c.jsonObject, "$path.capitoli[$i]") }
            val relic = adventure["reliquia"]?.jsonObject?.let {
                Relic(it.text("titolo"), it.text("storia"), stat = Treasury.stats.indexOf(it.text("caratteristica")))
            }
            Adventure(title = adventure.text("titolo"), subject = root.text("materia"), chapters = chapters, relic = relic)
        }
    }

    private fun chapter(obj: JsonObject, path: String): Chapter {
        val concepts = linkedMapOf<String, Concept>()
        val units = obj.list("tappe").mapIndexed { index, u -> unit(u.jsonObject, "$path.tappe[$index]", concepts) }
        return Chapter(title = obj.text("titolo"), setting = obj.text("ambiente"),
            narrative = obj.text("narrazione"), concepts = concepts.values.toList(), units = units)
    }

    private fun unit(obj: JsonObject, path: String, concepts: MutableMap<String, Concept>): UnitContent {
        val title = if (spec.fragment) spec.scope else obj.text("titolo")
        if (spec.index) return UnitContent(title = title)
        val available = mutableSetOf<String>()
        val readings = obj["letture"]?.jsonArray.orEmpty().mapIndexed { index, value ->
            val reading = value.jsonObject
            val name = reading.text("concetto")
            val definition = reading.text("definizione")
            val concept = concepts.getOrPut(name.trim().lowercase()) { Concept(title = name, definition = definition) }
            require(concept.title == name && concept.definition == definition) {
                "$path.letture[$index].concetto · usa lo stesso nome e la stessa definizione già indicati nel capitolo."
            }
            available.add(name)
            Activity(type = ActivityType.TEXT, title = reading.text("titolo"), prompt = reading.text("titolo"),
                body = reading.text("testo"), concepts = listOf(concept.id), reviewable = false,
                readingTarget = spec.length, readingTargetLines = spec.lines)
        }
        if (spec.scope == "Quiz") {
            require(!readingConcepts.isNullOrEmpty()) { "$path.quiz · seleziona prima una tappa con letture collegate a concetti." }
            available.addAll(readingConcepts)
        }
        val seen = hashSetOf<String>()
        val quizzes = obj["quiz"]?.jsonArray.orEmpty().mapIndexed { index, value ->
            val q = value.jsonObject
            val where = "$path.quiz[$index]"
            val name = q.text("concetto")
            require(name in available) { "$where.concetto · copia il nome esatto di un concetto delle letture di questa tappa." }
            val concept = concepts.getOrPut(name.trim().lowercase()) { Concept(title = name) }
            val activity = quiz(q, where, q.text("domanda"), concept.id)
            require(seen.add(questionKey(activity))) {
                "$where.domanda · la domanda è già presente nella tappa."
            }
            activity
        }
        if (quizzes.isNotEmpty()) checkSeries(quizzes, path)
        return UnitContent(title = title, activities = readings + quizzes)
    }

    private fun quiz(q: JsonObject, path: String, prompt: String, concept: String): Activity {
        val type = when (q.text("tipo")) {
            "SINGOLA" -> ActivityType.SINGLE
            "MULTIPLA" -> ActivityType.MULTIPLE
            "VERO_FALSO" -> ActivityType.TRUE_FALSE
            "ABBINAMENTO" -> ActivityType.MATCH
            else -> throw IllegalArgumentException("$path.tipo · tipologia di quiz sconosciuta.")
        }
        if (type == ActivityType.MATCH) {
            val pairs = q.list("coppie").map { pair ->
                Option(text = pair.jsonObject.text("termine").trim(), match = pair.jsonObject.text("associato").trim())
            }
            val activity = Activity(type = type, title = prompt, prompt = prompt, options = pairs, answers = pairs.map { it.match },
                explanation = q.text("spiegazione"), hints = q.strings("aiuti"), concepts = listOf(concept),
                difficulty = q.getValue("difficolta").jsonPrimitive.int)
            val errors = Validator.activity(activity)
            require(errors.isEmpty()) { "$path.coppie · ${errors.first()}" }
            return activity
        }
        val options = q.strings("opzioni").map { Option(text = it) }
        require(options.distinctBy { it.text.trim().lowercase() }.size == options.size) {
            "$path.opzioni · sostituisci le alternative duplicate."
        }
        val answers = q.list("soluzioni").mapIndexed { i, a ->
            val n = a.jsonPrimitive.int
            require(n in 1..options.size) { "$path.soluzioni[$i] · indica una posizione da 1 a ${options.size}." }
            options[n - 1].id
        }
        require(answers.size < options.size) { "$path.soluzioni · lascia almeno un’alternativa errata." }
        return Activity(type = type, title = prompt, prompt = prompt, options = options, answers = answers,
            explanation = q.text("spiegazione"), hints = q.strings("aiuti"), concepts = listOf(concept),
            difficulty = q.getValue("difficolta").jsonPrimitive.int)
    }

    private fun checkSeries(quizzes: List<Activity>, path: String) {
        if (matchCounts && spec.mix) {
            spec.distribution.forEach { (type, n) ->
                val found = quizzes.count { it.type == type }
                require(found == n * spec.multiplier) {
                    "$path.quiz · ${type.title}, richiesti ${n * spec.multiplier}, trovati $found."
                }
            }
        }
        if (spec.multiplayer) {
            require(quizzes.size % 2 == 0) { "$path.quiz · completa l’ultima coppia per il multiplayer." }
            for (i in quizzes.indices step 2) {
                val a = quizzes[i]
                val b = quizzes[i + 1]
                require(a.type == b.type && a.difficulty == b.difficulty && a.concepts == b.concepts) {
                    "$path.quiz[${i + 1}] · usa lo stesso tipo, concetto e difficoltà della domanda precedente per la coppia multiplayer."
                }
            }
        }
    }
}
