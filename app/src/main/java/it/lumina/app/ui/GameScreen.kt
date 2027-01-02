package it.lumina.app.ui
import androidx.compose.ui.Alignment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.lumina.app.data.*
import it.lumina.domain.*

@Composable fun GameSetup(data:AppData,vm:LuminaViewModel,busy:Boolean) {
    var cooperative by rememberSaveable { mutableStateOf(false) }
    var profileId by remember { mutableStateOf(data.profiles.firstOrNull()?.id) }; var versionId by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }; var count by remember { mutableStateOf("3") }; var guardian by remember { mutableStateOf(Guardian.NAMI) }
    val course=data.versions.find { it.id==versionId }?.let { LuminaJson.decodeFromString<Adventure>(it.content) }
    val available=course?.units()?.any { it.id in selected && course.duelFor(it.id)!=null }==true
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        SceneHeader("Multiplayer con ospite",art=ArtLibrary.setting("Isole celesti"))
        Text("Stesso tablet, turni separati. Letture condivise, quiz distinti. Verifica che le domande siano diverse anche nel significato e di difficoltà comparabile. Nessun profilo permanente per l’ospite.")
        data.profiles.forEach { p -> FilterChip(profileId==p.id,{ profileId=p.id; versionId=null; selected=emptySet() },label={ Text(p.name) }) }
        data.assignments.filter { it.profileId==profileId }.forEach { a -> FilterChip(versionId==a.versionId,{ versionId=a.versionId; selected=emptySet() },label={ Text(data.adventures.find { it.id==a.adventureId }?.title.orEmpty()) }) }
        course?.units()?.forEach { u -> SettingToggle(u.title,u.id in selected) { selected=if(it) selected+u.id else selected-u.id } }
        OutlinedTextField(count,{ count=it.filter(Char::isDigit) },label={ Text("Quiz per giocatore per tappa") })
        Text("Occorrono almeno ${(count.toIntOrNull() ?: 0)*2} quiz distinti per tappa. Le tappe selezionate devono essere consecutive.")
        if(available) {
            SettingToggle("Cooperativa · due Custodi contro il Boss",cooperative) { cooperative=it }
            Text("Stesso scudo, quiz diversi a turni. I punti dell’ospite restano temporanei. Nelle tappe prive di Boss si gioca normalmente.")
        } else Text("Per la cooperativa scegli una tappa con un Boss pubblicato.")
        Text("Custode dell’ospite")
        GuardianArt(guardian,Modifier.width(100.dp).height(150.dp))
        Guardian.entries.forEach { g -> FilterChip(guardian==g,{ guardian=g },label={ Text(g.title) }) }
        PrimaryButton("Avvia sessione multiplayer",{ vm.action {
            vm.repository.startGame(requireNotNull(profileId),requireNotNull(versionId),requireNotNull(course).units().filter { it.id in selected }.map { it.id },guardian,count.toInt(),cooperative && available)
            vm.selected.value=profileId; vm.currentSession.value=null; vm.gate.close(); vm.gameOpen.value=true
        } },enabled=!busy && selected.isNotEmpty() && (count.toIntOrNull() ?: 0)>0)
    }
}
@Composable fun GameScreen(row:GameRow,data:AppData,profile:ProfileRow,vm:LuminaViewModel,busy:Boolean) {
    val state=remember(row.state) { LuminaJson.decodeFromString<GameState>(row.state) }
    val version=data.versions.find { it.id==state.versionId } ?: return
    val course=remember(version.id) { LuminaJson.decodeFromString<Adventure>(version.content) }
    val sessionId=state.sessionIds[state.unitIndex]
    val session by remember(sessionId) { vm.repository.dao.observeSession(sessionId) }.collectAsStateWithLifecycle(null)
    // Room may deliver a new game row before the session for the new unit.
    val s=session?.takeIf { it.id==sessionId } ?: return
    val unit=course.units().first { it.id==state.unitIds[state.unitIndex] }
    val prefs=LuminaJson.decodeFromString<Preferences>(profile.settings)
    LaunchedEffect(unit.id) { val chapter=course.chapters.first { c -> c.units.any { it.id==unit.id } }; vm.audio.scene(SoundScene(route="multiplayer",chapterId=chapter.id,unitId=unit.id,setting=chapter.setting,guardian=Guardian.valueOf(profile.guardian),studying=true)) }
    val own=data.attempts.filter { it.sessionId==s.id && it.correct!=null }
    val ids=remember(s.id) { LuminaJson.decodeFromString<List<String>>(s.activityIds) }
    // Use the committed cursor rather than a second, asynchronously collected list of attempts.
    // Readings are shared and do not consume a player turn.
    val playerAnswers=ids.take(s.cursor+if(s.submitted) 1 else 0).count { id ->
        unit.activities.any { it.id==id && it.type.graded }
    }
    val guestQuizzes=state.guestQuizIds[state.unitIndex]
    val guestTurn=playerAnswers>state.guestCursor && state.guestCursor<guestQuizzes.size
    val finished=s.done && state.guestCursor==guestQuizzes.size
    val activityId=if(guestTurn) guestQuizzes[state.guestCursor] else ids.getOrNull(s.cursor)
    val activity=unit.activities.find { it.id==activityId } ?: run {
        LuminaCard(Modifier.fillMaxWidth().safeDrawingPadding()) {
            Text("Questa prova non è disponibile nella versione salvata. Avvisa il docente.")
            PrimaryButton("Sospendi multiplayer",{ vm.gameOpen.value=false })
        }
        return
    }
    val draftKey="${state.unitIndex}:${s.cursor}:${state.guestCursor}:$guestTurn"
    var response by rememberSaveable(row.id,draftKey) { mutableStateOf(if(state.draftKey==draftKey) state.draft else emptyList<String>()) }
    LaunchedEffect(row.id,response,draftKey,finished) {
        if(!finished) {
            try { vm.repository.gameCheckpoint(row.id,profile.id,draftKey,response) }
            catch(cancel:kotlinx.coroutines.CancellationException) { throw cancel }
            catch(error:Exception) { vm.error.value="Impossibile salvare il turno. Riprova." }
        }
    }
    fun suspendGame() { vm.action { vm.repository.gameCheckpoint(row.id,profile.id,draftKey,response); vm.gameOpen.value=false } }
    var help by rememberSaveable(row.id,state.unitIndex,s.cursor,state.guestCursor,guestTurn) { mutableIntStateOf(0) }
    var reread by remember { mutableStateOf(false) }; var abandoning by remember { mutableStateOf(false) }
    BackHandler { suspendGame() }
    if(reread) ManuscriptDialog(onDismissRequest={ reread=false },title={ Text("Letture condivise") },text={ Column(Modifier.verticalScroll(rememberScrollState())) { unit.activities.filter { it.type==ActivityType.TEXT }.forEach { IllustratedText(it) } } },confirmButton={ TextButton(onClick={ reread=false }) { Text("Torna al turno") } })
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=24.dp,vertical=12.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp)) {
        key(row.id,draftKey,finished) {
            val fight=remember(s.duel) { s.fight() }
            val inArena=state.cooperative && fight!=null && (finished || activity.type.graded && playerAnswers+state.guestCursor>=fight.start)
            ArenaLayout(inArena,arena={
                if(fight!=null) {
                    val guestAttacks=fight.turn>0 && fight.turn%2==0
                    Text("Cooperativa · ${unit.title}",style=MaterialTheme.typography.titleMedium)
                    BattlePanel(fight,if(guestAttacks) state.guardian else Guardian.valueOf(profile.guardian),
                        if(guestAttacks) 1 else guardianStage(data,profile),prefs,finished,fight.turn>0)
                }
            }) {
                if(!inArena) SceneHeader("Multiplayer · ${unit.title}",art=ArtLibrary.setting(course.chapters.first { chapter -> chapter.units.any { it.id==unit.id } }.setting))
                if(!prefs.focus && fight==null) PageEntrance(draftKey) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                        listOf(Guardian.valueOf(profile.guardian),state.guardian).forEachIndexed { i,g ->
                            Box(Modifier.size(100.dp),contentAlignment=Alignment.Center) {
                                GuardianArt(g,Modifier.size(78.dp),if(i==0) guardianStage(data,profile) else 1)
                                if(finished || guestTurn==(i==1)) Magic(if(i==0) Gold else Emerald,2,Modifier.matchParentSize())
                            }
                        }
                    }
                }
                AudioQuickControl(vm,profile.id,prefs)
                TextButton(onClick={ suspendGame() }) { Text("Salva e sospendi multiplayer") }
                TextButton(onClick={ abandoning=true }) { Text("Abbandona e cancella i dati dell’ospite") }
                if(finished) {
                    Text("Tappa completata da entrambi")
                    val gifts=s.feedback.substringAfter('\n',"")
                    if(gifts.isNotBlank()) Text("Tesori di ${profile.name}\n$gifts")
                    Text("${profile.name}: ${own.count { it.correct==true }}/${own.size} risposte corrette. Progressi e ricompense salvati.")
                    Text("Ospite (${state.guardian.title}): ${state.answers.count { it.correct }*10} punti temporanei nella sessione.")
                    CoursePictures(unit.pictures,PicturePosition.SUMMARY)
                    Text("Rivedi le risposte",style=MaterialTheme.typography.titleLarge)
                    (own.map { Triple(it.activityId,LuminaJson.decodeFromString<List<String>>(it.response),profile.name) }+state.answers.filter { it.activityId in state.guestQuizIds[state.unitIndex] }.map { Triple(it.activityId,it.response,"Ospite") }).forEach { (id,values,name) ->
                        val a=course.activities().first { it.id==id }
                        LuminaCard { Text(name); IllustratedText(a); Text("Risposta: ${AnswerReview.response(a,values)}"); Text("Soluzione: ${AnswerReview.solution(a)}"); Text(a.explanation) }
                    }
                    if(state.unitIndex+1<state.unitIds.size) PrimaryButton("Prossima tappa",{ vm.action { vm.repository.nextGameUnit(row.id,profile.id) } },enabled=!busy)
                    else PrimaryButton("Termina e cancella i dati dell’ospite",{ vm.action { vm.repository.endGame(row.id,profile.id); vm.gameOpen.value=false } },enabled=!busy)
                } else {
                    Text(if(activity.type==ActivityType.TEXT) "Lettura condivisa" else if(guestTurn) "Turno dell’ospite · ${state.guardian.title}" else "Turno di ${profile.name}",style=MaterialTheme.typography.titleLarge)
                    LuminaCard(Modifier.fillMaxWidth()) {
                        IllustratedText(activity)
                        ActivityInput(activity,response,{ response=it },busy || !guestTurn && s.submitted,showPairFeedback=false)
                    }
                    TextButton(onClick={ reread=true }) { Text("Rileggi") }
                    // Solution-bearing hints are deferred until both participants finish their block.
                    if(activity.type.graded) Text("Puoi rileggere i testi. Soluzioni e spiegazioni saranno visibili dopo i quiz di entrambi.")
                }
            }
        }
        if(!finished) {
            PrimaryButton(if(activity.type==ActivityType.TEXT) "Abbiamo letto" else "Conferma e passa il tablet",{ vm.action {
                vm.audio.event(SoundEvent.PAGE,2)
                if(guestTurn) vm.repository.guestAnswer(row.id,profile.id,response)
                else {
                    if(!s.submitted) vm.repository.submit(s.id,profile.id,response,help,0,s.cursor)
                    vm.repository.advance(s.id,profile.id,s.cursor)
                }
            } },enabled=!busy && (activity.type==ActivityType.TEXT || s.submitted && !guestTurn || response.isNotEmpty() && response.all { it.isNotBlank() }))
        }
    }
    if(abandoning) ManuscriptDialog(onDismissRequest={ abandoning=false },title={ Text("Abbandonare la sessione?") },text={ Text("I dati dell’ospite saranno eliminati. Le risposte e i premi già registrati per ${profile.name} restano salvati.") },confirmButton={ TextButton(onClick={ vm.action { vm.repository.endGame(row.id,profile.id); vm.gameOpen.value=false } }) { Text("Abbandona") } },dismissButton={ TextButton(onClick={ abandoning=false }) { Text("Continua a giocare") } })
}
