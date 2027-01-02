package it.lumina.domain

import java.security.MessageDigest
import kotlinx.serialization.Serializable

@Serializable
enum class PicturePosition(val label: String) {
    ABOVE("Sopra il testo"), BELOW("Sotto il testo"), MAP("Mappa del mondo"),
    SUMMARY("Riepilogo della tappa"), GRIMOIRE("Grimorio")
}

/** A placement is versioned like the lesson. Only a digest points into the reusable archive. */
@Serializable
data class CoursePicture(
    val asset: String? = null,
    val title: String = "",
    val caption: String = "",
    val alt: String = "",
    val position: PicturePosition = PicturePosition.BELOW,
    val kind: String = "",
    val description: String = "",
    val necessary: Boolean = false
) {
    fun prompt() = buildString {
        appendLine("Crea un’immagine didattica chiara e leggibile anche su tablet, con buon contrasto e senza filigrane.")
        if (kind.isNotBlank()) appendLine("Tipo · $kind")
        appendLine("Titolo · $title")
        append(description)
    }
}

object PictureAssets {
    const val MAX_BYTES = 640 * 1024
    val digest = Regex("[0-9a-f]{64}")
    fun id(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
}

fun Adventure.allPictures(): List<CoursePicture> = buildList {
    addAll(pictures)
    for (chapter in chapters) {
        addAll(chapter.pictures)
        chapter.concepts.forEach { addAll(it.pictures) }
        for (unit in chapter.units) {
            addAll(unit.pictures)
            unit.activities.forEach { addAll(it.pictures) }
        }
    }
}

fun Adventure.pictureIds() = allPictures().mapNotNull { it.asset }.toSet()

/** A proposed quiz can be reviewed and saved in a draft before its illustration exists. */
fun Adventure.pictureProblems(): List<String> = buildList {
    for (a in activities()) {
        if (a.type.graded && a.pictures.any { it.necessary && it.asset == null })
            add("Quiz «${a.title}» · assegna l’immagine necessaria o modifica la domanda e rimuovi il requisito.")
    }
    for (p in allPictures()) {
        if (p.asset != null && (!PictureAssets.digest.matches(p.asset) || p.alt.isBlank()))
            add("Immagine «${p.title}» · verifica il file e inserisci il testo alternativo.")
    }
}

/** Strip all authoring prompts and unassigned suggestions before publication or sharing. */
fun Adventure.forStudents(): Adventure {
    val problems = pictureProblems()
    require(problems.isEmpty()) { problems.joinToString("\n") }
    fun visible(list: List<CoursePicture>) = list.filter { it.asset != null }.map { it.copy(description="",kind="") }
    return copy(pictures=visible(pictures), chapters=chapters.map { chapter ->
        chapter.copy(pictures=visible(chapter.pictures),
            concepts=chapter.concepts.map { it.copy(pictures=visible(it.pictures)) },
            units=chapter.units.map { unit ->
                unit.copy(pictures=visible(unit.pictures),
                    activities=unit.activities.map { it.copy(pictures=visible(it.pictures)) })
            })
    })
}

@Serializable
data class ImageOptions(
    val enabled: Boolean = false, val reading: Boolean = true, val summary: Boolean = true,
    val quiz: Boolean = false, val cover: Boolean = false, val style: String = "Illustrazione o mappa concettuale"
)

internal fun ScriptSpec.imageInstructions(): String = buildString {
    val p = imageOptions
    if (!p.enabled) return@buildString
    val slots = buildList {
        if (p.cover && !partial) add("una copertina per avventura dopo il titolo e l’eventuale reliquia, e una per capitolo dopo @NARRAZIONE")
        if (!index && p.reading && scope!="Quiz") add("una per lettura prima di @FINE_LETTURA, dopo i concetti")
        if (!index && p.quiz && scope!="Letture") add("una per quiz prima di @FINE_QUIZ o @FINE_ABBINAMENTO, dopo la difficoltà")
        if (!index && p.summary && !fragment) add("una mappa di riepilogo per tappa dopo l’ultimo @FINE_QUIZ o @FINE_ABBINAMENTO, prima di @FINE_TAPPA, con @POSIZIONE RIEPILOGO")
    }
    if (slots.isEmpty()) return@buildString
    appendLine("Proponi solo descrizioni di immagini per il docente. Nessun URL, file, ID o codice. Stile · ${p.style}")
    appendLine("Inserisci queste proposte nei punti indicati · ${slots.joinToString(". ")}.")
    appendLine("Per ciascuna usa questo blocco, sostituendo gli esempi. Posizioni SOPRA o SOTTO al testo, oppure RIEPILOGO per la mappa finale. Mantieni i quiz comprensibili senza figura.")
    appendLine("@IMMAGINE\n@TITOLO Titolo breve\n@TIPO Illustrazione\n@POSIZIONE SOTTO\n@DESCRIZIONE Descrizione dettagliata per creare la figura\n@FINE_IMMAGINE")
}

internal fun imageSuggestion(fields: Map<String,String>, where: String, quiz: Boolean): CoursePicture {
    val position = when (fields["POSIZIONE"]?.uppercase()) {
        "SOPRA","PRIMA","INIZIO","COPERTINA" -> PicturePosition.ABOVE
        "SOTTO","DOPO","FINE","LETTURA","QUIZ" -> PicturePosition.BELOW
        "RIEPILOGO","RIEPILOGO FINALE","RIEPILOGO_FINALE" -> PicturePosition.SUMMARY
        "MAPPA" -> PicturePosition.MAP
        "GRIMORIO" -> PicturePosition.GRIMOIRE
        else -> throw IllegalArgumentException("$where · usa @POSIZIONE SOPRA, SOTTO, RIEPILOGO, MAPPA o GRIMORIO.")
    }
    val required = when (fields["NECESSARIA"]?.uppercase()) {
        "SI","SÌ","VERO" -> true
        null,"NO","FALSO" -> false
        else -> throw IllegalArgumentException("$where · usa @NECESSARIA SI oppure NO.")
    }
    require(!required || quiz) { "$where · solo un quiz può richiedere un’immagine." }
    fun value(key:String) = requireNotNull(fields[key]?.takeIf { it.isNotBlank() }) { "$where · manca @$key nell’immagine." }
    return CoursePicture(title=value("TITOLO"),kind=value("TIPO"),position=position,description=value("DESCRIZIONE"),
        necessary=required,caption=fields["DIDASCALIA"].orEmpty(),alt=fields["ALT"].orEmpty())
}
