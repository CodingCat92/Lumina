package it.lumina.app.data

import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/** A course is one SQLite row. Android 8/9 can fail to read a row larger than a CursorWindow.
 *  Existing plain JSON rows need no migration. Never write an unreadable oversized row. */
private const val PREFIX = "lumina-gzip-1:"
private const val WINDOW = 1_800_000
private const val MAX_EXPANDED = 16 * 1024 * 1024
private const val SIZE_ERROR = "Avventura troppo grande per la memoria del database. Suddividila in più avventure."

internal fun packCourse(json: String, title: String = ""): String {
    val overhead = title.toByteArray().size
    if (json.length < 200_000 && overhead < 200_000 && !json.startsWith(PREFIX)) return json
    val bytes = json.toByteArray()
    if (bytes.size < 800_000 && bytes.size + overhead < WINDOW && !json.startsWith(PREFIX)) return json
    require(bytes.size <= MAX_EXPANDED) { SIZE_ERROR }
    val compressed = ByteArrayOutputStream()
    GZIPOutputStream(compressed).use { it.write(bytes) }
    val stored = PREFIX + Base64.getEncoder().encodeToString(compressed.toByteArray())
    require(stored.length + overhead < WINDOW) { SIZE_ERROR }
    return stored
}

private fun String.expandCourse(): String {
    if (!startsWith(PREFIX)) return this
    val input = Base64.getDecoder().decode(substring(PREFIX.length))
    val out = ByteArrayOutputStream()
    GZIPInputStream(input.inputStream()).use { stream ->
        val buffer = ByteArray(16384)
        while (true) {
            val n = stream.read(buffer)
            if (n < 0) break
            require(out.size() + n <= MAX_EXPANDED) { SIZE_ERROR }
            out.write(buffer, 0, n)
        }
    }
    return out.toString("UTF-8")
}

internal fun AdventureRow.unpacked() = if (draft.startsWith(PREFIX)) copy(draft=draft.expandCourse()) else this
internal fun VersionRow.unpacked() = if (content.startsWith(PREFIX)) copy(content=content.expandCourse()) else this
