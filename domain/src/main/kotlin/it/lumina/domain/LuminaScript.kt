package it.lumina.domain

import java.util.Locale

/** Content exchange only. The external assistant cannot set IDs, rules or rewards. */
data class ScriptDocument(
    val adventures: List<Adventure>,
    val notices: List<String> = emptyList(),
    val legacy: Boolean = false
) {
    fun edit(id: String, replacement: Activity): ScriptDocument {
        require(replacement.id == id)
        return copy(adventures = adventures.map { a ->
            a.copy(chapters = a.chapters.map { c ->
                c.copy(units = c.units.map { u ->
                    u.copy(activities = u.activities.map { if (it.id == id) replacement else it })
                })
            })
        })
    }
}

object LuminaScript {
    const val LIMIT = 2_000_000
    private val outlineHeader = Regex("""^(REGNO|AVVENTURA|CAPITOLO|TAPPA)(?:\s+\d+)?[:.]?$""",RegexOption.IGNORE_CASE)
    private val marker = Regex("""^@([A-Za-z_]+)(?:\s*[:：]\s*|\s+)?(.*)$""")
    private val option = Regex("""^(?:[-*]\s+)?([a-zA-Z]|\d+)\s*[).:\-–—]\s*(.+)$""")
    private val number = Regex("""^(\d+)(?:\s*[:.)\-–—]\s*|\s+|$)(.*)$""")
    private val fence = Regex("^``` *(?:text|txt|plaintext|markdown|lumina|lumina ?script)?$",RegexOption.IGNORE_CASE)
    private val types = mapOf("QUIZ" to ActivityType.SINGLE, "QUIZ_MULTIPLO" to ActivityType.MULTIPLE,
        "VERO_FALSO" to ActivityType.TRUE_FALSE, "LETTURA" to ActivityType.TEXT, "ABBINAMENTO" to ActivityType.MATCH)
    private val levels = listOf("REGNO","AVVENTURA","CAPITOLO","TAPPA")
    private val options = setOf("SOLUZIONE","SPIEGAZIONE","CONCETTO","AIUTO","DIFFICOLTA","POSITIVO","CORRETTIVO")
    private data class Block(val tag:String, val line:Int, val body:MutableList<String> = mutableListOf()) {
        val text get() = body.joinToString("\n").trim()
    }

    private val unicodeBreaks = Regex("""[\u000B\u000C\u0085\u2028\u2029]""")
    private fun boundary(c: Char) = c.isWhitespace() || c in "\u200B\u2060\uFEFF"
    private val markerGap = Regex("""^(@[a-zA-Z_]+)[\p{Zs}\u200B\u2060\uFEFF\t]+""")

    fun read(source: String, spec: ScriptSpec = ScriptSpec(), strictStep:Boolean=false): ScriptDocument =
        parse(source, spec, strictStep, null)

    internal fun parse(source: String, spec: ScriptSpec, strictStep: Boolean,
                       inspect: ((GuidedScan) -> Unit)?): ScriptDocument {
        require(source.length <= LIMIT) { "Testo troppo lungo. Importa un capitolo alla volta." }
        val original = source.trim().removePrefix("\uFEFF").trim()
        val guidedStep = strictStep && !spec.index
        val canonical = if (strictStep && '\r' in original)
            original.replace("\r\n", "\n").replace('\r', '\n') else original
        val lines = if (strictStep) unicodeBreaks.replace(canonical, "\n") else original
        val prepared = if (guidedStep) StepEnding.normalize(lines) else OutlineRecovery.expandInlineIndex(lines)
        val corrections = linkedSetOf<String>()
        if (lines != canonical) corrections += "Separatori di riga Unicode convertiti in a capo."
        if (prepared != lines) corrections += if (guidedStep)
            "Chiusure finali separate su righe distinte." else "Ripristinati gli a capo dell’indice."
        // Recovered text still has to pass every structural check.
        val strict = strictStep || prepared != original
        val outline = spec.index || (!strictStep && prepared != original)
        require(prepared.isNotBlank()) { "Incolla prima il testo o scegli un file." }
        if (!strict && (prepared.startsWith("{") || prepared.startsWith("```json",true) ||
            prepared.removePrefix("```").trimStart().startsWith("{"))) {
            val result = AiAuthoring.inspect(prepared)
            return ScriptDocument(result.adventures,result.warnings,true)
        }
        val text = ScriptLayout.markers(prepared, corrections)
        val notes = mutableListOf<String>()
        val blocks = mutableListOf<Block>()
        val plainOutline = spec.index && '@' !in text
        var normalized = corrections.size
        val tail = ArrayDeque<String>(3)
        var fixedSpacing = false
        text.lineSequence().forEachIndexed { index, original ->
            val raw = original.trim()
            if (fence.matches(raw)) { normalized++; return@forEachIndexed }
            var line = raw.removePrefix("> ").trim()
            if (line.startsWith("#")) line = line.trimStart('#',' ')
            line = line.removeSurrounding("**").removeSurrounding("__").trim()
            if (line.startsWith("**@")) line = line.replaceFirst("**","").replaceFirst("**","")
            if (strictStep) {
                // Only repair boundaries of markers, never spaces inside prose, options or titles.
                val trimmed = line.trim(::boundary)
                if (trimmed.startsWith('@') || trimmed.isEmpty()) {
                    val fixed = markerGap.replaceFirst(trimmed, "$1 ")
                    if (fixed != line) { normalized++; fixedSpacing = true }
                    line = fixed
                }
            }
            if (inspect != null && line.isNotBlank()) {
                if (tail.size == 3) tail.removeFirst()
                tail.addLast(if (line.length > 200) "…" + line.takeLast(200) else line)
            }
            if (plainOutline) outlineHeader.matchEntire(line)?.let { line = "@"+it.groupValues[1] }
            val match = marker.matchEntire(line)
            if (match != null) {
                val tag = match.groupValues[1].uppercase(Locale.ROOT)
                val value = match.groupValues[2].trim()
                if (line != raw || tag != match.groupValues[1]) normalized++
                val block = Block(tag,index+1)
                if (value.isNotEmpty()) block.body.add(value)
                blocks.add(block)
            } else {
                require(!line.startsWith("@")) { "Riga ${index+1} · marcatore non riconosciuto." }
                if (blocks.isEmpty()) require(line.isBlank()) { "Riga ${index+1} · inizia con @LUMINA 2 o con l’elemento richiesto." }
                else blocks.last().body.add(line)
            }
        }
        if (fixedSpacing) corrections += "Spazi anomali attorno ai marcatori corretti."
        fun report() {
            inspect?.invoke(GuidedScan(blocks.groupingBy { it.tag }.eachCount(), tail.toList(), corrections.toList()))
        }
        report()
        require(blocks.isNotEmpty()) { "Nessun marcatore Lumina Script." }
        if(strict) {
            require(blocks.first().tag=="LUMINA") { "Inizia la risposta con @LUMINA 2." }
            val duplicate = blocks.filter { it.tag == "FINE_LUMINA" }.getOrNull(1)
            require(duplicate == null) { "Riga ${duplicate?.line} · @FINE_LUMINA duplicato. Mantieni una sola chiusura finale." }
            require(blocks.last().tag=="FINE_LUMINA") {
                val last = blocks.last()
                val closing = if (last.tag in listOf("FINE_QUIZ","FINE_ABBINAMENTO") && last.text.trim(::boundary).equals("@FINE_TAPPA", true))
                    "FINE_TAPPA" else last.tag
                StepEnding.diagnostic(text, last.line, closing)
            }
            if(outline) {
                require(blocks.count { it.tag=="REGNO" }==1) { "L’indice richiede un solo @REGNO." }
            } else {
                require(blocks.none { it.tag in levels && it.tag!="TAPPA" }) {
                    "Invia solo la @TAPPA richiesta, senza regno, avventura o capitolo."
                }
            }
        }
        var inferred = 0
        val open = mutableListOf<String>()
        val results = mutableListOf<Adventure>()
        var realm = spec.subject.trim()
        var course: Adventure? = null
        var chapter: Chapter? = null
        var unit: UnitContent? = null
        val chapters = mutableListOf<Chapter>()
        val units = mutableListOf<UnitContent>()
        val activities = mutableListOf<Activity>()
        val concepts = linkedMapOf<String,Concept>()
        var current: Block? = null
        val fields = mutableListOf<Block>()
        var closed = false
        val pendingPictures = mutableListOf<CoursePicture>()
        fun finishActivity() {
            val block = current ?: return
            val type = types.getValue(block.tag)
            fun field(key:String):String {
                val matches = fields.filter { it.tag == key }
                require(matches.size <= 1) { "Riga ${block.line} · @$key ripetuto. Conserva un solo valore." }
                return matches.singleOrNull()?.text.orEmpty()
            }
            val tags = fields.filter { it.tag=="CONCETTO" }.map { f ->
                val name = f.text.substringBefore('|').trim()
                val definition = f.text.substringAfter('|',"").trim()
                require(name.isNotEmpty()) { "Riga ${f.line} · manca il nome del concetto." }
                val key = name.lowercase(Locale.ROOT)
                val c = concepts.getOrPut(key) { Concept(title=name, definition=definition) }
                require(definition.isBlank() || c.definition.isBlank() || definition == c.definition) {
                    "Riga ${f.line} · due definizioni diverse per $name."
                }
                if (definition.isNotBlank()) concepts[key] = c.copy(definition=definition)
                c.id
            }.distinct()
            val content = block.text
            val lines = content.lines()
            if (type == ActivityType.TEXT) {
                require(fields.all { it.tag == "CONCETTO" || it.tag == "TESTO" }) { "Riga ${block.line} · dopo la lettura usa @QUIZ prima delle soluzioni." }
                val explicit = fields.any { it.tag == "TESTO" }
                val recovered = if (!explicit && lines.size == 1) {
                    val heading = fields.firstOrNull()?.text?.substringBefore('|')?.trim().orEmpty()
                    ScriptLayout.reading(content, heading.ifBlank { unit?.title.orEmpty() }, corrections)
                } else null
                val title = recovered?.first ?: lines.first().trim()
                val body = when {
                    explicit -> {
                        require(lines.size == 1 && fields.first().tag == "TESTO") {
                            "Riga ${block.line} · metti @TESTO subito dopo il titolo della lettura."
                        }
                        field("TESTO")
                    }
                    recovered != null -> recovered.second
                    else -> lines.drop(1).joinToString("\n").trim()
                }
                activities.add(Activity(type=type,title=title,prompt=title,body=body,
                    concepts=tags,reviewable=false,readingTarget=spec.length,readingTargetLines=spec.lines))
            } else {
                val choices = linkedMapOf<String,Option>()
                val question = mutableListOf<String>()
                val rows = when (type) {
                    ActivityType.MATCH -> {
                        question.add(content)
                        fields.filter { it.tag == "COPPIA" }.forEach { pair ->
                            val parts = pair.text.split('|').map(String::trim)
                            require(parts.size == 2 && parts.all(String::isNotBlank)) {
                                "Riga ${pair.line} · usa @COPPIA termine | elemento associato."
                            }
                            choices[pair.line.toString()] = Option(text = parts.first(), match = parts.last())
                        }
                        emptyList()
                    }
                    ActivityType.TRUE_FALSE -> lines
                    else -> ScriptLayout.choices(content, lines, option, spec.alternatives, corrections)
                }
                rows.filter(String::isNotBlank).forEach { line ->
                    val m = option.matchEntire(line)
                    if (m == null || question.isEmpty()) {
                        require(choices.isEmpty()) { "Riga ${block.line} · opzione senza lettera. Usa A) testo." }
                        question.add(line)
                    } else {
                        val key=m.groupValues[1].uppercase(Locale.ROOT)
                        require(key !in choices) { "Riga ${block.line} · opzione $key duplicata." }
                        if (!line.startsWith("$key)")) normalized++
                        choices[key]=Option(text=m.groupValues[2].trim())
                    }
                }
                if (type==ActivityType.TRUE_FALSE) {
                    if (choices.isEmpty()) {
                        choices["A"]=Option(text="Vero")
                        choices["B"]=Option(text="Falso")
                    }
                    require(choices.size==2 && choices.values.map { it.text.lowercase() }.toSet()==setOf("vero","falso")) {
                        "Riga ${block.line} · @VERO_FALSO richiede Vero e Falso."
                    }
                }
                val hints = sortedMapOf<Int,String>()
                fields.filter { it.tag=="AIUTO" }.forEach { h ->
                    val n = number.matchEntire(h.text)
                    val level = n?.groupValues?.get(1)?.toIntOrNull() ?: (hints.size+1)
                    require(level in 1..4 && level !in hints) { "Riga ${h.line} · numera gli aiuti da 1 a 4 senza ripetizioni." }
                    if (level != hints.size + 1) corrections += "Aiuti ordinati secondo il numero indicato."
                    hints[level]=n?.groupValues?.get(2) ?: h.text
                }
                val keys=field("SOLUZIONE").uppercase(Locale.ROOT).split(Regex("""[,;/\s]+""")).filter(String::isNotBlank)
                val answerIds=keys.mapNotNull { key ->
                    if(type==ActivityType.TRUE_FALSE && key in listOf("VERO","FALSO"))
                        choices.values.singleOrNull { it.text.equals(key,true) }?.id
                    else choices[key]?.id
                }
                // A partially resolved multiple choice must never become a valid, shorter answer.
                val answers = when {
                    type == ActivityType.MATCH -> choices.values.map { it.match }
                    answerIds.distinct().size == keys.size -> answerIds
                    else -> emptyList()
                }
                val prompt=question.joinToString("\n")
                val difficulty=field("DIFFICOLTA").ifBlank { "1" }.toIntOrNull()
                require(difficulty!=null && difficulty in 1..3) { "Riga ${block.line} · difficoltà da 1 a 3." }
                activities.add(Activity(type=type,title=prompt.take(90),prompt=prompt,options=choices.values.toList(),
                    answers=answers,concepts=tags,explanation=field("SPIEGAZIONE"),difficulty=difficulty,
                    positive=field("POSITIVO"),corrective=field("CORRETTIVO"),
                    hints=(1..(hints.keys.lastOrNull() ?: 0)).map { hints[it].orEmpty() }))
                if (answers.isEmpty() && keys.isNotEmpty()) notes.add("Riga ${block.line} · nel testo originale la soluzione “${field("SOLUZIONE")}” non era riconosciuta.")
            }
            if (pendingPictures.isNotEmpty()) {
                activities[activities.lastIndex] = activities.last().copy(pictures=pendingPictures.toList())
                pendingPictures.clear()
            }
            fields.clear()
            current=null
        }
        fun finishUnit() {
            finishActivity()
            unit?.let { units.add(it.copy(activities=activities.toList())) }
            activities.clear()
            unit=null
        }
        fun finishChapter() {
            finishUnit()
            chapter?.let { chapters.add(it.copy(units=units.toList(),concepts=concepts.values.toList())) }
            units.clear()
            concepts.clear()
            chapter=null
        }
        fun finishCourse() {
            finishChapter()
            course?.let { results.add(it.copy(chapters=chapters.toList())) }
            chapters.clear()
            course=null
        }
        fun ensureParents(level:Int, line:Int) {
            if(level>1 && course==null) {
                require(spec.scope in listOf("Capitolo","Tappa","Letture","Quiz")) { "Riga $line · manca @AVVENTURA." }
                course=Adventure(title="Inserimento",subject=realm)
            }
            if(level>2 && chapter==null) {
                require(spec.scope in listOf("Tappa","Letture","Quiz")) { "Riga $line · manca @CAPITOLO." }
                chapter=Chapter()
            }
            if(level>3 && unit==null) {
                require(spec.scope in listOf("Letture","Quiz")) { "Riga $line · manca @TAPPA." }
                unit=UnitContent()
            }
        }
        var imageEnd = -1
        blocks.forEachIndexed { i,b ->
            if (i <= imageEnd) return@forEachIndexed
            val tag=b.tag
            val where="Riga ${b.line}"
            require(!closed) { "$where · testo dopo @FINE_LUMINA." }
            when {
                tag=="LUMINA" -> require(i==0 && b.text=="2") { "$where · intestazione prevista @LUMINA 2." }
                tag in levels -> {
                    val depth=levels.indexOf(tag)
                    if(strict && outline && depth>0) require(open.lastOrNull()==levels[depth-1]) {
                        "$where · @$tag deve trovarsi dentro @${levels[depth-1]}. Controlla le chiusure."
                    }
                    while(open.isNotEmpty() && levels.indexOf(open.last()).let { it<0 || it>=depth }) {
                        open.removeAt(open.lastIndex); inferred++
                    }
                    require(b.text.isNotBlank()) { "$where · manca il titolo di @$tag." }
                    ensureParents(depth,b.line)
                    open.add(tag)
                    when(tag) {
                        "REGNO" -> { finishCourse(); realm=b.text }
                        "AVVENTURA" -> { finishCourse(); course=Adventure(title=b.text,subject=realm) }
                        "CAPITOLO" -> { finishChapter(); chapter=if(strict) Chapter(title=b.text,setting="") else Chapter(title=b.text) }
                        "TAPPA" -> { finishUnit(); unit=UnitContent(title=b.text) }
                    }
                }
                tag=="IMMAGINE" -> {
                    require(b.text.isBlank()) { "$where · scrivi il titolo su una riga @TITOLO." }
                    val attributes = mutableMapOf<String,String>()
                    var n=i+1
                    while (n<blocks.size && blocks[n].tag!="FINE_IMMAGINE") {
                        val f=blocks[n++]
                        require(f.tag in setOf("TITOLO","TIPO","POSIZIONE","DESCRIZIONE","NECESSARIA","DIDASCALIA","ALT")) {
                            "Riga ${f.line} · campo non valido o @FINE_IMMAGINE mancante."
                        }
                        require(attributes.put(f.tag,f.text)==null) { "Riga ${f.line} · @${f.tag} ripetuto." }
                    }
                    require(n<blocks.size && blocks[n].text.isBlank()) { "$where · controlla @FINE_IMMAGINE." }
                    imageEnd=n
                    val p=imageSuggestion(attributes,where,current!=null && current?.tag!="LETTURA")
                    when {
                        current!=null -> {
                            require(p.position in listOf(PicturePosition.ABOVE,PicturePosition.BELOW) ||
                                (current?.tag=="LETTURA" && p.position==PicturePosition.GRIMOIRE)) {
                                "$where · usa SOPRA o SOTTO nell’attività. Il RIEPILOGO va prima di @FINE_TAPPA, fuori dal quiz."
                            }
                            pendingPictures.add(p)
                        }
                        unit!=null -> {
                            val u=requireNotNull(unit)
                            require(p.position!=PicturePosition.GRIMOIRE) { "$where · inserisci il Grimorio in una lettura." }
                            unit=u.copy(pictures=u.pictures+p)
                        }
                        chapter!=null || course!=null -> {
                            require(p.position !in listOf(PicturePosition.GRIMOIRE,PicturePosition.SUMMARY)) {
                                "$where · inserisci il riepilogo in una tappa e il Grimorio in una lettura."
                            }
                            if (chapter!=null) chapter=requireNotNull(chapter).let { it.copy(pictures=it.pictures+p) }
                            else course=requireNotNull(course).let { it.copy(pictures=it.pictures+p) }
                        }
                        else -> throw IllegalArgumentException("$where · inserisci l’immagine dentro il contenuto.")
                    }
                }
                tag=="RELIQUIA" -> {
                    val a=requireNotNull(course) { "$where · manca @AVVENTURA." }
                    require(!spec.partial && a.relic==null && chapter==null && chapters.isEmpty()) { "$where · inserisci una sola reliquia subito dopo @AVVENTURA." }
                    val parts=b.text.split('|').map(String::trim)
                    val stat=Treasury.stats.indexOfFirst { it.equals(parts.last(),true) }
                    require(parts.size==3 && parts.all(String::isNotBlank) && stat>=0) { "$where · usa @RELIQUIA nome | storia | caratteristica." }
                    course=a.copy(relic=Relic(parts[0],parts[1],stat=stat))
                }
                tag in types -> {
                    ensureParents(4,b.line)
                    if(current!=null) { finishActivity(); open.removeAt(open.lastIndex); inferred++ }
                    open.add(if(tag=="LETTURA" || tag=="ABBINAMENTO") tag else "QUIZ")
                    current=b
                }
                tag == "TESTO" -> {
                    require(current?.tag == "LETTURA") { "$where · @TESTO deve seguire @LETTURA." }
                    fields.add(b)
                }
                tag == "COPPIA" -> {
                    require(current?.tag == "ABBINAMENTO") { "$where · @COPPIA deve seguire @ABBINAMENTO." }
                    fields.add(b)
                }
                tag in options -> {
                    require(current!=null) { "$where · @$tag fuori da un’attività." }
                    require(tag != "SOLUZIONE" || current?.tag != "ABBINAMENTO") {
                        "$where · le righe @COPPIA contengono già la soluzione. Rimuovi @SOLUZIONE."
                    }
                    fields.add(b)
                }
                tag=="AMBIENTE" || tag=="NARRAZIONE" -> {
                    val c=requireNotNull(chapter) { "$where · manca @CAPITOLO." }
                    if(strict) require(units.isEmpty() && (if(tag=="AMBIENTE") c.setting else c.narrative).isBlank()) {
                        "$where · inserisci un solo @$tag prima delle tappe."
                    }
                    require(unit==null && b.text.isNotBlank()) { "$where · inserisci @$tag con un valore prima delle tappe." }
                    chapter=if(tag=="AMBIENTE") c.copy(setting=b.text) else c.copy(narrative=b.text)
                }
                tag.startsWith("FINE_") -> {
                    require(b.text.isBlank()) {
                        if (b.text.startsWith("@$tag", ignoreCase = true)) "$where · @$tag duplicato."
                        else "$where · testo inatteso dopo @$tag. Controlla l’ordine e gli a capo delle chiusure."
                    }
                    val end=tag.removePrefix("FINE_")
                    if (strict && open.isNotEmpty()) require(end == open.last()) {
                        "$where · atteso @FINE_${open.last()} prima di @$tag. Controlla le chiusure mancanti o fuori ordine."
                    }
                    if(end=="LUMINA") { closed=true; return@forEachIndexed }
                    val at=open.lastIndexOf(end)
                    require(at>=0) { "$where · chiusura @$tag senza apertura corrispondente." }
                    inferred+=open.size-at-1
                    open.subList(at,open.size).clear()
                    when(end) {
                        "REGNO" -> { finishCourse(); realm=spec.subject }
                        "AVVENTURA" -> finishCourse()
                        "CAPITOLO" -> finishChapter()
                        "TAPPA" -> finishUnit()
                        else -> finishActivity()
                    }
                }
                else -> throw IllegalArgumentException("$where · marcatore @$tag sconosciuto. Controlla l’ortografia.")
            }
        }
        finishCourse()
        if(strict) require(inferred==0 && open.isEmpty()) {
            "Risposta incompleta. Chiudi ogni elemento con il relativo marcatore @FINE_ prima di @FINE_LUMINA."
        }
        require(results.isNotEmpty()) { "Non ho trovato contenuti da importare." }
        if(!closed) notes.add("Manca @FINE_LUMINA. Verifica che la risposta non sia troncata.")
        report()
        notes.addAll(corrections)
        if(normalized>0) notes.add("$normalized correzioni di formattazione.")
        if(inferred+open.size>0) notes.add("${inferred+open.size} chiusure ricostruite dai marcatori.")
        return ScriptDocument(results,notes)
    }
}
