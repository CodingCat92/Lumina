package it.lumina.domain

import kotlinx.serialization.Serializable

@Serializable
data class ScriptSpec(
    val scope: String = "Avventura",
    val subject: String = "",
    val topic: String = "",
    val school: String = "Terza media",
    val goals: String = "",
    val prerequisites: String = "",
    val difficulty: String = "Progressiva",
    val language: String = "Chiaro, con frasi brevi",
    val include: String = "",
    val exclude: String = "",
    val skills: Set<String> = setOf("Comprensione"),
    val adventures: Int = 1, val chapters: Int = 1, val units: Int = 3,
    val readings: Int = 2, val quizzes: Int = 5, val length: Int = 100,
    val lines: Boolean = false, val alternatives: Int = 4,
    val reviewEvery: Int = 0, val multiplayer: Boolean = false,
    val relic:Boolean=false, val mix: Boolean = false, val single: Int = 3, val multiple: Int = 1, val binary: Int = 1
) {
    val index get() = scope=="Indice"
    val partial get() = scope in listOf("Capitolo","Tappa","Letture","Quiz")
    val fragment get() = scope=="Letture" || scope=="Quiz"
    val multiplier get() = if (multiplayer) 2 else 1
    val each get() = if (mix) single+multiple+binary else quizzes
    val total get() = each*multiplier
    val paths get() = if (scope=="Regno" || index) adventures else 1
    val chapterCount get() = if (partial) 1 else chapters
    val unitCount get() = if (fragment || scope=="Tappa") 1 else units

    fun prompt(context: String = ""): String = buildString {
        require(topic.isNotBlank() || context.isNotBlank()) { "Indica l’argomento o seleziona una destinazione." }
        require(paths>0 && chapterCount>0 && unitCount>0) { "Indica almeno un elemento per ogni livello richiesto." }
        if(!index && scope!="Quiz") require(readings>0 && this@ScriptSpec.length>0) { "Indica numero e lunghezza delle letture." }
        if(!index && scope!="Letture") {
            require(each>0) { "Richiedi almeno un quiz." }
            require(alternatives>=2) { "Servono almeno due alternative." }
        }
        appendLine("Scrivi in italiano per $school. Compito: $scope. Argomento: $topic. Materia: $subject.")
        appendLine("Obiettivi: $goals. Prerequisiti: $prerequisites. Difficoltà: $difficulty. Lingua: $language.")
        appendLine("Includi: $include. Escludi: $exclude. Operazioni cognitive: ${skills.joinToString()}.")
        if(context.isNotBlank()) appendLine("Usa come riferimento didattico, senza ripeterne i contenitori:\n<context>\n$context\n</context>")
        appendLine("Solo testo Lumina Script 2. Inizia con @LUMINA 2 e termina con @FINE_LUMINA. Mai JSON, Markdown, commenti, ID o dati personali. Un marcatore per riga. Nessun segnaposto.")
        if(!partial) appendLine("Un @REGNO seguito dal nome, con esattamente $paths @AVVENTURA. Ogni avventura ha $chapters capitoli.")
        if(!partial && relic) appendLine("Subito dopo ciascun titolo di avventura crea una sola riga @RELIQUIA nome | breve storia | caratteristica. Sostituisci i tre valori. Scegli la caratteristica fra Intelligenza, Impegno, Concentrazione e Crescita. Non scrivere punteggi o prezzi.")
        if(!partial || scope=="Capitolo") appendLine("${if(partial) "Un solo" else "Per ogni"} @CAPITOLO: titolo, @AMBIENTE con un nome, @NARRAZIONE con una breve scena, poi $units tappe. Ambienti: ${SoundRouting.settings.joinToString()}.")
        if(!fragment) {
            if(scope=="Tappa") appendLine("Una sola @TAPPA. Nessun regno, avventura o capitolo.")
            if(scope=="Capitolo") appendLine("Inizia direttamente con @CAPITOLO dopo l’intestazione.")
            if(scope=="Tappa") appendLine("Usa @TAPPA titolo. Dopo l’ultimo @FINE_QUIZ chiudi con @FINE_TAPPA e poi @FINE_LUMINA.")
            else appendLine("Usa @TAPPA titolo. Tappa e blocco coincidono. Chiudi ogni livello aperto con @FINE_TAPPA, @FINE_CAPITOLO, @FINE_AVVENTURA, @FINE_REGNO in ordine inverso, prima del fratello successivo.")
            if(reviewEvery>0) appendLine("Ogni $reviewEvery tappe prevedi un ripasso incluso nel totale, solo su argomenti già incontrati.")
            else appendLine("Tra capitoli riprendi solo conoscenze già introdotte.")
        } else appendLine("Invia soltanto $scope per la tappa selezionata, senza @REGNO, @AVVENTURA, @CAPITOLO o @TAPPA.")
        if(index) {
            appendLine("SOLO INDICE. Ogni @TAPPA ha il titolo e poi @FINE_TAPPA. Niente letture, quiz o soluzioni.")
        } else {
            if(scope!="Quiz") {
                appendLine("Prima di ogni gruppo di quiz scrivi $readings letture per tappa, circa ${this@ScriptSpec.length} ${if(lines) "righe esplicite" else "parole"} ciascuna. Esuberi ammessi. Formato di ogni lettura:")
                appendLine("@LETTURA titolo\nTesto su una o più righe\n@CONCETTO nome | definizione\n@FINE_LETTURA")
            }
            if(scope=="Letture") appendLine("Solo letture, nessun quiz.")
            else {
                appendLine("$total quiz chiusi diversi per tappa. Tutte le risposte devono essere ricavabili dalle letture. Mai domande aperte.")
                if(mix) appendLine("Per tappa esattamente ${single*multiplier} @QUIZ, ${multiple*multiplier} @QUIZ_MULTIPLO e ${binary*multiplier} @VERO_FALSO.")
                if(multiplayer) appendLine("Crea $each coppie consecutive sulla stessa lettura. Due domande diverse per coppia, stessa tipologia e difficoltà. Niente parafrasi reciproche. Lumina le distribuirà ai due giocatori.")
                appendLine("Usa @QUIZ domanda (singola) oppure @QUIZ_MULTIPLO domanda. Scrivi $alternatives opzioni, una per riga con A) B) C) ecc. Usa numeri 1) 2) ecc. se oltre 26.")
                appendLine("Poi @SOLUZIONE B per una sola risposta oppure @SOLUZIONE A,C per più risposte corrette. Usa soltanto lettere o numeri presenti, mai il testo.")
                appendLine("Per @VERO_FALSO affermazione non creare opzioni. Scrivi @SOLUZIONE VERO oppure @SOLUZIONE FALSO.")
                appendLine("Dopo ogni soluzione scrivi tutte queste righe, adattandole alla domanda:")
                appendLine("@SPIEGAZIONE motivazione\n@AIUTO 1 indizio\n@AIUTO 2 suggerimento\n@AIUTO 3 esempio guidato\n@AIUTO 4 soluzione spiegata\n@CONCETTO nome\n@DIFFICOLTA 1\n@FINE_QUIZ")
                appendLine("Difficoltà 1, 2 o 3. Ripeti il nome esatto del concetto. Controlla in silenzio conteggi, soluzioni e duplicati prima di rispondere.")
            }
        }
        append("Ultima riga obbligatoria: @FINE_LUMINA")
    }
}

fun Adventure.scriptContext(chapter:Chapter?, unit:UnitContent?, scope:String):String = buildString {
    appendLine("$subject / $title")
    chapters.forEachIndexed { i,c ->
        appendLine("${i+1}. ${c.title} · ${c.units.joinToString { it.title }}")
        if(chapter==null || i<=chapters.indexOf(chapter)) {
            appendLine("Nuclei: ${c.concepts.joinToString { it.title+" "+it.definition }}")
            c.units.takeWhile { it.id!=unit?.id }.forEach { u ->
                val readings=u.activities.filter { it.type==ActivityType.TEXT }
                if(readings.isNotEmpty()) appendLine("Già trattato: ${readings.joinToString { it.prompt }}")
            }
        }
    }
    chapter?.let { appendLine("Capitolo di destinazione: ${it.title}. ${it.narrative}") }
    unit?.let { u ->
        appendLine("Tappa di destinazione: ${u.title}")
        if(scope=="Quiz") appendLine(u.activities.filter { it.type==ActivityType.TEXT }.joinToString("\n") { it.prompt+"\n"+it.body })
        if(scope=="Letture" || scope=="Quiz") appendLine("Quiz esistenti: "+u.activities.filter { it.type in AiAuthoring.quizTypes }.joinToString { it.prompt })
    }
}

fun repairPrompt(unit:UnitContent, quiz:Activity, reason:String, readings:List<Activity> = emptyList()):String {
    val reference=(unit.activities+readings).filter { it.type==ActivityType.TEXT }.distinctBy { it.id }
    val choices=quiz.options.mapIndexed { i,o -> "${i+1}) ${o.text}" }.joinToString("\n")
    return """Correggi soltanto questo quiz di tipo ${quiz.type.title}. Tappa: ${unit.title}.
Problema: $reason
Lettura di riferimento:
${reference.joinToString("\n") { it.prompt+"\n"+it.body }}
Domanda originale: ${quiz.prompt}
$choices
${ScriptSpec(scope="Quiz",topic=unit.title,quizzes=1,alternatives=quiz.options.size.coerceAtLeast(2)).prompt()}
Mantieni la stessa tipologia. Restituisci un solo quiz, senza altre attività."""
}
