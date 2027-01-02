package it.lumina.app.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import it.lumina.domain.*

internal enum class AuthoringGoal { CREATE, COMPLETE, REVIEW }

/** Kept in memory across the external assistant, rotation and the file picker.
 * No document, reading or PIN is placed in the Android saved-instance-state bundle. */
internal class AuthoringState {
    var goal by mutableStateOf(AuthoringGoal.CREATE)
        private set
    var detected by mutableStateOf<Adventure?>(null)
    var importedOutline by mutableStateOf<Adventure?>(null)
        private set
    var completedDraft by mutableStateOf<Adventure?>(null)
    var oneAtATime by mutableStateOf(false)
        private set
    var spec by mutableStateOf(ScriptSpec())
    var strictJson by mutableStateOf(true)
        private set
    var matchCounts by mutableStateOf(true)
        private set
    var validationError by mutableStateOf<String?>(null)
    var fileInput by mutableStateOf(false)
        private set
    var target by mutableStateOf<String?>(null)
    var chapter by mutableStateOf<String?>(null)
    var unit by mutableStateOf<String?>(null)
    var replace by mutableStateOf(false)
    var input by mutableStateOf("")
    var corrected by mutableStateOf<ScriptDocument?>(null)
    var excludedSource by mutableStateOf<String?>(null)
    var report by mutableStateOf<ScriptReview?>(null)
    var message by mutableStateOf("")
    var openStudio by mutableStateOf(false)
    var sharedText by mutableStateOf<String?>(null)
    var studioInput by mutableStateOf("")
    var fileReady by mutableStateOf(false)
    var checkedTarget by mutableStateOf<String?>(null)
    var revision by mutableIntStateOf(0)
    var edit by mutableStateOf<RepairTarget?>(null)
    var savedIds by mutableStateOf<Set<String>>(emptySet())
    var pendingFile by mutableStateOf<String?>(null)

    fun chooseScope(scope:String, purpose:AuthoringGoal = AuthoringGoal.CREATE) {
        goal=purpose
        importedOutline=null
        oneAtATime=false
        if(purpose!=AuthoringGoal.CREATE) {
            strictJson=true
            matchCounts=true
        }
        replace=false
        corrected=null
        configure(spec.copy(scope=scope))
        select(null)
    }
    fun complete(outline:Adventure?=null, savedId:String?=null) {
        chooseScope("Tappa",AuthoringGoal.COMPLETE)
        importedOutline=outline
        select(savedId)
        if(outline!=null) update("")
    }
    fun stepByStep(value:Boolean) {
        oneAtATime=value
        invalidate()
    }
    fun invalidate() {
        detected=null
        completedDraft=null
        edit=null
        report=null
        checkedTarget=null
        validationError=null
        message=""
        revision++
    }
    fun format(json:Boolean) {
        if(strictJson==json) return
        if(goal!=AuthoringGoal.CREATE) chooseScope("Avventura")
        strictJson=json
        corrected=null
        invalidate()
    }
    fun compareQuantities(enabled:Boolean) {
        matchCounts=enabled
        invalidate()
    }
    fun configure(next:ScriptSpec) {
        if(spec.scope!=next.scope) {
            corrected=null
            replace=false
            chapter=null
            unit=null
        }
        spec=next
        invalidate()
    }
    fun select(path:String?,c:String?=null,u:String?=null) {
        target=path; chapter=c; unit=u; invalidate()
    }
    fun update(value:String) { input=value; fileInput=false; corrected=null; invalidate() }
    fun loadFile(value:String) {
        update(value)
        fileInput=true
        pendingFile=null
        message="File caricato. Controlla il contenuto prima di salvare."
    }
    fun receive(value:String) {
        if(input.isNotBlank()) pendingFile=value else loadFile(value)
        fileReady=true
    }
}

@Composable
private fun ScriptNumber(label:String,value:Int,change:(Int)->Unit) {
    OutlinedTextField(if(value==0) "" else value.toString(), { raw ->
        if(raw.isEmpty()) change(0)
        else raw.toIntOrNull()?.takeIf { it>=0 && it<=LuminaScript.LIMIT }?.let(change)
    },label={ Text(label) },singleLine=true,modifier=Modifier.fillMaxWidth(),
        keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
}

@Composable
internal fun ScriptSettings(s:ScriptSpec, scriptImages:Boolean=true, update:(ScriptSpec)->Unit) {
    fun edit(label:String,value:String,change:(String)->ScriptSpec):Pair<String,Pair<String,(String)->ScriptSpec>> =
        label to (value to change)
    val fields=listOf(
        edit("Materia / Regno",s.subject) { s.copy(subject=it) },
        edit("Classe / destinatari",s.school) { s.copy(school=it) },
        edit("Obiettivi",s.goals) { s.copy(goals=it) },
        edit("Prerequisiti",s.prerequisites) { s.copy(prerequisites=it) },
        edit("Difficoltà",s.difficulty) { s.copy(difficulty=it) },
        edit("Complessità linguistica",s.language) { s.copy(language=it) },
        edit("Da includere",s.include) { s.copy(include=it) },
        edit("Da escludere",s.exclude) { s.copy(exclude=it) }
    )
    fields.forEach { (name,field) ->
        OutlinedTextField(field.first,{ update(field.second(it)) },label={ Text(name) },modifier=Modifier.fillMaxWidth())
    }
    Text("Operazioni cognitive",style=MaterialTheme.typography.titleMedium)
    listOf("Memorizzazione","Comprensione","Collegamenti","Causa ed effetto","Ragionamento logico",
        "Applicazione","Interpretazione del testo","Individuazione degli errori").forEach { label ->
        SettingToggle(label,label in s.skills) { update(s.copy(skills=if(it) s.skills+label else s.skills-label)) }
    }
    if (scriptImages) {
        val images=s.imageOptions
        fun apply(next:ImageOptions) = update(s.copy(imageOptions=next))
        Text("Immagini e mappe",style=MaterialTheme.typography.titleMedium)
        SettingToggle("Chiedi proposte a ChatGPT",images.enabled) { apply(images.copy(enabled=it)) }
        if (images.enabled) {
            Text("ChatGPT indica cosa illustrare e dove. Dopo il salvataggio apri Percorsi → Modifica → Immagini per associare i file.")
            if(!s.partial) SettingToggle("Copertine di avventure e capitoli",images.cover) { apply(images.copy(cover=it)) }
            if(!s.index && s.scope!="Quiz") SettingToggle("Accompagna le letture",images.reading) { apply(images.copy(reading=it)) }
            if(!s.index && !s.fragment) SettingToggle("Mappa di riepilogo a fine tappa",images.summary) { apply(images.copy(summary=it)) }
            if(!s.index && s.scope!="Letture") SettingToggle("Illustra i quiz",images.quiz) { apply(images.copy(quiz=it)) }
            OutlinedTextField(images.style,{apply(images.copy(style=it))},label={Text("Tipo di immagine e stile")},modifier=Modifier.fillMaxWidth())
        }
    }
    Text("Quantità",style=MaterialTheme.typography.titleMedium)
    if(!s.partial) SettingToggle("Proponi una reliquia per ogni avventura",s.relic) { update(s.copy(relic=it)) }
    if(s.scope=="Regno" || s.index) ScriptNumber("Avventure nel Regno",s.adventures) { update(s.copy(adventures=it)) }
    if(!s.partial) ScriptNumber("Capitoli per avventura",s.chapters) { update(s.copy(chapters=it)) }
    if(!s.fragment && s.scope!="Tappa") {
        ScriptNumber("Tappe per capitolo",s.units) { update(s.copy(units=it)) }
        ScriptNumber("Ripasso ogni N tappe · vuoto per nessuna frequenza fissa",s.reviewEvery) { update(s.copy(reviewEvery=it)) }
    }
    if(!s.index && s.scope!="Quiz") {
        ScriptNumber("Letture per tappa",s.readings) { update(s.copy(readings=it)) }
        SettingToggle("Conta le righe anziché le parole",s.lines) { update(s.copy(lines=it)) }
        ScriptNumber(if(s.lines) "Righe indicative" else "Parole indicative",s.length) { update(s.copy(length=it)) }
    }
    if(!s.index && s.scope!="Letture") {
        SettingToggle("Multiplayer · due giocatori",s.multiplayer) { update(s.copy(multiplayer=it)) }
        val suffix=if(s.multiplayer) "per giocatore" else "per tappa"
        SettingToggle("Scegli il numero per tipologia",s.mix) { update(s.copy(mix=it)) }
        if(s.mix) {
            Text("Lascia vuoto per escludere una tipologia.")
            ScriptNumber("Scelta singola $suffix",s.single) { update(s.copy(single=it)) }
            ScriptNumber("Scelta multipla $suffix",s.multiple) { update(s.copy(multiple=it)) }
            ScriptNumber("Vero o falso $suffix",s.binary) { update(s.copy(binary=it)) }
            ScriptNumber("Abbinamenti $suffix",s.matching) { update(s.copy(matching=it)) }
        } else ScriptNumber("Quiz $suffix",s.quizzes) { update(s.copy(quizzes=it)) }
        if(!s.mix || s.single>0 || s.multiple>0)
            ScriptNumber("Alternative per domanda a scelta",s.alternatives) { update(s.copy(alternatives=it)) }
        if(!s.mix || s.matching>0) {
            ScriptNumber("Coppie per abbinamento",s.matchPairs) { update(s.copy(matchPairs=it)) }
            var chooseRelation by remember { mutableStateOf(false) }
            Box {
                OutlinedButton(onClick={ chooseRelation=true }) { Text("Relazione · ${s.matchRelation.label}") }
                DropdownMenu(chooseRelation,{ chooseRelation=false }) {
                    MatchRelation.entries.forEach { relation ->
                        DropdownMenuItem(text={ Text(relation.label) },onClick={
                            update(s.copy(matchRelation=relation))
                            chooseRelation=false
                        })
                    }
                }
            }
            Text("Un abbinamento vale un quiz. Indica almeno due coppie, ad esempio parole e definizioni o sinonimi." +
                if(s.mix) "" else " Attiva la scelta per tipologia per fissare il numero di abbinamenti.",
                style=MaterialTheme.typography.bodySmall)
        }
        Text("Totale per tappa · ${s.total} quiz")
    }
}

@Composable
internal fun ScriptDestination(state:AuthoringState,data:AppData,dest:Adventure?) {
    val s=state.spec
    if(!s.partial) return
    Text("Destinazione nella bozza",style=MaterialTheme.typography.titleMedium)
    if(data.adventures.isEmpty()) Text("Crea prima una bozza da Percorsi oppure importa un indice.")
    data.adventures.forEach { a ->
        FilterChip(state.target==a.id,{ state.select(a.id) },label={ Text(a.title) })
    }
    if(state.goal!=AuthoringGoal.REVIEW) SettingToggle("Sostituisci l’elemento selezionato anziché aggiungere",state.replace) {
        state.replace=it; state.select(state.target)
    }
    dest?.chapters?.forEachIndexed { ci,c ->
        val done=c.units.count { u -> u.activities.any { it.type==ActivityType.TEXT } && u.activities.any { it.type in AiAuthoring.quizTypes } }
        if(s.scope=="Capitolo" && !state.replace) Text("${ci+1}. ${c.title} · $done/${c.units.size} tappe con lettura e quiz")
        else FilterChip(state.chapter==c.id,{ state.select(dest.id,c.id) },
            label={ Text("${ci+1}. ${c.title} · $done/${c.units.size} tappe con lettura e quiz") })
        if(c.id==state.chapter && (s.fragment || s.scope=="Tappa" && state.replace)) c.units.forEachIndexed { i,u ->
            val status=when {
                u.activities.isEmpty() -> "Da generare"
                u.activities.none { it.type==ActivityType.TEXT } -> "Manca la lettura"
                u.activities.none { it.type in AiAuthoring.quizTypes } -> "Mancano i quiz"
                else -> "Inserita"
            }
            FilterChip(state.unit==u.id,{ state.select(dest.id,c.id,u.id) },label={ Text("${i+1}. ${u.title} · $status") })
        }
    }
}
