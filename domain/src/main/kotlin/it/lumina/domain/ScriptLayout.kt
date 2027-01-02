package it.lumina.domain

/**
 * Recover separators lost while copying Script 2. Operates on text, before assigning
 * IDs. Never supplies questions, options, solutions, hints or missing end markers.
 */
internal object ScriptLayout {
    private val tags = setOf(
        "IMMAGINE", "TITOLO", "TIPO", "POSIZIONE", "DESCRIZIONE", "NECESSARIA", "DIDASCALIA", "ALT", "FINE_IMMAGINE",
        "REGNO", "AVVENTURA", "RELIQUIA", "CAPITOLO", "AMBIENTE", "NARRAZIONE", "TAPPA",
        "LETTURA", "TESTO", "QUIZ", "QUIZ_MULTIPLO", "VERO_FALSO", "SOLUZIONE", "SPIEGAZIONE",
        "AIUTO", "CONCETTO", "DIFFICOLTA", "POSITIVO", "CORRETTIVO", "FINE_LETTURA",
        "ABBINAMENTO", "COPPIA", "FINE_ABBINAMENTO",
        "FINE_QUIZ", "FINE_TAPPA", "FINE_CAPITOLO", "FINE_AVVENTURA", "FINE_REGNO", "FINE_LUMINA"
    )
    private const val SPACE = """[\t\p{Zs}\u200B\u2060\uFEFF]"""
    private val startFence = Regex("""^\x60{3}(?:text|txt|plaintext|markdown|lumina|lumina ?script)?[\s\p{Z}]++(?=@LUMINA\s+2\b)""", RegexOption.IGNORE_CASE)
    private val token = Regex("""@([A-Za-zÀà_-]+)(?=$SPACE|[\n\r:：@]|$)""")
    private fun gap(c: Char) = c.isWhitespace() || c in "\u200B\u2060\uFEFF"

    fun markers(input: String, notes: MutableSet<String>): String {
        if ('@' !in input) return input
        var text = input
        for ((left, right) in listOf("\"" to "\"", "“" to "”", "«" to "»")) {
            if (text.startsWith(left + "@LUMINA ", true) && text.endsWith("@FINE_LUMINA" + right, true)) {
                text = text.drop(1).dropLast(1)
                notes += "Rimosse le virgolette esterne della risposta."
                break
            }
        }
        if (text.endsWith("```") && startFence.containsMatchIn(text)) {
            text = startFence.replaceFirst(text.dropLast(3), "").trim()
            notes += "Rimosse le delimitazioni del blocco di codice."
        }
        // Keep ordinary prose and email addresses intact. A closing tag can also
        // touch the next marker with no space at all.
        val result = StringBuilder()
        var copied = 0
        var closedAt = -1
        for (match in token.findAll(text)) {
            val raw = match.groupValues[1]
            val name = raw.uppercase().replace('-', '_').replace('À', 'A')
            if (name !in tags) continue
            val start = match.range.first
            val end = match.range.last + 1
            var from = start
            while (from > copied && gap(text[from - 1]) && text[from - 1] !in "\r\n") from--
            val inline = from > 0 && text[from - 1] !in "\r\n"
            if (inline && from == start && start != closedAt && text[start - 1] !in ".?!:;0123456789") continue
            if (name.startsWith("FINE_")) closedAt = end
            val alias = '-' in raw || 'À' in raw || 'à' in raw
            if (!inline && !alias) continue
            result.append(text, copied, from)
            if (inline) {
                result.append('\n')
                notes += "Ripristinati gli a capo tra i marcatori."
            }
            if (alias) notes += "Uniformati accenti e trattini nei marcatori."
            result.append('@').append(if (alias) name else raw)
            copied = end
        }
        if (copied == 0) return text
        return result.append(text, copied, text.length).toString()
    }

    // Only search between a choice question and its fields. A label in an
    // explanation, a decimal number or a letter in the prose is not an option.
    private val label = Regex("""(?:$SPACE|\n)([A-Za-z]|[0-9]{1,9})$SPACE*+(?:\)|[.:\-–—](?=$SPACE))""")

    fun choices(text: String, lines: List<String>, option: Regex, expected: Int, notes: MutableSet<String>): List<String> {
        if (lines.size == expected + 1 && lines.drop(1).all { option.matches(it) }) return lines
        // A subtraction such as "9 - 5" or a number followed by a full stop
        // must not break an otherwise complete A)…B)… sequence.
        val candidates = label.findAll(text).toList()
        if (candidates.size < 2) return lines
        fun sequence(matches: List<MatchResult>): Boolean {
            if (matches.size < 2) return false
            val numeric = matches.first().groupValues[1] == "1"
            return matches.withIndex().all { (i, m) ->
                val key = if (numeric) (i+1).toString() else ('A'+i).toString()
                key.equals(m.groupValues[1], ignoreCase = true)
            }
        }
        val labels = if (sequence(candidates)) candidates else {
            val grouped = candidates.filter { it.value.endsWith(')') }
                .groupBy { it.groupValues[1].first().isDigit() }
            grouped.values.singleOrNull { it.size == expected && sequence(it) } ?: return lines
        }
        val question = text.take(labels.first().range.first).trimEnd(::gap)
        if (question.isBlank()) return lines
        val split = question.lines().toMutableList()
        for ((i, m) in labels.withIndex()) {
            val end = labels.getOrNull(i+1)?.range?.first ?: text.length
            val value = text.substring(m.range.last+1, end).trim(::gap)
            if (value.isBlank()) return lines
            split += m.groupValues[1] + ") " + value.lines().joinToString(" ") { it.trim() }
        }
        if (split != lines) notes += "Ricomposte le righe delle opzioni nei quiz."
        return split
    }

    // Before @TESTO existed, just one line break separated the title from
    // the reading. Limit inference to the beginning of the first sentence.
    private val sentence = Regex("""(?<!$SPACE)$SPACE++(?=(?:Il|La|Lo|I|Gli|Le|Un|Uno|Una|Nel|Nella|Tra|Quando|Per|In|Oggi|Ogni|Se|Al|Durante|Dopo)\b|[LU][’'])""")
    fun reading(joined: String, fallback: String, notes: MutableSet<String>): Pair<String, String>? {
        val firstStop = joined.indexOfFirst { it in ".!?" }
        if (firstStop <= 0) return null
        val first = joined.take(firstStop)
        val split = sentence.find(first)
        if (split != null && first.substring(split.range.last+1).count(::gap) >= 2) {
            notes += "Separati il titolo e il testo della lettura. Controlla l’anteprima."
            return joined.take(split.range.first) to joined.drop(split.range.last+1)
        }
        // No unique title. For a sustained passage, keep every word in the body.
        // Never promote a bare heading to a completed reading.
        if (joined.drop(firstStop+1).count(::gap) >= 4 && fallback.isNotBlank()) {
            notes += "Titolo della lettura non separabile. Usato il nome del concetto o della tappa e conservato il testo integrale."
            return fallback to joined
        }
        return null
    }
}
