package it.lumina.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import it.lumina.domain.*
import kotlinx.coroutines.*

@Composable
fun AiPanel(data:AppData,vm:LuminaViewModel,busy:Boolean) {
    val state=vm.authoring
    val spec=state.spec
    val row=data.adventures.find { spec.partial && it.id==state.target }
    val dest=remember(row) { row?.let { LuminaJson.decodeFromString<Adventure>(it.draft) } }
    val chapter=dest?.chapters?.find { it.id==state.chapter }
    val unit=chapter?.units?.find { it.id==state.unit }
    val develop=spec.scope=="Capitolo" && state.replace && chapter!=null && chapter.units.isNotEmpty() &&
        chapter.units.all { it.activities.isEmpty() }
    val request=if(develop) spec.copy(units=requireNotNull(chapter).units.size) else spec
    val usable=!spec.partial || dest!=null && when(spec.scope) {
        "Capitolo" -> !state.replace || chapter!=null
        "Tappa" -> chapter!=null && (!state.replace || unit!=null)
        else -> unit!=null
    }
    var settings by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var showResult by remember { mutableStateOf(false) }
    var confirming by remember { mutableStateOf(false) }
    var center by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<List<Activity>?>(null) }
    var failed by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    val keyboard=LocalSoftwareKeyboardController.current
    val context=LocalContext.current
    val report=state.report
    val valid=remember(report) { report?.takeUnless { it.structural }?.validDrafts().orEmpty() }
    val hasContent=valid.any { it.activities().isNotEmpty() } || spec.index
    val canSave=usable && hasContent && report!=null && !report.structural &&
        state.checkedTarget==row?.draft && !(state.replace && report.invalidIds.isNotEmpty())
    fun copy(value:String) {
        vm.gate.authorize()
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Lumina",value))
        state.message="Copiato negli appunti."
    }
    fun inspect(doc:ScriptDocument?=null) {
        val text=state.input
        val revision=state.revision
        keyboard?.hide()
        checking=true
        scope.launch {
            try {
                val result=withContext(Dispatchers.Default) {
                    ScriptReviewEngine.check(doc ?: LuminaScript.read(text,request),request)
                }
                if(revision!=state.revision) return@launch
                if(doc!=null) state.corrected=doc
                state.report=result
                state.checkedTarget=row?.draft
                failed=false
                state.message=result.summary
                showResult=true
            } catch(e:CancellationException) { throw e }
            catch(e:Exception) {
                if(revision!=state.revision) return@launch
                state.message=e.message ?: "Controlla il testo incollato."
                failed=true
                showResult=true
            } finally { checking=false }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Lumina Script 2",style=MaterialTheme.typography.headlineMedium)
        Text("Copia il prompt in un assistente esterno. Incolla la risposta qui. Nessuna chiave API. Controlla contenuti e soluzioni prima di pubblicare.")
        OutlinedButton(onClick={ state.openStudio=true }) { Text("Avventure lunghe con ChatGPT") }
        Text("Che cosa vuoi creare?",style=MaterialTheme.typography.titleMedium)
        listOf(listOf("Regno","Avventura","Indice"),listOf("Capitolo","Tappa","Letture","Quiz")).forEach { group ->
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                group.forEach { label ->
                    FilterChip(spec.scope==label,{ state.configure(spec.copy(scope=label)) },label={ Text(label) })
                }
            }
        }
        if(spec.index) Text("Crea solo la struttura. Dopo il controllo puoi salvarla, modificarla in Percorsi e svilupparla per capitoli o tappe.")
        else if(!spec.partial) Text("Per percorsi lunghi inizia da Indice. Puoi poi generare un capitolo alla volta.")
        ScriptDestination(state,data,dest)
        OutlinedTextField(spec.topic,{ state.configure(spec.copy(topic=it)) },label={ Text("Argomenti e obiettivi") },modifier=Modifier.fillMaxWidth())
        OutlinedButton(onClick={ settings=!settings }) { Text(if(settings) "Chiudi impostazioni" else "Configura struttura e didattica") }
        if(settings) ScriptSettings(spec,state::configure)
        Text(buildString {
            append(spec.school)
            if(!spec.partial) append(" · ${spec.paths} avv. · ${spec.chapterCount} cap. per avventura")
            if(!spec.fragment) append(" · ${request.unitCount} tappe per capitolo")
            if(!spec.index && spec.scope!="Quiz") append(" · ${spec.readings} letture")
            if(!spec.index && spec.scope!="Letture") append(" · ${spec.total} quiz per tappa")
        })
        MetalButton(onClick={
            val outline=if(develop) "\nMantieni esattamente titoli e ordine di queste tappe: "+
                requireNotNull(chapter).units.joinToString(" / ") { it.title } else ""
            try { copy(request.prompt(dest?.scriptContext(chapter,unit,spec.scope).orEmpty()+outline)) }
            catch(e:Exception) { state.message=e.message ?: "Verifica le impostazioni." }
        },enabled=usable && !busy) { Text("Copia prompt") }
        if(!usable) Text("Seleziona la destinazione prima di generare o salvare.")
        HorizontalDivider()
        Text("Importa la risposta",style=MaterialTheme.typography.titleLarge)
        Text("Riconoscimento automatico di Script 2 e JSON precedente. Dopo il selettore file reinserisci il PIN.")
        OutlinedButton(onClick={ vm.gate.authorize(); vm.transfer.value=TransferPlan("script") },enabled=!busy && !checking) {
            Text("Apri file .txt o .json")
        }
        state.excludedSource?.let { original ->
            Text("Ultimo salvataggio parziale. Il testo originale è disponibile in memoria finché l’app resta aperta.")
            OutlinedButton(onClick={ copy(original) }) { Text("Copia originale con attività escluse") }
        }
        if(state.corrected!=null) {
            Text("Il controllo e il salvataggio includono le correzioni. Qui sotto vedi il testo originale. Cambiare ambito o tornare al testo elimina le correzioni.")
            TextButton(onClick={ state.update(state.input) }) { Text("Scarta correzioni e torna al testo") }
        }
        OutlinedTextField(state.input,{ state.update(it); failed=false },label={ Text("Incolla il risultato strutturato dell’AI") },
            modifier=Modifier.fillMaxWidth().heightIn(max=260.dp),minLines=6,maxLines=8,readOnly=state.corrected!=null,enabled=!checking && !busy)
        MetalButton(onClick={ inspect(state.corrected) },enabled=!busy && !checking) {
            Text(if(checking) "Controllo in corso…" else "Controlla e mostra anteprima")
        }
        if(checking) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(state.message.isNotBlank()) Text(state.message)
        if(failed && report==null && state.message.isNotBlank()) TextButton(onClick={
            copy("Correggi solo il documento precedente senza cambiare i contenuti. Errore rilevato: ${state.message}. Mantieni il formato di origine. Restituisci solo il testo corretto.")
        }) { Text("Copia richiesta di correzione") }
        if(report!=null) {
            Text(if(report.document.legacy) "Formato riconosciuto · JSON" else "Formato riconosciuto · Lumina Script 2")
            OutlinedButton(onClick={ center=true }) { Text("Centro di validazione · ${report.issues.size} segnalazioni") }
            if(report.invalidIds.isNotEmpty()) Text("${report.invalidIds.size} attività escluse dalla bozza parziale. Per sostituire contenuti esistenti, correggile prima.")
            if(report.structural) Text("Controlla gli errori di struttura nel centro di validazione.",color=MaterialTheme.colorScheme.error)
            if(!hasContent && !spec.index) Text("Non ci sono attività valide. Per la sola struttura seleziona Indice.")
            if(state.checkedTarget!=row?.draft) Text("Destinazione modificata. Ripeti il controllo.")
            valid.forEach { a ->
                Text("${a.subject} / ${a.title} · ${a.chapters.size} capitoli · ${a.units().size} tappe")
                a.relic?.let { Text("Reliquia · ${it.title} · ${Treasury.stats[it.stat]}\n${it.story}") }
                if(spec.index) a.chapters.forEach { c ->
                    Text("${c.title}\n"+c.units.joinToString("\n") { "• ${it.title}" })
                }
                if(a.activities().isNotEmpty()) TextButton(onClick={ preview=a.activities() }) { Text("Anteprima ${a.title}") }
            }
            MetalButton(onClick={ confirming=true },enabled=canSave && !busy && !checking) {
                Text(when {
                    spec.index -> "Approva e salva indice"
                    report.invalidIds.isNotEmpty() -> "Salva solo attività valide"
                    else -> "Salva come bozza"
                })
            }
        }
        if(state.savedIds.isNotEmpty() && report==null) {
            data.adventures.filter { it.id in state.savedIds }.forEach { saved ->
                Text("Continua · ${saved.title}",style=MaterialTheme.typography.titleMedium)
                val savedPath=remember(saved) { LuminaJson.decodeFromString<Adventure>(saved.draft) }
                listOf("Capitolo","Tappa").forEach { label ->
                    OutlinedButton(onClick={
                        val next=savedPath.chapters.firstOrNull { c ->
                            if(label=="Capitolo") c.units.isNotEmpty() && c.units.all { it.activities.isEmpty() }
                            else c.units.any { it.activities.isEmpty() }
                        }
                        state.configure(spec.copy(scope=label,subject=savedPath.subject))
                        state.replace=next!=null
                        state.select(saved.id,next?.id,if(label=="Tappa") next?.units?.firstOrNull { it.activities.isEmpty() }?.id else null)
                        settings=false
                    }) { Text(if(label=="Capitolo") "Sviluppa per capitoli" else "Sviluppa per tappe") }
                }
            }
        }
    }
    if(showResult) {
        val ok=report!=null && !report.structural && report.invalidIds.isEmpty()
        val first=valid.firstOrNull()?.activities().orEmpty()
        ManuscriptDialog(onDismissRequest={ showResult=false },title={ Text(if(ok) "Documento pronto per l’anteprima" else "Importazione da correggere") },
            text={ Text(state.message+"\nNessun dato ancora salvato.",Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())) },
            confirmButton={ TextButton(onClick={
                showResult=false
                if(ok && first.isNotEmpty()) preview=first else if(report!=null) center=true
            }) { Text(if(report==null) "Torna al testo" else if(ok && first.isNotEmpty()) "Apri anteprima" else "Apri controlli") } },
            dismissButton={ TextButton(onClick={ showResult=false }) { Text("Chiudi") } })
    }
    preview?.let { PreviewDialog(it) { preview=null } }
    if(report!=null) {
        val edit=state.edit
        if(edit!=null) RepairDialog(edit,report,unit?.activities.orEmpty(),::copy,{ state.edit=null; center=true }) {
            state.edit=null
            inspect(report.document.edit(it.id,it))
        } else if(center) ReviewCenter(report,{ center=false }) { state.edit=it; center=false }
    }
    state.pendingFile?.let { text ->
        ManuscriptDialog(onDismissRequest={ state.pendingFile=null },title={ Text("Sostituire il testo in lavorazione?") },
            text={ Text("L’importazione precedente e le correzioni non salvate verranno sostituite.") },
            confirmButton={ TextButton(onClick={ state.update(text); state.pendingFile=null }) { Text("Carica file") } },
            dismissButton={ TextButton(onClick={ state.pendingFile=null }) { Text("Annulla") } })
    }
    if(confirming && canSave && report!=null) {
        val operation=if(state.replace) "Sostituzione integrale nella bozza" else "Aggiunta"
        ManuscriptDialog(onDismissRequest={ confirming=false },title={ Text("Conferma inserimento") },
            text={ Text("$operation · ${spec.scope}\n"+listOfNotNull(dest?.title,chapter?.title,unit?.title).joinToString(" / ")+
                "\n${report.invalidIds.size} attività escluse. Le versioni pubblicate e lo storico restano conservati. Solo il docente può pubblicare la bozza.") },
            confirmButton={ TextButton(onClick={
                val replace=state.replace
                val original=state.input
                confirming=false
                vm.action {
                    val drafts=if(spec.partial) listOf(mergeScript(requireNotNull(dest),valid.single(),spec.scope,chapter?.id,unit?.id,replace)) else valid
                    vm.repository.saveAuthoring(drafts,row)
                    state.savedIds=drafts.map { it.id }.toSet()
                    if(report.invalidIds.isNotEmpty()) state.excludedSource=original
                    state.update("")
                    state.message="Bozza salvata. Aprila in Percorsi per modificarla e pubblicarla."
                }
            },enabled=!busy) { Text("Conferma") } },
            dismissButton={ TextButton(onClick={ confirming=false }) { Text("Annulla") } })
    }
}
