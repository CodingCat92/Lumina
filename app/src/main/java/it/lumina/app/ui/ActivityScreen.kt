package it.lumina.app.ui

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.lumina.app.data.*
import it.lumina.domain.*
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random

@Composable fun ActivityScreen(vm:LuminaViewModel,session:SessionRow,data:AppData,profile:ProfileRow,prefs:Preferences,busy:Boolean) {
    val version=data.versions.find { it.id==session.versionId } ?: return
    val adventure=remember(version.id) { LuminaJson.decodeFromString<Adventure>(version.content) }
    val ids=remember(session.id) { LuminaJson.decodeFromString<List<String>>(session.activityIds) }
    val activity=adventure.activities().first { it.id==ids[session.cursor] }
    var response by rememberSaveable(session.id,session.cursor) { mutableStateOf(LuminaJson.decodeFromString<List<String>>(session.response)) }
    var help by rememberSaveable(session.id,session.cursor) { mutableIntStateOf(session.help) }
    var elapsed by rememberSaveable(session.id,session.cursor) { mutableLongStateOf(session.elapsedMs) }
    LaunchedEffect(session.submitted) { if(!session.submitted) response=LuminaJson.decodeFromString(session.response) }
    LaunchedEffect(session.help) { help=maxOf(help,session.help) }
    var rereading by remember { mutableStateOf(false) }
    if(rereading) AlertDialog(onDismissRequest={ rereading=false },title={ Text("Rileggi le informazioni") },text={ Column(Modifier.verticalScroll(rememberScrollState())) { adventure.units().first { it.id==session.unitId }.activities.filter { it.type==ActivityType.TEXT }.forEach { Text(it.prompt,style=MaterialTheme.typography.titleMedium); Text(it.body,Modifier.padding(vertical=12.dp)) } } },confirmButton={ TextButton(onClick={ rereading=false }) { Text("Torna al quiz") } })
    var reviewing by rememberSaveable(session.id) { mutableStateOf(false) }
    var paused by rememberSaveable(session.id) { mutableStateOf(false) }; var foreground by remember { mutableStateOf(true) }
    val chapter=adventure.chapters.first { c -> c.units.any { it.id==session.unitId } }
    LaunchedEffect(chapter.id,session.unitId,paused,session.done) { vm.audio.scene(SoundScene(route="activity",chapterId=chapter.id,unitId=session.unitId,setting=chapter.setting,guardian=Guardian.valueOf(profile.guardian),studying=!session.done,paused=paused)) }
    var entered by rememberSaveable(session.id) { mutableStateOf(false) }
    LaunchedEffect(session.id) {
        if(!entered && !session.done) { entered=true; vm.audio.event(SoundEvent.OPEN,2) }
    }
    val owner=LocalLifecycleOwner.current
    val latestResponse by rememberUpdatedState(response); val latestHelp by rememberUpdatedState(help); val latestElapsed by rememberUpdatedState(elapsed)
    DisposableEffect(owner,session.id,session.cursor) {
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_STOP) { foreground=false; vm.checkpoint(latestResponse,latestHelp,latestElapsed) }
            if(event==Lifecycle.Event.ON_START) foreground=true
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(session.id,session.cursor,session.submitted,session.done,paused,foreground) {
        while(!session.submitted && !session.done && !paused && foreground) { delay(1000); elapsed+=1000; vm.checkpoint(latestResponse,latestHelp,elapsed) }
    }
    LaunchedEffect(response,help) { vm.checkpoint(response,help,elapsed) }
    var choosingGuardian by remember { mutableStateOf(false) }

    fun exit() { vm.action { vm.repository.checkpoint(session.id,profile.id,response,help,elapsed,session.cursor); vm.currentSession.value=null } }
    BackHandler { exit() }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick={ exit() }) { CinematicIcon(Icons.AutoMirrored.Filled.ArrowBack,"Salva ed esci") }
            Text(adventure.units().first { it.id==session.unitId }.title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)

            AudioQuickControl(vm,profile.id,prefs)
            if(!session.done) TextButton(onClick={ paused=!paused }) { CinematicIcon(if(paused) Icons.Default.PlayArrow else Icons.Default.Pause,null); Text(if(paused) "Riprendi" else "Pausa") }
        }
        LinearProgressIndicator(progress={ if(session.done) 1f else session.cursor.toFloat()/ids.size },modifier=Modifier.fillMaxWidth())
        if(session.done) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(20.dp)) {
                PageEntrance(session.id) {
                    Box(Modifier.size(214.dp),contentAlignment=Alignment.Center) {
                        GuardianArt(Guardian.valueOf(profile.guardian),Modifier.size(157.dp),guardianStage(data,profile))
                        Magic(Gold,3,Modifier.matchParentSize())
                    }
                }
                Encounter(data,profile,session,chapter,ids,prefs)
                Text(session.feedback.substringBefore('\n'),style=MaterialTheme.typography.headlineMedium)
                val gifts=session.feedback.substringAfter('\n',"")
                if(gifts.isNotBlank()) LuminaCard(Modifier.fillMaxWidth()) {
                    Text("I tuoi tesori",style=MaterialTheme.typography.titleMedium)
                    Text(gifts)
                    Text("Li ritrovi nel menu Tesori.",style=MaterialTheme.typography.bodySmall)
                }
                val own=data.attempts.filter { it.sessionId==session.id }; val graded=own.filter { it.correct!=null }
                val finishedCount=own.distinctBy { it.activityId }.size
                val countLabel=if(finishedCount==1) "1 prova completata" else "$finishedCount prove completate"
                if(graded.isEmpty()) Text(countLabel)
                else Text("$countLabel · Risposte corrette su tutti i tentativi · ${graded.count { it.correct==true }}/${graded.size}")
                Text("Gli aiuti fanno parte dell’apprendimento. I tuoi progressi sono stati salvati.")
                Text("Custode: ${data.points(profile.id).xp} XP complessivi · ${data.points(profile.id).crystals} cristalli")
                OutlinedButton(onClick={ reviewing=!reviewing }) { Text(if(reviewing) "Chiudi revisione" else "Rivedi le risposte") }
                if(reviewing) {
                    own.forEach { attempt ->
                        val reviewed=adventure.activities().first { it.id==attempt.activityId }
                        LuminaCard(Modifier.fillMaxWidth()) {
                            Text(reviewed.prompt,style=MaterialTheme.typography.titleMedium)
                            Text("La tua risposta: "+AnswerReview.response(reviewed,LuminaJson.decodeFromString(attempt.response)).ifBlank { "Contenuto consultato" })
                            Text(when(attempt.correct) { true -> if(attempt.help==4) "Corretta dopo aver visto la soluzione" else "Corretta"; false -> "Da approfondire"; null -> "Non valutata automaticamente" })
                            if(reviewed.type.graded) Text("Soluzione: "+AnswerReview.solution(reviewed))
                            if(reviewed.explanation.isNotBlank()) Text(reviewed.explanation)
                        }
                    }
                }
                val next=adventure.units().dropWhile { it.id!=session.unitId }.drop(1).firstOrNull()
                if(next!=null && data.progress.any { it.profileId==profile.id && it.versionId==session.versionId && it.unitId==session.unitId && it.completed } && data.assignments.any { it.profileId==profile.id && it.versionId==session.versionId })
                    PrimaryButton("Vai alla tappa successiva",{ vm.begin(session.versionId,next.id) },enabled=!busy)
                PrimaryButton("Torna al sentiero",{
                    if(session.reviewKey==null && data.assignments.any { it.profileId==profile.id && it.versionId==session.versionId }) {
                        val target=if(data.progress.any { it.profileId==profile.id && it.versionId==session.versionId && it.unitId==session.unitId && it.completed }) next?.id else null
                        vm.realm.value=adventure.subject; vm.adventure.value=adventure.id
                        vm.journey=Journey("node-${session.versionId}-${session.unitId}","node-${session.versionId}-${target?:session.unitId}",Guardian.valueOf(profile.guardian),guardianStage(data,profile))
                    }
                    vm.currentSession.value=null
                },Modifier.widthIn(max=450.dp))
            }
        } else if(paused) {
            Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) { LuminaCard { CinematicIcon(Icons.Default.Spa,null); Text("Una pausa per respirare",style=MaterialTheme.typography.headlineMedium); Text("Il tempo è fermo. Riprendi quando ti senti pronto."); PrimaryButton("Continua",{ paused=false }) } }
        } else {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                Text("PROVA ${session.cursor+1} DI ${ids.size} · ${activity.type.title.uppercase()}",style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                if(!prefs.timerDisabled && activity.timer!=TimerMode.FREE) {
                    val remaining=(activity.seconds-elapsed/1000).coerceAtLeast(0)
                    Text(if(activity.timer==TimerMode.STOPWATCH) "Tempo dedicato: ${elapsed/1000} s" else "Tempo della sfida: $remaining s")
                    if(remaining==0L && activity.timer!=TimerMode.STOPWATCH) Text("Il tempo della sfida è terminato. Puoi rispondere: la correttezza non dipende dalla velocità.")
                }
                Encounter(data,profile,session,chapter,ids,prefs)
                PageEntrance(activity.id) {
                LuminaCard(Modifier.fillMaxWidth()) {
                    Text(activity.prompt,style=MaterialTheme.typography.headlineMedium)
                    if(activity.body.isNotBlank()) Text(activity.body,style=MaterialTheme.typography.bodyLarge)
                    if(prefs.tts) SpeechButton(activity.prompt+". "+activity.body,prefs.speechRate)
                    ActivityInput(activity,response,{ if(!session.submitted) response=it },session.submitted)
                }
                }
                if(help>0) LuminaCard(Modifier.fillMaxWidth()) { Text("Un aiuto dal tuo Custode · livello $help",style=MaterialTheme.typography.titleMedium); Text(activity.hints.getOrElse(help-1) { activity.explanation.ifBlank { activity.answers.joinToString() } }); if(help==4) Text("Hai esplorato la soluzione. Potrai provare in autonomia in un secondo momento.",style=MaterialTheme.typography.bodySmall) }
                if(help==4 && activity.type.graded) LuminaCard(Modifier.fillMaxWidth()) {
                    Text("Soluzione",style=MaterialTheme.typography.titleMedium)
                    Text(AnswerReview.solution(activity))
                    if(activity.explanation.isNotBlank()) Text(activity.explanation)
                }
                if(session.submitted) LuminaCard(Modifier.fillMaxWidth()) {
                    CinematicIcon(if(session.correct==true) Icons.Default.CheckCircle else Icons.Default.Lightbulb,null,tint=if(session.correct==true) Emerald else MaterialTheme.colorScheme.primary)
                    Text(session.feedback,style=MaterialTheme.typography.bodyLarge)
                }
            }
            if(activity.type.graded) TextButton(onClick={ rereading=true }) { Text("Rileggi") }
            if(activity.type.graded && help<4) TextButton(onClick={ vm.revealSolution() },enabled=!busy) { Text("Mostra soluzione") }
            if(session.submitted && session.correct==false) OutlinedButton(onClick={ vm.retry() },enabled=!busy,modifier=Modifier.fillMaxWidth()) { Text("Riprova questa risposta") }
            if(!session.submitted && activity.hints.isNotEmpty()) OutlinedButton(onClick={ vm.audio.event(SoundEvent.HINT,2); help=(help+1).coerceAtMost(activity.hints.size.coerceAtMost(4)) },enabled=help<activity.hints.size.coerceAtMost(4),modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)) { CinematicIcon(Icons.Default.Lightbulb,null); Spacer(Modifier.width(8.dp)); Text(if(help==0) "Chiedi un aiuto" else "Un altro aiuto") }
            if(!activity.required && !session.submitted) TextButton(onClick={ vm.skip() },enabled=!busy) { Text("Salta questa prova facoltativa") }
            PrimaryButton(if(session.submitted) "Continua" else if(activity.type==ActivityType.TEXT) "Ho esplorato questa scoperta" else "Conferma la risposta",{ if(session.submitted) vm.advance() else vm.submit(response,help,elapsed) },enabled=!busy && (session.submitted || activity.type==ActivityType.TEXT || response.isNotEmpty() && response.all { it.isNotBlank() }))
        }
    }
}
@Composable fun ActivityInput(a:Activity,response:List<String>,onChange:(List<String>)->Unit,readOnly:Boolean) {
    when(a.type) {
        ActivityType.TEXT -> Unit
        ActivityType.SINGLE,ActivityType.TRUE_FALSE,ActivityType.MULTIPLE -> {
            val options=remember(a.id) { a.options.shuffled(Random(a.id.hashCode())) }
            options.forEach { option -> FramedCard(onClick={ if(a.type==ActivityType.MULTIPLE) onChange(if(option.id in response) response-option.id else response+option.id) else onChange(listOf(option.id)) },enabled=!readOnly,modifier=Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    if(a.type==ActivityType.MULTIPLE) Checkbox(option.id in response,null) else RadioButton(option.id in response,null)
                    Spacer(Modifier.width(12.dp)); Text(option.text,style=MaterialTheme.typography.bodyLarge)
                }
            } }
        }
        ActivityType.SHORT,ActivityType.COMPLETION,ActivityType.OPEN -> OutlinedTextField(response.firstOrNull() ?: "",{ onChange(listOf(it)) },Modifier.fillMaxWidth(),label={ Text(if(a.type==ActivityType.OPEN) "Racconta il tuo ragionamento" else "La tua risposta") },readOnly=readOnly,minLines=if(a.type==ActivityType.OPEN) 4 else 1)
        ActivityType.REFLECTION -> {
            Text("Come senti la tua comprensione? Ogni risposta ha lo stesso valore.")
            listOf("Vorrei un altro esempio","Sto costruendo le idee","Mi sento pronto a spiegare").forEach { label -> FilterChip(selected=response.firstOrNull()==label,onClick={ onChange(listOf(label)) },label={ Text(label) },enabled=!readOnly) }
        }
        ActivityType.MATCH -> {
            val values=if(response.size==a.options.size) response else List(a.options.size) { "" }
            val choices=remember(a.id) { a.options.map { it.match }.distinct().shuffled(Random(a.id.hashCode())) }
            a.options.forEachIndexed { index,option -> var open by remember { mutableStateOf(false) }
                Text(option.text,style=MaterialTheme.typography.titleMedium)
                Box { OutlinedButton(onClick={ open=true },enabled=!readOnly,modifier=Modifier.fillMaxWidth()) { Text(values[index].ifBlank { "Scegli l’associazione" }) }; DropdownMenu(open,{ open=false }) { choices.forEach { match -> DropdownMenuItem(text={ Text(match) },onClick={ val updated=values.toMutableList(); updated[index]=match; onChange(updated); open=false }) } } }
            }
        }
        ActivityType.ORDER -> {
            val initial=remember(a.id) { a.options.map { it.id }.shuffled(Random(a.id.hashCode())) }
            val order=if(response.size==a.options.size) response else initial
            LaunchedEffect(a.id) { if(response.isEmpty()) onChange(initial) }
            order.forEachIndexed { index,id -> Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("${index+1}. ${a.options.first { it.id==id }.text}",Modifier.weight(1f))
                IconButton(onClick={ val updated=order.toMutableList(); java.util.Collections.swap(updated,index,index-1); onChange(updated) },enabled=index>0 && !readOnly) { CinematicIcon(Icons.Default.ArrowUpward,"Sposta ${a.options.first { it.id==id }.text} in alto") }
                IconButton(onClick={ val updated=order.toMutableList(); java.util.Collections.swap(updated,index,index+1); onChange(updated) },enabled=index<order.lastIndex && !readOnly) { CinematicIcon(Icons.Default.ArrowDownward,"Sposta ${a.options.first { it.id==id }.text} in basso") }
            } }
        }
    }
}
@Composable fun SpeechButton(text:String,rate:Float) {
    val context=LocalContext.current; val owner=LocalLifecycleOwner.current
    val sound=LocalLuminaAudio.current; val prefs=LocalLuminaPreferences.current
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }; var available by remember { mutableStateOf<Boolean?>(null) }; var reading by remember { mutableStateOf(false) }
    val interrupted= sound?.interrupted?.collectAsStateWithLifecycle()?.value==true
    val main=remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    DisposableEffect(context,owner,text) {
        var tts:TextToSpeech?=null
        tts=TextToSpeech(context) { status ->
            main.post {
                if(status==TextToSpeech.SUCCESS) {
                    val voice=tts?.voices?.firstOrNull { !it.isNetworkConnectionRequired && it.locale.language==Locale.ITALIAN.language }
                    available=voice!=null; if(voice!=null) tts?.voice=voice
                } else available=false
            }
        }
        tts.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener() {
            override fun onStart(id:String?) { main.post { reading=true; sound?.speech(true) } }
            override fun onDone(id:String?) { if(id=="lumina-reading") main.post { reading=false; sound?.speech(false) } }
            @Deprecated("Platform callback") override fun onError(id:String?) { main.post { reading=false; sound?.speech(false) } }
            override fun onStop(id:String?,interrupted:Boolean) { main.post { reading=false; sound?.speech(false) } }
        })
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP) { tts.stop(); reading=false; sound?.speech(false) } }
        owner.lifecycle.addObserver(observer); engine=tts
        onDispose { owner.lifecycle.removeObserver(observer); tts.stop(); tts.shutdown(); sound?.speech(false) }
    }
    LaunchedEffect(prefs.audio.muted,prefs.audio.voice,interrupted) { if(prefs.audio.muted || prefs.audio.voice==0f || interrupted) { engine?.stop(); reading=false; sound?.speech(false) } }
    if(available==false) Text("Nessuna voce italiana locale disponibile. Puoi continuare leggendo il testo.",style=MaterialTheme.typography.bodySmall)
    else if(prefs.audio.muted || interrupted) Text("Attiva l’audio dai controlli per ascoltare il testo.",style=MaterialTheme.typography.bodySmall)
    else TextButton(onClick={
        if(reading) { engine?.stop(); reading=false; sound?.speech(false) }
        else {
            engine?.setSpeechRate(rate); sound?.speech(true)
            val params=android.os.Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,prefs.audio.voice*.8f) }
            val chunks=text.chunked(TextToSpeech.getMaxSpeechInputLength()-1)
            for((i,chunk) in chunks.withIndex()) {
                val id=if(i==chunks.lastIndex) "lumina-reading" else "part-$i"
                if(engine?.speak(chunk,if(i==0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,params,id)==TextToSpeech.ERROR) {
                    engine?.stop(); reading=false; sound?.speech(false); break
                }
            }
        }
    },enabled=available==true && prefs.audio.voice>0) { CinematicIcon(Icons.AutoMirrored.Filled.VolumeUp,null); Text(if(reading) "Ferma lettura" else "Ascolta il testo") }
}
