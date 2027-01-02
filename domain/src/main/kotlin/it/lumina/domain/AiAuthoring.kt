package it.lumina.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.decodeFromJsonElement

@Serializable data class AiDocument(val format:String="lumina-authoring-1",val adventures:List<Adventure>)
object AiAuthoring {
    val quizTypes=setOf(ActivityType.SINGLE,ActivityType.MULTIPLE,ActivityType.TRUE_FALSE,ActivityType.MATCH)
    data class ImportResult(val adventures:List<Adventure>,val warnings:List<String>)
    fun parse(text:String):List<Adventure> = inspect(text).adventures
    fun inspect(text:String):ImportResult {
        require(text.length<=2_000_000) { "Il testo supera 2 milioni di caratteri. Dividilo in capitoli." }
        val clean=text.trim().removePrefix("\uFEFF").removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        require(clean.isNotBlank()) { "Incolla prima il documento prodotto dall’AI." }
        val warnings=mutableListOf<String>()
        val normalized=AiCompatibility.brackets(clean)
        if(normalized!=clean) warnings.add("Rimossi gli escape Markdown davanti alle parentesi degli elenchi. I testi delle letture non sono stati modificati.")
        val document=try {
            LuminaJson.decodeFromJsonElement<AiDocument>(AiCompatibility.concepts(LuminaJson.parseToJsonElement(normalized),warnings))
        } catch(e:Exception) {
            throw IllegalArgumentException("Documento non leggibile. Controlla il formato JSON e il campo indicato. Nessun contenuto è stato salvato.\n"+(e.message ?: "Struttura non valida.").take(1200),e)
        }
        require(document.format=="lumina-authoring-1" && document.adventures.isNotEmpty()) { "Formato non riconosciuto o nessuna avventura." }
        val adventures=document.adventures.map { adventure ->
            val errors=Validator.adventure(adventure)+structureErrors(adventure)
            require(errors.isEmpty()) { "Correggi questi elementi prima dell’importazione:\n"+errors.take(20).joinToString("\n") }
            adventure.independentCopy().copy(title=adventure.title,rules=adventure.rules.copy(unlock=UnlockMode.COMPLETION))
        }
        return ImportResult(adventures,warnings)
    }
    fun structureErrors(a:Adventure):List<String> = buildList {
        a.units().forEach { unit ->
            if(unit.activities.none { it.type==ActivityType.TEXT }) add("${unit.title}: manca una lettura.")
            var quizSeen=false
            unit.activities.forEach { activity ->
                if(activity.type in quizTypes) quizSeen=true
                if(activity.type==ActivityType.TEXT && quizSeen) add("${unit.title}: sposta le letture prima dei quiz.")
                if(activity.type !in quizTypes && activity.type!=ActivityType.TEXT && activity.type!=ActivityType.REFLECTION) add("${unit.title} · converti ${activity.type.title} in scelta, vero/falso o abbinamento.")
            }
        }
    }
    fun words(text:String)=Regex("\\S+").findAll(text.trim()).count()
    fun outputSchema():String = requireNotNull(javaClass.getResourceAsStream("/authoring/schema.json")) { "Schema del prompt non disponibile." }.bufferedReader().use { it.readText() }
    fun prompt(scope:String,topic:String,school:String,chapters:Int,units:Int,readings:Int,quizzes:Int,length:Int,lines:Boolean,context:String):String {
        val concept=Concept(id="concept-1",title="Comprensione del testo",definition="Comprendere le informazioni esplicitamente presenti nella lettura.")
        val example=Adventure(title="Titolo avventura",subject="Materia",chapters=listOf(Chapter(title="Titolo capitolo",concepts=listOf(concept),units=listOf(UnitContent(title="Titolo tappa",activities=listOf(
            Activity(type=ActivityType.TEXT,title="Lettura",prompt="Titolo lettura",body="Testo informativo",concepts=listOf(concept.id),reviewable=false),
            Activity(type=ActivityType.SINGLE,title="Quiz",prompt="Domanda sul testo",options=listOf(Option(id="a",text="Risposta corretta"),Option(id="b",text="Distrattore")),answers=listOf("a"),concepts=listOf(concept.id),explanation="Spiegazione",hints=listOf("Indizio","Suggerimento","Esempio","Soluzione spiegata"))
        ))))))
        return """Prepara contenuti didattici in italiano per $school. Ambito richiesto: $scope. Argomenti e obiettivi: $topic.
Gerarchia: Regno > Avventura > Capitolo > Tappa. Tappa e blocco sono sinonimi.
Quantità richieste: $chapters capitoli per avventura, $units tappe per capitolo, $readings letture e $quizzes quiz per tappa. Per ogni lettura circa $length ${if(lines) "righe di testo con interruzioni esplicite" else "parole"}; esuberi ragionevoli ammessi.
Solo SINGLE, MULTIPLE, TRUE_FALSE per domande; TEXT per letture. Ogni tappa presenta prima le letture, poi quiz pertinenti. Inserisci spiegazioni e quattro aiuti progressivi. Nessun dato personale. Non inserire domande aperte. Ripassi tra capitoli solo su conoscenze già introdotte.
Per capitolo/tappa/letture/quiz restituisci una sola avventura contenitore con un capitolo; per tappa/letture/quiz una sola tappa. L'app estrarrà l'elemento richiesto. Per un Regno puoi restituire più avventure con la stessa materia.
Contesto didattico della destinazione: $context
Restituisci soltanto JSON valido nel formato dell'esempio seguente. Sostituisci tutti i contenuti, genera ID univoci e mantieni coerenti i riferimenti; answers contiene gli ID delle opzioni corrette. TRUE_FALSE ha due opzioni. Nei capitoli concepts deve contenere oggetti {"id":"concept-id","title":"Nome nucleo","definition":"Definizione"}; nelle attività concepts contiene soltanto gli ID dichiarati. Non usare escape Markdown davanti alle parentesi degli array. Non aggiungere campi sconosciuti. Non dichiarare fonti non verificate.
CONTRATTO OBBLIGATORIO DI OUTPUT
1. Restituisci un solo oggetto JSON completo: nessuna introduzione, spiegazione esterna, recinzione Markdown, commento, virgola finale o segnaposto (...).
2. Usa esattamente i nomi, i tipi e i campi obbligatori dello schema seguente. Non aggiungere proprietà. Usa doppie virgolette JSON, non virgolette tipografiche per delimitare le stringhe.
3. Le parentesi degli array sono [ e ], mai precedute da backslash. Nelle stringhe rappresenta gli a capo con l'escape JSON \n, senza raddoppiare il backslash.
4. chapters[].concepts è un elenco di oggetti id/title/definition. activities[].concepts è un elenco degli ID di quegli oggetti, mai di nomi liberi. Dichiara ogni nucleo citato, con una definizione didattica. Non inventare alias o riferimenti non definiti.
5. Ogni risposta in answers deve essere l'ID di un'opzione della stessa domanda. SINGLE e TRUE_FALSE hanno una sola soluzione; MULTIPLE ha più soluzioni. TEXT ha options e answers vuoti. TRUE_FALSE ha esattamente due opzioni: Vero e Falso.
6. Identificativi univoci e riferimenti coerenti; nessuna duplicazione accidentale di capitoli, tappe o quiz. Rispetta le quantità richieste; la lunghezza delle letture resta indicativa. Non eliminare sezioni per abbreviare la risposta.
7. Prima di rispondere controlla in silenzio: JSON completo e parsabile, schema, quantità, tutti i riferimenti, soluzioni e corrispondenza tra letture e quiz. Correggi ogni errore prima di restituire il documento. Non includere la lista di controllo nella risposta.
SCHEMA JSON DI GENERAZIONE
${outputSchema()}
ESEMPIO STRUTTURALE COMPLETO (sostituisci i contenuti e adatta le quantità; conserva la struttura)
${LuminaJson.encodeToString(AiDocument(adventures=listOf(example)))}"""
    }
}
