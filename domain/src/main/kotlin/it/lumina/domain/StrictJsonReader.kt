package it.lumina.domain

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.*

/**
 * Reads one response without any repairs. Detect duplicates before they can be
 * overwritten by a JSON object map. Only the syntax layer knows source offsets.
 */
internal object StrictJsonReader {
    private const val MAX_DEPTH = 48
    private val number = Regex("""-?(?:0|[1-9][0-9]*)(?:\.[0-9]+)?(?:[eE][+-]?[0-9]+)?""")

    fun read(source: String): JsonObject {
        require(source.length <= LuminaScript.LIMIT) {
            "File troppo lungo. Dividi il materiale in capitoli da importare separatamente."
        }
        return Parser(source).document()
    }

    private class Parser(private val text: String) {
        private val start = if (text.startsWith('\uFEFF')) 1 else 0
        private var pos = start
        private val path = mutableListOf<Any>() // field names and zero-based array indices

        fun document(): JsonObject {
            spaces()
            if (peek() != '{') fail("Inizia con un oggetto JSON { … }. Rimuovi eventuali commenti o delimitatori Markdown.")
            val root = obj()
            spaces()
            if (pos != text.length) fail("C’è altro testo dopo la fine del documento JSON.")
            return root
        }

        private fun peek() = text.getOrNull(pos)
        private fun take(c: Char): Boolean {
            if (peek() != c) return false
            pos++
            return true
        }

        private fun spaces() {
            while (true) when (peek()) {
                ' ', '\t', '\r', '\n' -> pos++
                else -> return
            }
        }

        @OptIn(ExperimentalSerializationApi::class)
        private fun value(key: Any): JsonElement {
            path.add(key)
            spaces()
            if (path.size >= MAX_DEPTH && (peek() == '{' || peek() == '[')) {
                fail("Troppi livelli annidati. Verifica la struttura del documento.")
            }
            val result = when {
                peek() == '{' -> obj()
                peek() == '[' -> array()
                peek() == '"' -> JsonPrimitive(string())
                text.startsWith("true", pos) -> JsonPrimitive(true).also { pos += 4 }
                text.startsWith("false", pos) -> JsonPrimitive(false).also { pos += 5 }
                text.startsWith("null", pos) -> JsonNull.also { pos += 4 }
                else -> {
                    // Preserve the exact number for schema checks, including very large integers.
                    val token = number.matchAt(text, pos)?.value ?: fail("Manca un valore JSON valido.")
                    pos += token.length
                    JsonUnquotedLiteral(token)
                }
            }
            spaces()
            if (peek() != ',' && peek() != '}' && peek() != ']') {
                fail("Verifica il valore e la virgola o la parentesi di chiusura.")
            }
            path.removeAt(path.lastIndex)
            return result
        }

        private fun obj(): JsonObject {
            pos++
            spaces()
            val fields = linkedMapOf<String, JsonElement>()
            if (take('}')) return JsonObject(fields)
            while (true) {
                val keyAt = pos
                val key = string()
                if (fields.containsKey(key)) {
                    path.add(key)
                    fail("Campo duplicato. Mantieni una sola occorrenza.", keyAt)
                }
                spaces()
                if (!take(':')) fail("Inserisci i due punti dopo il nome del campo.")
                fields[key] = value(key)
                if (take('}')) return JsonObject(fields)
                if (!take(',')) fail("Chiudi l’oggetto con }.")
                spaces()
                if (peek() == '}') fail("Rimuovi la virgola finale prima di }.")
            }
        }

        private fun array(): JsonArray {
            pos++
            spaces()
            val items = mutableListOf<JsonElement>()
            if (take(']')) return JsonArray(items)
            while (true) {
                items.add(value(items.size))
                if (take(']')) return JsonArray(items)
                if (!take(',')) fail("Chiudi l’elenco con ].")
                spaces()
                if (peek() == ']') fail("Rimuovi la virgola finale prima di ].")
            }
        }

        private fun string(): String {
            if (!take('"')) fail("Delimita il nome del campo con virgolette doppie.")
            val decoded = StringBuilder()
            var high = false
            while (pos < text.length) {
                val at = pos
                val raw = text[pos++]
                if (raw < ' ') fail("Carattere di controllo nel testo. Per andare a capo usa \\n.", at)
                val c = if (raw == '\\') escape() else raw
                if (high != c.isLowSurrogate()) fail("Coppia di caratteri Unicode incompleta.", at)
                if (raw == '"') return decoded.toString()
                high = c.isHighSurrogate()
                decoded.append(c)
            }
            fail("Testo interrotto. Manca la virgoletta di chiusura.")
        }

        private fun escape(): Char {
            if (pos == text.length) fail("Sequenza di escape incompleta.")
            return when (val c = text[pos++]) {
                '"', '\\', '/' -> c
                'b' -> '\b'
                'f' -> '\u000c'
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                'u' -> {
                    var code = 0
                    repeat(4) {
                        val digit = peek()?.takeIf { it.code < 128 }?.digitToIntOrNull(16)
                            ?: fail("Dopo \\u servono quattro cifre esadecimali.")
                        code = code * 16 + digit
                        pos++
                    }
                    code.toChar()
                }
                else -> fail("Sequenza di escape JSON non valida.", pos - 1)
            }
        }

        private fun fail(reason: String, at: Int = pos): Nothing {
            var line = 1
            var column = 1
            for (i in start until at) when (text[i]) {
                '\r' -> { line++; column = 1 }
                '\n' -> { if (i == start || text[i - 1] != '\r') line++; column = 1 }
                else -> column++
            }
            val location = buildString {
                append('$')
                for (key in path) when (key) {
                    is Int -> append("[$key]")
                    is String -> append('.').append(key.take(64).filterNot { it.isISOControl() })
                }
            }
            throw IllegalArgumentException("Riga $line, colonna $column · $location · $reason")
        }
    }
}
