package it.lumina.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.*
import it.lumina.domain.*

@Composable fun AiPanel(data:AppData,vm:LuminaViewModel,busy:Boolean) {
    var scope by remember { mutableStateOf("Avventura") }; var topic by remember { mutableStateOf("") }; var school by remember { mutableStateOf("Terza media") }
    var adventures by remember { mutableStateOf("1") }
    var chapters by remember { mutableStateOf("1") }; var units by remember { mutableStateOf("3") }; var readings by remember { mutableStateOf("2") }; var quizzes by remember { mutableStateOf("5") }; var length by remember { mutableStateOf("100") }; var lines by remember { mutableStateOf(false) }
    var target by remember { mutableStateOf<String?>(null) }; var chapterId by remember { mutableStateOf<String?>(null) }; var unitId by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }; var parsed by remember { mutableStateOf<List<Adventure>?>(null) }; var message by remember { mutableStateOf("") }
    var multiplayer by remember { mutableStateOf(false) }
    var replace by remember { mutableStateOf(false) }; var confirming by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }; var showResult by remember { mutableStateOf(false) }
    var resultSuccess by remember { mutableStateOf(false) }; var resultText by remember { mutableStateOf("") }
    var resultPreview by remember { mutableStateOf<List<Activity>?>(null) }
    val coroutineScope=rememberCoroutineScope(); val keyboard=LocalSoftwareKeyboardController.current
    val context=LocalContext.current
    val destination=data.adventures.find { it.id==target }?.let { LuminaJson.decodeFromString<Adventure>(it.draft) }
    val chapter=destination?.chapters?.find { it.id==chapterId }; val unit=chapter?.units?.find { it.id==unitId }
    fun copy(text:String) { context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Lumina",text)); message="Copiato negli appunti." }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Crea da testo AI",style=MaterialTheme.typography.headlineMedium)
        Text("Usa un assistente esterno a tua scelta. Lumina non invia dati e non richiede chiavi API. Rivedi sempre accuratezza e soluzioni prima di pubblicare.")
        listOf("Regno","Avventura","Capitolo","Tappa","Letture","Quiz").forEach { value -> FilterChip(scope==value,{ scope=value; parsed=null },label={ Text(value) }) }
        if(scope !in listOf("Regno","Avventura")) {
            Text("Destinazione nella bozza")
            data.adventures.forEach { a -> FilterChip(target==a.id,{ target=a.id; chapterId=null; unitId=null },label={ Text(a.title) }) }
            if(scope!="Capitolo" || replace) destination?.chapters?.forEach { c -> FilterChip(chapterId==c.id,{ chapterId=c.id; unitId=null },label={ Text(c.title) }) }
            if(scope in listOf("Letture","Quiz") || scope=="Tappa" && replace) chapter?.units?.forEach { u -> FilterChip(unitId==u.id,{ unitId=u.id },label={ Text(u.title) }) }
            SettingToggle("Sostituisci l’elemento selezionato anziché aggiungere",replace) { replace=it }
        }
        OutlinedTextField(topic,{ topic=it },label={ Text("Argomenti e obiettivi") },modifier=Modifier.fillMaxWidth())
        OutlinedTextField(school,{ school=it },label={ Text("Classe / destinatari") })
        listOf(Triple("Avventure nel Regno",adventures,{ s:String -> adventures=s }),Triple("Capitoli per avventura",chapters,{ s:String -> chapters=s }),Triple("Tappe per capitolo",units,{ s:String -> units=s }),Triple("Letture per tappa",readings,{ s:String -> readings=s }),Triple(if(multiplayer) "Quiz per giocatore per tappa" else "Quiz per tappa",quizzes,{ s:String -> quizzes=s }),Triple("Lunghezza indicativa per lettura",length,{ s:String -> length=s })).forEach { (label,value,update) -> OutlinedTextField(value,{ update(it.filter(Char::isDigit)) },label={ Text(label) }) }
        SettingToggle("Prepara quiz distinti per due giocatori",multiplayer) { multiplayer=it }
        SettingToggle("Misura in righe anziché parole",lines) { lines=it }
        OutlinedButton(onClick={ copy(AiAuthoring.prompt(scope,"$topic. Numero di avventure richieste nel Regno: ${adventures.toIntOrNull() ?: 1}. ${if(multiplayer) "Prepara domande tutte differenti ma di difficoltà comparabile per due giocatori sulle stesse letture, senza riformulazioni della stessa domanda." else ""}",school,chapters.toIntOrNull() ?: 1,units.toIntOrNull() ?: 1,readings.toIntOrNull() ?: 1,(quizzes.toIntOrNull() ?: 1)*(if(multiplayer) 2 else 1),length.toIntOrNull() ?: 100,lines,listOfNotNull(destination?.subject,destination?.title,chapter?.title,unit?.title,unit?.activities?.filter { it.type==ActivityType.TEXT }?.joinToString("\n") { it.prompt+"\n"+it.body },chapter?.concepts?.joinToString("\n") { it.title+": "+it.definition }).joinToString(" / "))) },enabled=topic.isNotBlank()) { Text("Copia prompt") }
        OutlinedTextField(input,{ input=it; parsed=null },label={ Text("Incolla il risultato strutturato dell’AI") },modifier=Modifier.fillMaxWidth().heightIn(max=260.dp),minLines=6,maxLines=8,enabled=!checking)
        MetalButton(onClick={
            keyboard?.hide(); val source=input; checking=true; parsed=null
            coroutineScope.launch {
                try {
                    val result=withContext(Dispatchers.Default) { AiAuthoring.inspect(source) }
                    parsed=result.adventures; resultSuccess=true
                    resultText="${result.adventures.size} avventure · ${result.adventures.sumOf { it.chapters.size }} capitoli · ${result.adventures.sumOf { it.units().size }} tappe · ${result.adventures.sumOf { it.activities().count { a -> a.type in AiAuthoring.quizTypes } }} quiz.\n"+result.warnings.joinToString("\n")+"\nControlla l’anteprima, poi usa Salva come bozza. Nulla è ancora stato salvato."
                } catch(e:CancellationException) { throw e }
                catch(e:Exception) { resultSuccess=false; resultText=e.message ?: "Controllo non riuscito: verifica il testo incollato." }
                finally { checking=false }
                message=resultText; showResult=true
            }
        },enabled=!busy && !checking) { Text(if(checking) "Controllo in corso…" else "Controlla e mostra anteprima") }
        if(checking) LinearProgressIndicator(Modifier.fillMaxWidth())
        if(message.isNotBlank()) Text(message)
        if(parsed==null && message.isNotBlank()) TextButton(onClick={ copy("Correggi il precedente documento Lumina mantenendo i contenuti validi. Errori segnalati: $message. Restituisci l’intero JSON corretto.") }) { Text("Copia richiesta di correzione") }
        parsed?.forEach { a ->
            Text("${a.subject} / ${a.title}: ${a.chapters.size} capitoli, ${a.units().size} tappe")
            a.units().forEach { u -> Text("${u.title}: ${u.activities.count { it.type==ActivityType.TEXT }} letture, ${u.activities.count { it.type in AiAuthoring.quizTypes }} quiz") }
            var preview by remember { mutableStateOf(false) }
            TextButton(onClick={ preview=true }) { Text("Anteprima ${a.title}") }
            if(preview) PreviewDialog(a.activities()) { preview=false }
        }
        if(parsed!=null) MetalButton(onClick={ confirming=true },enabled=!busy && (scope in listOf("Regno","Avventura") || destination!=null && (scope=="Capitolo" || chapter!=null) && (scope !in listOf("Letture","Quiz") && !(scope=="Tappa" && replace) || unit!=null))) { Text("Salva come bozza") }
    }
    if(showResult) AlertDialog(onDismissRequest={ showResult=false },title={ Text(if(resultSuccess) "Documento pronto per l’anteprima" else "Importazione da correggere") },text={ Text(resultText,Modifier.heightIn(max=420.dp).verticalScroll(rememberScrollState())) },confirmButton={ TextButton(onClick={ showResult=false; if(resultSuccess) resultPreview=parsed?.firstOrNull()?.activities() }) { Text(if(resultSuccess) "Apri anteprima" else "Torna al testo") } },dismissButton={ TextButton(onClick={ showResult=false }) { Text("Chiudi") } })
    resultPreview?.let { activities -> PreviewDialog(activities) { resultPreview=null } }
    if(confirming) AlertDialog(onDismissRequest={ confirming=false },title={ Text("Conferma inserimento") },text={ Text("${if(replace) "Sostituzione" else "Aggiunta"} nell’ambito $scope. Le versioni pubblicate e lo storico restano conservati. Dovrai pubblicare la bozza per renderla visibile agli alunni.") },confirmButton={ TextButton(onClick={ vm.action {
        val generated=requireNotNull(parsed)
        if(scope in listOf("Regno","Avventura")) generated.forEach { vm.repository.saveDraft(it) }
        else {
            require(generated.size==1) { "Per un inserimento parziale serve una sola avventura contenitore." }
            val source=generated.single(); val dest=requireNotNull(destination)
            val updated=when(scope) {
                "Capitolo" -> { require(source.chapters.size==1); dest.copy(chapters=if(replace) dest.chapters.map { if(it.id==chapterId) source.chapters.single() else it } else dest.chapters+source.chapters) }
                else -> {
                    require(source.chapters.size==1 && source.units().size==1) { "Serve una sola tappa contenitore." }
                    val incoming=source.units().single(); val c=requireNotNull(chapter)
                    val next=if(scope=="Tappa") c.copy(units=if(replace) c.units.map { if(it.id==unitId) incoming else it } else c.units+incoming)
                    else { val u=requireNotNull(unit); val selected=incoming.activities.filter { if(scope=="Letture") it.type==ActivityType.TEXT else it.type in AiAuthoring.quizTypes }; val retained=if(replace) u.activities.filterNot { if(scope=="Letture") it.type==ActivityType.TEXT else it.type in AiAuthoring.quizTypes } else u.activities; val activities=(retained+selected).sortedBy { it.type!=ActivityType.TEXT }; c.copy(units=c.units.map { if(it.id==u.id) u.copy(activities=activities) else it }) }
                    dest.copy(chapters=dest.chapters.map { if(it.id==c.id) next.copy(concepts=next.concepts+source.chapters.single().concepts) else it })
                }
            }
            vm.repository.saveDraft(updated)
        }
        confirming=false; parsed=null; input=""; message="Bozza salvata. Aprila in Percorsi per modificarla e pubblicarla."
    } },enabled=!busy) { Text("Conferma") } },dismissButton={ TextButton(onClick={ confirming=false }) { Text("Annulla") } })
}
