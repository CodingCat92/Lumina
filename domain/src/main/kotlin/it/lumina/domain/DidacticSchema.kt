package it.lumina.domain

import kotlinx.serialization.json.*

/** Each shape describes and checks the same field. Only local code creates shapes.
 * We never evaluate a schema or fetch references supplied in an AI document. */
internal class DidacticShape(val schema: JsonObject, val check: (JsonElement, String) -> Unit)

private fun fields(fields: Map<String, DidacticShape>) = DidacticShape(buildJsonObject {
    put("type", "object")
    put("additionalProperties", false)
    putJsonArray("required") { fields.keys.forEach { add(it) } }
    putJsonObject("properties") { fields.forEach { (name, field) -> put(name, field.schema) } }
}) { value, path ->
    require(value is JsonObject) { "$path · atteso un oggetto JSON." }
    for (name in value.keys) require(name in fields) { "$path.$name · campo non previsto. Rimuovilo." }
    fields.forEach { (name, field) ->
        val item = requireNotNull(value[name]) { "$path.$name · manca il campo obbligatorio." }
        field.check(item, "$path.$name")
    }
}

private fun fields(vararg values: Pair<String, DidacticShape>) = fields(mapOf(*values))

private fun words(choices: List<String> = emptyList()) = DidacticShape(buildJsonObject {
    put("type", "string")
    when (choices.size) {
        0 -> put("pattern", "\\S")
        1 -> put("const", choices.first())
        else -> putJsonArray("enum") { choices.forEach { add(it) } }
    }
}) { value, path ->
    require(value is JsonPrimitive && value.isString && value.content.isNotBlank() && '\u0000' !in value.content) {
        "$path · serve una stringa di testo non vuota, senza caratteri nulli."
    }
    require(choices.isEmpty() || value.content in choices) {
        "$path · usa esattamente uno dei valori ammessi (${choices.joinToString()})."
    }
}

private fun positive(maximum: Int?) = DidacticShape(buildJsonObject {
    put("type", "integer")
    put("minimum", 1)
    if (maximum != null) put("maximum", maximum)
}) { value, path ->
    val n = (value as? JsonPrimitive)?.takeUnless { it.isString }?.content?.toIntOrNull()
    require(n != null && n > 0 && (maximum == null || n <= maximum)) {
        "$path · usa un numero intero senza virgolette da 1" + (maximum?.let { " a $it" } ?: " in poi") + "."
    }
}

private fun items(item: DidacticShape, min: Int = 1, max: Int? = null, unique: Boolean = false) =
    DidacticShape(buildJsonObject {
        put("type", "array")
        put("minItems", min)
        if (max != null) put("maxItems", max)
        if (unique) put("uniqueItems", true)
        put("items", item.schema)
    }) { value, path ->
        require(value is JsonArray) { "$path · atteso un elenco tra parentesi quadre." }
        require(value.size >= min && (max == null || value.size <= max)) {
            val expected = when (max) {
                null -> "almeno $min"
                min -> "$min"
                else -> "da $min a $max"
            }
            "$path · elementi richiesti $expected, trovati ${value.size}."
        }
        val seen = if (unique) hashSetOf<JsonElement>() else null
        value.forEachIndexed { index, child ->
            item.check(child, "$path[$index]")
            require(seen == null || seen.add(child)) { "$path[$index] · elemento duplicato." }
        }
    }

private val binaryOptions = buildJsonArray { add("Vero"); add("Falso") }.let { expected ->
    DidacticShape(buildJsonObject { put("type", "array"); put("const", expected) }) { value, path ->
        require(value == expected) { "$path · mantieni le due opzioni [\"Vero\",\"Falso\"] in questo ordine." }
    }
}

private fun question(s: ScriptSpec, matchCounts: Boolean): DidacticShape {
    if (matchCounts) {
        s.checkQuizCounts(LuminaScript.LIMIT)
        require(!s.mix || s.multiple == 0 || s.alternatives >= 3) { "Per la scelta multipla servono almeno tre opzioni." }
    }
    val kinds = linkedMapOf("SINGOLA" to s.single, "MULTIPLA" to s.multiple,
        "VERO_FALSO" to s.binary, "ABBINAMENTO" to s.matching)
    val variants = kinds.filter { (type, n) ->
        !matchCounts || ((!s.mix || n > 0) && (type != "MULTIPLA" || s.alternatives >= 3))
    }.mapValues { (type, _) ->
        if (type == "ABBINAMENTO") {
            val pair = fields("termine" to words(), "associato" to words())
            val amount = s.matchPairs.takeIf { matchCounts }
            return@mapValues fields("tipo" to words(listOf(type)), "domanda" to words(),
                "coppie" to items(pair, amount ?: 2, amount, true),
                "spiegazione" to words(), "aiuti" to items(words(), 4, 4, true),
                "concetto" to words(), "difficolta" to positive(3))
        }
        val binary = type == "VERO_FALSO"
        val multi = type == "MULTIPLA"
        val size = if (binary) 2 else s.alternatives.takeIf { matchCounts }
        val options = if (binary) binaryOptions else items(words(), size ?: if (multi) 3 else 2, size, unique = true)
        val solutions = if (multi) items(positive(size), 2, size?.minus(1), true) else items(positive(size), 1, 1)
        fields("tipo" to words(listOf(type)), "domanda" to words(), "opzioni" to options,
            "soluzioni" to solutions, "spiegazione" to words(), "aiuti" to items(words(), 4, 4, true),
            "concetto" to words(), "difficolta" to positive(3))
    }
    return DidacticShape(buildJsonObject {
        putJsonArray("oneOf") { variants.values.forEach { add(it.schema) } }
    }) { value, path ->
        require(value is JsonObject) { "$path · atteso un oggetto quiz." }
        val type = (value["tipo"] as? JsonPrimitive)?.content
        val variant = requireNotNull(variants[type]) { "$path.tipo · scegli tra ${variants.keys.joinToString()}." }
        variant.check(value, path)
    }
}

// Only the recovery diagnostic may accept an explicitly empty stop.
// Full stops still pass through the normal, closed set of required fields.
private fun recoverableUnit(regular: DidacticShape, index: Boolean): DidacticShape {
    val title = fields("titolo" to words())
    val empty = items(words(), 0, 0)
    val lists = fields("titolo" to words(), "letture" to empty, "quiz" to empty)
    return DidacticShape(buildJsonObject {
        putJsonArray("oneOf") {
            add(title.schema)
            add(lists.schema)
            if (!index) add(regular.schema)
        }
    }) { value, path ->
        when {
            value is JsonObject && value.keys == setOf("titolo") -> title
            value is JsonObject && value["letture"] == JsonArray(emptyList()) -> lists
            else -> regular
        }.check(value, path)
    }
}

internal fun didacticContract(
    s: ScriptSpec, matchCounts: Boolean, allowEmptyUnits: Boolean = false
): DidacticShape {
    require(s.scope in listOf("Regno", "Avventura", "Indice", "Capitolo", "Tappa", "Letture", "Quiz")) {
        "Scegli un ambito in «Importa o incolla»."
    }
    val text = words()
    fun exact(item: DidacticShape, count: Int) = if (matchCounts) items(item, count, count) else items(item)
    val root = linkedMapOf(
        "formato" to words(listOf(DidacticJson.FORMAT)), "ambito" to words(listOf(s.scope))
    )
    val unit = linkedMapOf<String, DidacticShape>()
    if (!s.fragment) unit["titolo"] = text
    if (!s.index && s.scope != "Quiz") {
        require(!matchCounts || (s.readings > 0 && s.length > 0)) { "Indica numero e lunghezza delle letture." }
        unit["letture"] = exact(fields(
            "titolo" to text, "testo" to text, "concetto" to text, "definizione" to text
        ), s.readings)
    }
    if (!s.index && s.scope != "Letture") unit["quiz"] = exact(question(s, matchCounts), s.total)
    if (s.fragment) return fields(root + unit)
    if (s.scope == "Tappa") return fields(root + ("tappa" to fields(unit)))
    require(!matchCounts || s.units > 0) { "Indica almeno una tappa per capitolo." }
    val unitShape = if (allowEmptyUnits) recoverableUnit(fields(unit), s.index) else fields(unit)
    val chapter = fields("titolo" to text, "ambiente" to words(SoundRouting.settings),
        "narrazione" to text, "tappe" to exact(unitShape, s.units))
    if (s.scope == "Capitolo") return fields(root + ("capitolo" to chapter))
    require(!matchCounts || (s.paths > 0 && s.chapters > 0)) { "Indica almeno un’avventura e un capitolo." }
    val adventure = linkedMapOf("titolo" to text, "capitoli" to exact(chapter, s.chapters))
    if (s.relic) adventure["reliquia"] = fields("titolo" to text, "storia" to text, "caratteristica" to words(Treasury.stats))
    root["materia"] = text
    root["avventure"] = if (s.scope == "Avventura") items(fields(adventure), 1, 1) else exact(fields(adventure), s.paths)
    return fields(root)
}
