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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.lumina.app.data.*
import it.lumina.domain.*
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ActivityScreen(vm:LuminaViewModel,session:SessionRow,data:AppData,profile:ProfileRow,prefs:Preferences,busy:Boolean) {
    val version=data.versions.find { it.id==session.versionId } ?: return
    val adventure=remember(version.id) { LuminaJson.decodeFromString<Adventure>(version.content) }
    val ids=remember(session.id) { LuminaJson.decodeFromString<List<String>>(session.activityIds) }
    val chapter=adventure.chapters.find { c -> c.units.any { it.id==session.unitId } }
    val unit=chapter?.units?.find { it.id==session.unitId }
    val activity=unit?.activities?.find { it.id==ids.getOrNull(session.cursor) }
    if(chapter==null || unit==null || activity==null) {
        // Old imported sessions can refer to an unavailable activity. Never guess its answer.
        BackHandler { vm.currentSession.value=null }
        LuminaCard(Modifier.fillMaxWidth().safeDrawingPadding()) {
            Text("Questa prova non è disponibile nella versione salvata. Avvisa il docente.")
            PrimaryButton("Torna all’avventura",{ vm.currentSession.value=null })
        }
        return
    }
    val battle=remember(session.duel) { session.fight() }
    val inArena=remember(battle,session.cursor,ids,unit) {
        if(battle==null || activity.type !in AiAuthoring.quizTypes) false else {
            val quizIds=unit.activities.filter { it.type in AiAuthoring.quizTypes }.map { it.id }.toSet()
            ids.take(session.cursor).count { it in quizIds } >= battle.start
        }
    }
    val focus=LocalFocusManager.current
    // Read the committed answer on submission and a fresh draft on retry in the same frame.
    var response by rememberSaveable(session.id,session.cursor,session.submitted) { mutableStateOf(LuminaJson.decodeFromString<List<String>>(session.response)) }
    var help by rememberSaveable(session.id,session.cursor) { mutableIntStateOf(session.help) }
    var elapsed by rememberSaveable(session.id,session.cursor) { mutableLongStateOf(session.elapsedMs) }
    LaunchedEffect(session.help) { help=maxOf(help,session.help) }
    var pair by remember(session.id,session.cursor,session.submitted) { mutableIntStateOf(0) }
    var rereading by remember { mutableStateOf(false) }
    if(rereading) ManuscriptDialog(onDismissRequest={ rereading=false },title={ Text("Rileggi le informazioni") },text={ Column(Modifier.verticalScroll(rememberScrollState())) { unit.activities.filter { it.type==ActivityType.TEXT }.forEach { IllustratedText(it) } } },confirmButton={ TextButton(onClick={ rereading=false }) { Text("Torna al quiz") } })
    var reviewing by rememberSaveable(session.id) { mutableStateOf(false) }
    var paused by rememberSaveable(session.id) { mutableStateOf(false) }; var foreground by remember { mutableStateOf(true) }
    LaunchedEffect(chapter.id,session.unitId,paused,session.done) { vm.audio.scene(SoundScene(route="activity",chapterId=chapter.id,unitId=session.unitId,setting=chapter.setting,guardian=Guardian.valueOf(profile.guardian),studying=!session.done,paused=paused)) }
    var entered by rememberSaveable(session.id) { mutableStateOf(false) }
    LaunchedEffect(session.id) {
        if(!entered && !session.done) { entered=true; vm.audio.event(SoundEvent.OPEN,2) }
    }
    val owner=LocalLifecycleOwner.current
    val latestResponse by rememberUpdatedState(response); val latestHelp by rememberUpdatedState(help); val latestElapsed by rememberUpdatedState(elapsed)
    fun checkpointDraft(duration:Long=latestElapsed) {
        // A timer tick or lifecycle callback can arrive between a commit and recomposition.
        val current=vm.currentSession.value ?: return
        if(current.id==session.id && current.cursor==session.cursor && !current.submitted && !current.done)
            vm.checkpoint(latestResponse,latestHelp,duration)
    }
    DisposableEffect(owner,session.id,session.cursor) {
        val observer=LifecycleEventObserver { _,event ->
            if(event==Lifecycle.Event.ON_STOP) { foreground=false; checkpointDraft() }
            if(event==Lifecycle.Event.ON_START) foreground=true
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(session.id,session.cursor,session.submitted,session.done,paused,foreground) {
        while(!session.submitted && !session.done && !paused && foreground) { delay(1000); elapsed+=1000; checkpointDraft(elapsed) }
    }
    LaunchedEffect(session.id,session.cursor,session.submitted,response,help) {
        checkpointDraft()
    }

    fun exit() { vm.action { vm.repository.checkpoint(session.id,profile.id,response,help,elapsed,session.cursor); vm.currentSession.value=null } }
    BackHandler { exit() }
    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        ActivityRealm(chapter.setting)
        Column(Modifier.widthIn(max=1120.dp).fillMaxSize().safeDrawingPadding().padding(horizontal=20.dp,vertical=12.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                IconButton(onClick={ exit() }) { CinematicIcon(Icons.AutoMirrored.Filled.ArrowBack,"Salva ed esci") }
                Text(unit.title,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis)

                AudioQuickControl(vm,profile.id,prefs)
                if(!session.done) TextButton(onClick={ paused=!paused }) { CinematicIcon(if(paused) Icons.Default.PlayArrow else Icons.Default.Pause,null); Text(if(paused) "Riprendi" else "Pausa") }
            }
            LinearProgressIndicator(progress={ if(session.done) 1f else session.cursor.toFloat()/ids.size },modifier=Modifier.fillMaxWidth())
            if(session.done) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(20.dp)) {
                    val own=data.attempts.filter { it.sessionId==session.id }
                    val graded=own.filter { it.correct!=null }
                    val finishedCount=own.distinctBy { it.activityId }.size
                    val countLabel=finishedCount.quantity("prova completata", "prove completate")
                    val result=if(graded.isEmpty()) countLabel
                        else "$countLabel · Risposte corrette su tutti i tentativi · ${graded.count { it.correct==true }}/${graded.size}"
                    val portrait=ArtLibrary.guardian(Guardian.valueOf(profile.guardian),guardianStage(data,profile))
                    PageEntrance(session.id) {
                        ChapterScene(chapter,profile.guardianName,session.feedback.substringBefore('\n'),result,portrait)
                    }
                    CoursePictures(unit.pictures,PicturePosition.SUMMARY)
                    if(battle!=null && battle.turn>0)
                        BattlePanel(battle,Guardian.valueOf(profile.guardian),guardianStage(data,profile),prefs,true,false)
                    val toHeal=data.attempts.wounds(profile.id,session.versionId,unit).size
                    if(toHeal>0 && data.assignments.any { it.profileId==profile.id && it.versionId==session.versionId }) {
                        Text("$toHeal da ripassare. Puoi farlo adesso o più tardi in Allenamento.")
                        OutlinedButton(onClick={ vm.begin(session.versionId,session.unitId,recovery=true) },enabled=!busy) { Text(if(prefs.economy.encounters && adventure.duelFor(unit.id)!=null) "Risana lo scudo" else "Ripassa ora") }
                    } else if(session.reviewKey?.startsWith("heal:")==true) Text("Hai recuperato le prove!")
                    val gifts=session.feedback.substringAfter('\n',"")
                    if(gifts.isNotBlank()) ActivityNotice("I tuoi tesori",gifts,ArtLibrary.artifact(10),"Li ritrovi nel menu Tesori.")
                    LuminaCard(Modifier.fillMaxWidth()) {
                        val points=data.points(profile.id)
                        Text("Custode: ${points.xp} XP complessivi · ${points.crystals.crystalCount()}",style=MaterialTheme.typography.titleMedium)
                        Text("Gli aiuti fanno parte dell’apprendimento. I tuoi progressi sono stati salvati.")
                        val gains=remember(session,data.attempts,data.progress,data.rewards) {
                            sessionGrowth(session,chapter.id,own,data.progress,data.rewards)
                        }
                        if(gains.any { it>0 }) {
                            Text(gains.indices.filter { gains[it]>0 }.joinToString("  ·  ") {
                                "${elements[it].name} +${gains[it]}"
                            })
                            OutlinedButton(onClick={
                                vm.skyRequest=profile.id to System.currentTimeMillis()
                                vm.currentSession.value=null
                            }) { Text("Guarda nel cielo") }
                        }
                        OutlinedButton(onClick={ reviewing=!reviewing }) { Text(if(reviewing) "Chiudi revisione" else "Rivedi le risposte") }
                    }
                    if(reviewing) {
                        own.forEach { attempt ->
                            val reviewed=unit.activities.find { it.id==attempt.activityId } ?: return@forEach
                            LuminaCard(Modifier.fillMaxWidth()) {
                                Text(reviewed.prompt,style=MaterialTheme.typography.titleMedium)
                                CoursePictures(reviewed.pictures.filter { it.position!=PicturePosition.GRIMOIRE })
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
                // Recreate the scroll container together with its content. A scrolled or focused
                // option must not keep the feedback off-screen when the layout changes.
                key(session.id,session.cursor,session.submitted,help) {
                    val label="PROVA ${session.cursor+1} DI ${ids.size} · ${activity.type.title.uppercase()}"
                    ArenaLayout(inArena,arena={
                        if(battle!=null) BattlePanel(battle,Guardian.valueOf(profile.guardian),
                            guardianStage(data,profile),prefs,false,session.submitted && session.correct!=null,pair)
                    }) {
                        // Show the requested solution or the result immediately, even when
                        // the chapter illustration alone could fill the entire viewport.
                        if(help==4 && activity.type.graded) ActivityNotice("Soluzione",AnswerReview.solution(activity),
                            ArtLibrary.artifact(4),activity.explanation)
                        if(session.submitted) {
                            val feedbackTitle=when(session.correct) {
                                true -> if(help==4) "Corretta dopo aver visto la soluzione" else "Risposta corretta"
                                false -> "Da approfondire"
                                null -> "Scoperta registrata"
                            }
                            val icon=when(session.correct) { true -> 15; false -> 12; null -> 4 }
                            ActivityNotice(feedbackTitle,session.feedback,ArtLibrary.artifact(icon))
                            if(session.correct==false) {
                                if(activity.reviewable && help<4) Text(
                                    if(prefs.economy.encounters && adventure.duelFor(unit.id)!=null)
                                        "Puoi risanare lo scudo riprovando o con un ripasso in Allenamento. XP, cristalli e progressi sono al sicuro."
                                    else "Puoi riprovare adesso o ripassare in Allenamento. I tuoi progressi sono al sicuro."
                                )
                                OutlinedButton(onClick={ vm.retry() },enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                                    Text("Riprova questa risposta")
                                }
                            }
                        }
                        if(inArena) Text(label,style=MaterialTheme.typography.labelLarge)
                        else ChapterScene(chapter,label,chapter.title)
                        if(!prefs.timerDisabled && activity.timer!=TimerMode.FREE) {
                            val remaining=(activity.seconds-elapsed/1000).coerceAtLeast(0)
                            Text(if(activity.timer==TimerMode.STOPWATCH) "Tempo dedicato: ${elapsed/1000} s" else "Tempo della sfida: $remaining s")
                            if(remaining==0L && activity.timer!=TimerMode.STOPWATCH) Text("Il tempo della sfida è terminato. Puoi rispondere: la correttezza non dipende dalla velocità.")
                        }
                        if(help>0) {
                            val hint=activity.hints.getOrNull(help-1).orEmpty()
                            val note=if(help==4) "Hai esplorato la soluzione. Potrai provare in autonomia in un secondo momento." else ""
                            ActivityNotice("Un aiuto dal tuo Custode · livello $help",hint.ifBlank { note },
                                ArtLibrary.artifact(12),if(hint.isBlank()) "" else note)
                        }
                        if(activity.type.graded || !session.submitted && (!activity.required || activity.hints.isNotEmpty())) {
                            FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                if(activity.type.graded) TextButton(onClick={ rereading=true }) { Text("Rileggi") }
                                if(activity.type.graded && help<4) TextButton(onClick={ vm.revealSolution() },enabled=!busy) { Text("Mostra soluzione") }
                                if(!session.submitted && activity.hints.isNotEmpty()) {
                                    val limit=activity.hints.size.coerceAtMost(4)
                                    OutlinedButton(onClick={ vm.audio.event(SoundEvent.HINT,2); help=(help+1).coerceAtMost(limit) },
                                        enabled=help<limit && !busy,modifier=Modifier.heightIn(min=48.dp)) {
                                        CinematicIcon(Icons.Default.Lightbulb,null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if(help==0) "Chiedi un aiuto" else "Un altro aiuto")
                                    }
                                }
                                if(!activity.required && !session.submitted) TextButton(onClick={ vm.skip() },enabled=!busy) { Text("Salta questa prova facoltativa") }
                            }
                        }
                        PageEntrance(activity.id) {
                            val lesson:@Composable ColumnScope.()->Unit = {
                                CoursePictures(activity.pictures,PicturePosition.ABOVE)
                                Text(activity.prompt,style=MaterialTheme.typography.headlineMedium)
                                if(activity.body.isNotBlank()) Text(activity.body,style=MaterialTheme.typography.bodyLarge)
                                CoursePictures(activity.pictures,PicturePosition.BELOW)
                                if(prefs.tts) SpeechButton((listOf(activity.prompt,activity.body)+activity.pictures
                                    .filter { it.position!=PicturePosition.GRIMOIRE }.map { it.alt }).joinToString(". "),prefs.speechRate)
                                ActivityInput(activity,response,{ if(!session.submitted) response=it },busy || session.submitted,
                                    onPair={ ok -> pair=(if(ok) 1 else -1)*(kotlin.math.abs(pair)+1) })
                            }
                            if(activity.type==ActivityType.TEXT && !prefs.focus && !prefs.highContrast && prefs.theatre.quality>0)
                                BoundPage(content=lesson)
                            else LuminaCard(Modifier.fillMaxWidth(),content=lesson)
                        }
                    }
                }
                // The only non-scrolling action. Hints, solutions and retry can wrap without
                // consuming the button’s space in a short window or with large fonts.
                val ready=activity.type==ActivityType.TEXT || response.isNotEmpty() && response.all { it.isNotBlank() }
                when {
                    session.submitted -> PrimaryButton("Continua",{ vm.advance() },enabled=!busy)
                    else -> PrimaryButton(if(activity.type==ActivityType.TEXT) "Ho esplorato questa scoperta" else "Conferma la risposta",{
                        focus.clearFocus()
                        vm.submit(response,help,elapsed)
                    },enabled=!busy && ready)
                }
            }
        }
    }
}
@Composable fun ActivityInput(a:Activity,response:List<String>,onChange:(List<String>)->Unit,readOnly:Boolean,
    onPair:(Boolean)->Unit = {}, showPairFeedback:Boolean = true) {
    when(a.type) {
        ActivityType.TEXT -> Unit
        ActivityType.SINGLE,ActivityType.TRUE_FALSE,ActivityType.MULTIPLE -> {
            val options=remember(a.id) { a.options.shuffled(Random(a.id.hashCode())) }
            options.forEach { option -> FramedCard(onClick={ if(a.type==ActivityType.MULTIPLE) onChange(if(option.id in response) response-option.id else response+option.id) else onChange(listOf(option.id)) },enabled=!readOnly,
                modifier=Modifier.fillMaxWidth().semantics { selected=option.id in response }
                    .then(if(option.id in response) Modifier.border(2.dp,MaterialTheme.colorScheme.primary,MaterialTheme.shapes.medium) else Modifier)) {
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
        ActivityType.MATCH -> MatchingBoard(a,response,onChange,readOnly,onPair,showPairFeedback)
        ActivityType.ORDER -> {
            val options=remember(a.options) { a.options.associateBy { it.id } }
            val initial=remember(a.id,options) { options.keys.shuffled(Random(a.id.hashCode())) }
            val valid=response.size==options.size && response.toSet()==options.keys
            if(!valid && readOnly) {
                Text("L’ordine salvato contiene opzioni non disponibili. Puoi proseguire o riprovare la prova.")
                return
            }
            val order=if(valid) response else initial
            LaunchedEffect(a.id,valid) { if(!valid && !readOnly) onChange(initial) }
            order.forEachIndexed { index,id -> Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("${index+1}. ${options.getValue(id).text}",Modifier.weight(1f))
                IconButton(onClick={ val updated=order.toMutableList(); java.util.Collections.swap(updated,index,index-1); onChange(updated) },enabled=index>0 && !readOnly) { CinematicIcon(Icons.Default.ArrowUpward,"Sposta ${options.getValue(id).text} in alto") }
                IconButton(onClick={ val updated=order.toMutableList(); java.util.Collections.swap(updated,index,index+1); onChange(updated) },enabled=index<order.lastIndex && !readOnly) { CinematicIcon(Icons.Default.ArrowDownward,"Sposta ${options.getValue(id).text} in basso") }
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
