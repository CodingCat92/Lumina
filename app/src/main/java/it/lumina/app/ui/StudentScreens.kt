package it.lumina.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import it.lumina.app.data.*
import it.lumina.app.BuildConfig
import it.lumina.domain.*
import java.time.*
import java.time.format.DateTimeFormatter

@Composable fun AdventureScreen(data:AppData,profile:ProfileRow,prefs:Preferences,vm:LuminaViewModel,world:Boolean) {
    val catalog=remember(data.assignments,data.versions,profile.id) { data.catalog(profile.id) }
    val pending=data.sessions.filter { it.profileId==profile.id }
    val completedByVersion=data.progress.filter { it.profileId==profile.id && it.completed }.groupBy { it.versionId }
    val selected=catalog.firstOrNull { it.version.id==pending.firstOrNull()?.versionId }
        ?: catalog.firstOrNull { (version,a) -> completedByVersion[version.id].orEmpty().size<a.units().size }
        ?: catalog.firstOrNull()
    val done=selected?.let { completedByVersion[it.version.id] }.orEmpty().map { it.unitId }.toSet()
    val landscape=selected?.content?.chapters?.let { chapters ->
        chapters.firstOrNull { c -> c.units.any { it.id==pending.firstOrNull()?.unitId } }
            ?: chapters.firstOrNull { c -> c.units.any { it.id !in done } } ?: chapters.lastOrNull()
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item {
            JourneyPortrait(
                if(world) "Un mondo che cresce con te" else "Bentornato, ${profile.name}",
                selected?.let { "${it.content.title}\n${done.size.completedOf(it.content.units().size)}" }
                    ?: "Non serve correre. La prossima scoperta ti aspetta.",
                "Insieme a ${profile.guardianName}",landscape?.setting,Guardian.valueOf(profile.guardian),guardianStage(data,profile)
            )
        }
        items(pending,key={ "session-${it.id}" }) { s ->
            val course=remember(data.versions,s.versionId) {
                data.versions.find { it.id==s.versionId }?.let { LuminaJson.decodeFromString<Adventure>(it.content) }
            }
            LuminaCard(Modifier.fillMaxWidth()) {
                Text("Un viaggio da riprendere",style=MaterialTheme.typography.titleMedium)
                course?.units()?.find { it.id==s.unitId }?.let { Text(it.title,style=MaterialTheme.typography.titleLarge) }
                Text("La sessione conserva la versione con cui hai iniziato.")
                PrimaryButton("Riprendi",{ vm.resume(s) })
            }
        }
        if(catalog.isEmpty()) item {
            BoundPage {
                Text("Il tuo mondo è pronto a nascere.",style=MaterialTheme.typography.headlineMedium)
                Text("Il docente può creare e assegnare un’avventura dall’Officina.")
            }
        }
        catalog.forEach { (version,a) ->
            val allUnits=a.units()
            val completed=completedByVersion[version.id].orEmpty().map { it.unitId }.toSet()
            val attemptsByUnit=data.attempts.filter { it.profileId==profile.id && it.versionId==version.id }.groupBy { it.unitId }
            item(key=version.id) {
                SectionTitle("${a.subject} · ${a.title}","Versione ${version.number} · ${allUnits.size.quantity("tappa", "tappe")}",subtitleColor=MaterialTheme.colorScheme.onBackground)
            }
            var offset=0
            a.chapters.forEach { chapter ->
                item(key="chapter-${version.id}-${chapter.id}") {
                    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        SceneHeader(chapter.title,chapter.setting,ArtLibrary.setting(chapter.setting))
                        if(chapter.narrative.isNotBlank()) BoundPage { Text(chapter.narrative) }
                    }
                }
                val start=offset
                itemsIndexed(chapter.units,key={ _,unit -> "stage-${version.id}-${unit.id}" }) { i,unit ->
                    val index=start+i
                    val available=index==0 || unit.id in completed || allUnits[index-1].id in completed
                    val attempts=attemptsByUnit[unit.id].orEmpty()
                    val mastery=attempts.filter { it.correct!=null }.map { Evidence(it.activityId,it.correct==true,it.help,it.at) }.let { MemoryEngine.estimate(it,a.rules) }
                    val label=when { !available->"Bloccata"; unit.id in completed && mastery.state=="Consolidato"->"Padroneggiata"; unit.id in completed->"Completata"; attempts.any { it.correct==false }->"Da consolidare"; attempts.isNotEmpty()->"In corso"; else->"Disponibile" }
                    FramedCard(onClick={ vm.begin(version.id,unit.id) },enabled=available,modifier=Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                            if(!prefs.focus && !prefs.highContrast && LocalDensity.current.fontScale<1.5f) {
                                val art=when(label) {
                                    "Bloccata" -> ArtLibrary.artifact(11)
                                    "Padroneggiata" -> badgeArt(9)
                                    "Completata" -> ArtLibrary.artifact(15)
                                    "Da consolidare" -> badgeArt(3)
                                    "In corso" -> badgeArt(8)
                                    else -> badgeArt(5)
                                }
                                CinematicArt(art,Modifier.size(64.dp).clip(CircleShape).border(1.dp,Brass,CircleShape))
                            }
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                Text("TAPPA ${index+1} · $label",style=MaterialTheme.typography.labelLarge,
                                    color=if(unit.id in completed) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface)
                                Text(unit.title,style=MaterialTheme.typography.titleLarge)
                                val readings=unit.activities.count { it.type==ActivityType.TEXT }
                                val tests=unit.activities.count { it.type in AiAuthoring.quizTypes }
                                val other=unit.activities.size-readings-tests
                                val details=buildList {
                                    if(readings>0) add(if(readings==1) "1 lettura" else "$readings letture")
                                    if(tests>0) add("$tests quiz")
                                    if(other>0) add(if(other==1) "1 prova" else "$other prove")
                                }
                                Text(details.joinToString(" · "),style=MaterialTheme.typography.bodyMedium)
                            }
                            if(available) CinematicIcon(Icons.AutoMirrored.Filled.ArrowForward,"Apri tappa")
                        }
                    }
                }
                offset+=chapter.units.size
            }
        }
    }
}
@Composable fun GuardianOverview(data:AppData,profile:ProfileRow,controls:@Composable ()->Unit) {
    val prefs=LocalLuminaPreferences.current
    val bonus=prefs.vault.stats(prefs.economy)
    val stage=guardianStage(data,profile)
    val points=data.points(profile.id)
    val level=Progression.level(points.xp)
    val guardian=Guardian.valueOf(profile.guardian)
    val stats=listOf("Potere arcano" to points.intelligence,"Forza interiore" to points.effort,"Precisione magica" to points.concentration,"Energia vitale" to points.growth)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        val aura=prefs.vault.worn.any { Treasury.items[it].slot==7 } ||
            prefs.vault.worn.groupBy { Treasury.items[it].collection }.values.any { it.size>=4 }
        JourneyPortrait(profile.guardianName,guardian.motto,"${guardian.creature} · Forma $stage · Livello ${level.number}",
            SoundRouting.settings[listOf(0,6,8,9,5)[guardian.ordinal]],guardian,stage,companion=true,aura=aura)
        controls()
        Text("Il docente può cambiare il Custode dall’Officina.",style=MaterialTheme.typography.bodyMedium)
        LuminaCard(Modifier.fillMaxWidth()) {
            Text("${points.xp} XP complessivi · ${points.crystals.crystalCount()}",style=MaterialTheme.typography.titleLarge)
            LinearProgressIndicator(progress={ level.current.toFloat()/level.next },modifier=Modifier.fillMaxWidth())
            Text("${level.current} / ${level.next} XP verso il prossimo livello")
        }
        LuminaCard(Modifier.fillMaxWidth()) {
            Text("Le qualità del tuo Custode",style=MaterialTheme.typography.titleLarge)
            Text("Ogni totale somma i punti base del Custode e i bonus dell’equipaggiamento.")
            GuardianCompass(stats,bonus)
            Text("Le barre mostrano i punti base verso il prossimo traguardo di 100.",style=MaterialTheme.typography.bodySmall)
            Text("Questi valori descrivono il personaggio. Le tue capacità personali non vengono valutate da questo grafico.",style=MaterialTheme.typography.bodyMedium)
        }
    }
}
@Composable fun ReviewScreen(data:AppData,profile:ProfileRow,vm:LuminaViewModel) {
    val now by produceState(System.currentTimeMillis()) { while(true) { value=System.currentTimeMillis(); kotlinx.coroutines.delay(30_000) } }
    val day=Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val missionCourses=remember(data.assignments,data.versions,profile.id) { data.catalog(profile.id) }
    val conceptIds=remember(missionCourses) { missionCourses.flatMap { it.content.chapters }.flatMap { it.concepts }.map { it.id }.toSet() }
    val due=data.reviews.filter { it.profileId==profile.id && it.conceptId in conceptIds && it.due<=now }
    val dueIds=due.map { it.conceptId }.toSet()
    val encountered=remember(data.attempts,profile.id) {
        data.attempts.filter { it.profileId==profile.id }.flatMap { LuminaJson.decodeFromString<List<String>>(it.concepts) }.toSet()
    }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item { SceneHeader("Memoria di Lumina","Ripassa ciò che hai già incontrato, senza fretta e senza perdere progressi.",ArtLibrary.setting("Giardini della conoscenza")) }
        item { SectionTitle("Le tue missioni","Obiettivi facoltativi creati dal docente. Nessuna penalità per i giorni di pausa.") }
        if(missionCourses.none { it.content.missions.any { mission -> mission.enabled } }) item {
            LuminaCard { Text("Non ci sono missioni pubblicate per questa selezione."); Text("Il docente può crearle nel pannello Missioni dell’avventura.") }
        }
        missionCourses.forEach { entry ->
            val events=missionEvents(profile.id,entry.content.id,data.versions,data.attempts,data.progress,data.rewards)
            entry.content.missions.filter { it.enabled }.forEach { mission -> item(key="${entry.content.id}-${mission.id}") {
                val zone=ZoneId.systemDefault()
                val count=MissionEngine.progress(mission,events,day,zone)
                val reward=data.rewards.firstOrNull { it.profileId==profile.id && it.eventKey==MissionEngine.rewardKey(entry.content.id,mission.id,day) }
                val fraction=count.toFloat()/mission.target.coerceAtLeast(1)
                FramedCard(Modifier.fillMaxWidth()) {
                    BoxWithConstraints(Modifier.fillMaxWidth().padding(18.dp)) {
                        val enoughRoom=maxWidth>=390.dp*LocalDensity.current.fontScale
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(18.dp),verticalAlignment=Alignment.CenterVertically) {
                            if(enoughRoom) MissionMedal(mission.objective,fraction,reward!=null)
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                Text("${entry.content.subject} · ${entry.content.title}",style=MaterialTheme.typography.labelMedium)
                                Text(mission.title,style=MaterialTheme.typography.titleLarge)
                                if(mission.description.isNotBlank()) Text(mission.description)
                                Text("${mission.objective.label} · $count/${mission.target}")
                                if(!enoughRoom || !showStudentArt()) LinearProgressIndicator(progress={ fraction },modifier=Modifier.fillMaxWidth())
                                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                    CinematicIcon(Icons.Default.Diamond,null)
                                    Text(if(reward!=null) "Ricompensa ottenuta oggi · ${reward.crystals.crystalCount()}" else "Ricompensa · ${mission.crystals.crystalCount()}",
                                        style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.secondary)
                                }
                            }
                        }
                    }
                }
            } }
        }

        item { SectionTitle("Ripassi programmati") }
        if(due.isEmpty()) item { LuminaCard(Modifier.fillMaxWidth()) { CinematicIcon(Icons.Default.Spa,null); Text("La memoria sta riposando.",style=MaterialTheme.typography.titleLarge); Text("Non hai ripassi in scadenza. Puoi sempre tornare alle tappe già disponibili.") } }
        var available=0
        missionCourses.forEach { (version,a) ->
            val complete=data.progress.filter { it.profileId==profile.id && it.versionId==version.id && it.completed }.map { it.unitId }.toSet()
            val allUnits=a.units()
            allUnits.forEachIndexed { index,u ->
                val candidates=MemoryEngine.candidates(u.activities,encountered,dueIds)
                if(candidates.isNotEmpty() && (index==0 || u.id in complete || allUnits[index-1].id in complete)) {
                    available++
                    item(key="review-${version.id}-${u.id}") { BoundPage(bookmark=Emerald) { Text(a.title,style=MaterialTheme.typography.labelLarge); Text(u.title,style=MaterialTheme.typography.titleLarge); Text("${candidates.size.quantity("prova", "prove")} su concetti già incontrati"); PrimaryButton("Ripassa con il Custode",{ vm.begin(version.id,u.id,true) }) } }
                }
            }
        }
        if(due.isNotEmpty() && available==0) item { Text("I concetti in scadenza non hanno prove assegnate disponibili. Il docente può aggiungerle nell’Officina.") }
    }
}
fun conceptsFor(data:AppData,profile:ProfileRow):List<Concept> = data.assigned(profile.id).flatMap { LuminaJson.decodeFromString<Adventure>(it.content).chapters }.flatMap { it.concepts }.distinctBy { it.id }
fun evidenceFor(data:AppData,profile:ProfileRow,id:String)=data.attempts.filter { it.profileId==profile.id && it.correct!=null && id in LuminaJson.decodeFromString<List<String>>(it.concepts) }.map { Evidence(it.activityId,it.correct==true,it.help,it.at) }
@Composable fun GrimoireScreen(data:AppData,profile:ProfileRow) {
    var query by rememberSaveable(profile.id) { mutableStateOf("") }
    val encountered=remember(data.attempts,profile.id) {
        data.attempts.filter { it.profileId==profile.id }.flatMap { LuminaJson.decodeFromString<List<String>>(it.concepts) }.toSet()
    }
    val chapters=remember(data.versions,data.assignments,profile.id) { data.catalog(profile.id).flatMap { it.content.chapters } }
    val pages=remember(chapters,encountered) {
        chapters.flatMap { chapter -> chapter.concepts.filter { it.id in encountered }.map { chapter to it } }.distinctBy { it.second.id }
    }
    val visible=pages.filter { (chapter,c) ->
        c.title.contains(query,true) || c.definition.contains(query,true) || chapter.title.contains(query,true)
    }
    val scale=LocalDensity.current.fontScale
    LazyVerticalGrid(columns=GridCells.Adaptive(352.dp*scale),modifier=Modifier.fillMaxSize(),
        contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        item(span={ GridItemSpan(maxLineSpan) }) {
            SceneHeader("Il Grimorio della conoscenza","Le pagine si aprono con le tue scoperte.",ArtLibrary.setting("Biblioteca arcana"))
        }
        item(span={ GridItemSpan(maxLineSpan) }) {
            OutlinedTextField(query,{ query=it },Modifier.fillMaxWidth(),label={ Text("Cerca una conoscenza") },
                singleLine=true,leadingIcon={ CinematicIcon(Icons.Default.Search,null) },
                supportingText={ Text("${visible.size} di ${pages.size.quantity("pagina", "pagine")} · Cerca anche per capitolo") })
        }
        if(visible.isEmpty()) item(span={ GridItemSpan(maxLineSpan) }) {
            BoundPage {
                Text(if(pages.isEmpty()) "Non ci sono ancora pagine da mostrare. Esplora una tappa per scoprire nuovi concetti."
                    else "Nessuna pagina corrisponde alla ricerca.")
                if(query.isNotBlank()) OutlinedButton({ query="" }) { Text("Mostra tutte le pagine") }
            }
        }
        items(count=visible.size,key={ visible[it].second.id }) { index ->
            val (chapter,c)=visible[index]
            val mastery=remember(data.attempts,c.id,profile.id) { MemoryEngine.estimate(evidenceFor(data,profile,c.id)) }
            PageEntrance(c.id) {
                BoundPage(bookmark=if(mastery.state=="Consolidato") Emerald else Brass) {
                    Text(chapter.title,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(c.title,style=MaterialTheme.typography.headlineMedium)
                    HorizontalDivider(Modifier.width(58.dp),color=MaterialTheme.colorScheme.outline)
                    Text(c.definition.ifBlank { "Il docente può aggiungere una definizione a questa pagina." },style=MaterialTheme.typography.bodyLarge)
                    Text(mastery.state,color=MaterialTheme.colorScheme.secondary,style=MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
val achievementRules=linkedMapOf("La prima scintilla" to "Completa una tappa.","Apprendista arcano" to "Completa un capitolo.","Mente brillante" to "Raggiungi dieci risposte autonome corrette.","Il coraggio di riprovare" to "Supera una difficoltà incontrata in precedenza.","Custode della memoria" to "Completa cinque ripassi programmati.")
@Composable fun AchievementScreen(data:AppData,profile:ProfileRow) {
    val unlocked=data.unlocks.filter { it.profileId==profile.id }.associateBy { it.key }
    val titles=achievementRules.keys.toList()
    val obtained=titles.count { it in unlocked }
    var selected by rememberSaveable(profile.id) { mutableStateOf<String?>(null) }
    val date=remember { DateTimeFormatter.ofPattern("dd/MM/yyyy") }
    val art=showStudentArt()
    val scale=LocalDensity.current.fontScale
    fun status(title:String)=unlocked[title]?.let {
        "Ottenuta il "+Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).format(date)
    } ?: "Un traguardo ancora da scoprire"
    LazyVerticalGrid(columns=GridCells.Adaptive(225.dp*scale),modifier=Modifier.fillMaxSize(),
        contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        item(span={ GridItemSpan(maxLineSpan) }) {
            SceneHeader("L’album dei traguardi","${obtained.quantity("carta ottenuta", "carte ottenute")} · ogni scoperta ha il suo tempo",ArtLibrary.setting("Cittadella delle stelle"))
        }
        items(count=titles.size,key={ titles[it] }) { index ->
            val title=titles[index]
            val earned=title in unlocked
            PageEntrance(title) {
                FramedCard(onClick={ selected=title },modifier=Modifier.fillMaxWidth()) {
                    if(art) Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(
                        if(earned) Color(0xFF4F3A24) else Color(0xFF283B41),Night))).padding(18.dp),contentAlignment=Alignment.Center) {
                        MeritSeal(index,earned)
                        if(!earned) Artifact(11,Modifier.size(38.dp).align(Alignment.BottomCenter).clip(CircleShape))
                    }
                    Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        Text(title,style=MaterialTheme.typography.titleLarge)
                        Text(achievementRules.getValue(title),style=MaterialTheme.typography.bodyMedium)
                        Text(status(title),style=MaterialTheme.typography.labelLarge,
                            color=if(earned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    selected?.takeIf { it in titles }?.let { title ->
        val paid=data.rewards.find { it.profileId==profile.id && it.eventKey=="badge:$title" }
        AlertDialog(onDismissRequest={ selected=null },confirmButton={ TextButton({ selected=null }) { Text("Torna all’album") } },
            text={
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    if(art) MeritSeal(titles.indexOf(title),title in unlocked,large=true)
                    Text(title,style=MaterialTheme.typography.headlineMedium)
                    Text(achievementRules.getValue(title))
                    Text(status(title))
                    if(paid!=null) Text(paid.crystals.quantity("cristallo ricevuto", "cristalli ricevuti"),style=MaterialTheme.typography.titleMedium)
                }
            })
    }
}
@Composable fun ProgressScreen(data:AppData,profile:ProfileRow,vm:LuminaViewModel) {
    KnowledgeExpedition(data,profile.id) { version,unit -> vm.begin(version,unit,true) }
}
@Composable fun JournalScreen(data:AppData,profile:ProfileRow,vm:LuminaViewModel) {
    // Scope the saved search and open entry to their owner when the navigation stack is restored.
    key(profile.id) { ExplorerJournal(data,profile,vm) }
}
@Composable private fun ExplorerJournal(data:AppData,profile:ProfileRow,vm:LuminaViewModel) {
    var selected by rememberSaveable(profile.id) { mutableStateOf<String?>(null) }
    var query by rememberSaveable(profile.id) { mutableStateOf("") }
    val noteId=selected
    val entries=data.journal.filter { it.profileId==profile.id }
    val date=remember { DateTimeFormatter.ofPattern("d MMMM yyyy · HH:mm",java.util.Locale.ITALIAN) }
    if(noteId==null) {
        val notes=entries.filter { it.title.contains(query,true) || it.text.contains(query,true) }
        LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            item {
                SceneHeader("Diario dell’esploratore","Le note appartengono al tuo profilo. Il docente può leggerle nei backup e nell’Officina.",ArtLibrary.journal)
            }
            item { PrimaryButton("Una nuova scoperta",{ selected=newId() }) }
            if(entries.isEmpty()) item {
                BoundPage {
                    Text("La prima pagina",style=MaterialTheme.typography.headlineMedium)
                    Text("Quale scoperta di oggi racconteresti a un amico?")
                }
            } else {
                item {
                    OutlinedTextField(query,{ query=it },Modifier.fillMaxWidth(),label={ Text("Cerca nel diario") },singleLine=true,
                        leadingIcon={ CinematicIcon(Icons.Default.Search,null) })
                }
                if(notes.isEmpty()) item { Text("Nessuna annotazione corrisponde alla ricerca.") }
                items(notes,key={ it.id }) { note ->
                    BoundPage(Modifier.clickable(onClickLabel="Apri annotazione") { selected=note.id },bookmark=Arcane) {
                        Text(Instant.ofEpochMilli(note.at).atZone(ZoneId.systemDefault()).format(date),
                            color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelLarge)
                        Text(note.title.ifBlank { "Senza titolo" },style=MaterialTheme.typography.titleLarge)
                        if(note.text.isNotBlank()) Text(note.text,maxLines=3,overflow=TextOverflow.Ellipsis)
                    }
                }
            }
        }
        return
    }
    val original=entries.find { it.id==noteId }
    var title by rememberSaveable(profile.id,noteId) { mutableStateOf(original?.title.orEmpty()) }
    var text by rememberSaveable(profile.id,noteId) { mutableStateOf(original?.text.orEmpty()) }
    var delete by remember(profile.id,noteId) { mutableStateOf(false) }
    fun save(heading:String,body:String,exit:Boolean=false) {
        vm.action {
            vm.repository.saveNote(profile.id,noteId,heading,body)
            if(exit) selected=null
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        SectionTitle("Diario dell’esploratore","Salvataggio automatico")
        BoundPage(bookmark=Arcane) {
            OutlinedTextField(title,{ title=it; save(it,text) },Modifier.fillMaxWidth(),label={ Text("Titolo") })
            OutlinedTextField(text,{ text=it; save(title,it) },Modifier.fillMaxWidth().heightIn(min=240.dp),label={ Text("Che cosa hai scoperto?") })
        }
        PrimaryButton("Salva e torna",{ save(title,text,true) })
        TextButton(onClick={ delete=true }) { Text("Elimina") }
    }
    if(delete) AlertDialog(onDismissRequest={ delete=false },title={ Text("Eliminare questa annotazione?") },
        text={ Text("Questa operazione non può essere annullata.") },
        confirmButton={ TextButton(onClick={ vm.action { vm.repository.deleteNote(profile.id,noteId); selected=null }; delete=false }) { Text("Elimina") } },
        dismissButton={ TextButton(onClick={ delete=false }) { Text("Conserva") } })
}
@Composable fun SettingsScreen(profile:ProfileRow,prefs:Preferences,vm:LuminaViewModel) {
    fun save(p:Preferences) { vm.action { vm.repository.preferences(profile.id,p) } }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        SceneHeader("Il tuo modo di esplorare","Le preferenze vengono salvate per questo profilo.",ArtLibrary.setting("Cittadella delle stelle"))
        LuminaCard { Text("Dimensione del testo · ${(prefs.textScale*100).toInt()}%"); Slider(prefs.textScale,{ save(prefs.copy(textScale=it)) },valueRange=1f..1.6f,steps=5) }
        AudioControls(vm,profile.id,prefs)
        MotionSettings(prefs.theatre) { save(prefs.copy(theatre=it)) }
        SettingToggle("Carattere ad alta leggibilità",prefs.readableFont) { save(prefs.copy(readableFont=it)) }
        SettingToggle("Contrasto elevato",prefs.highContrast) { save(prefs.copy(highContrast=it)) }
        SettingToggle("Modalità scura",prefs.dark) { save(prefs.copy(dark=it)) }
        SettingToggle("Riduci animazioni",prefs.reducedMotion) { save(prefs.copy(reducedMotion=it)) }
        SettingToggle("Modalità Focus",prefs.focus) { save(prefs.copy(focus=it)) }
        SettingToggle("Disattiva i timer",prefs.timerDisabled) { save(prefs.copy(timerDisabled=it)) }
        SettingToggle("Lettura ad alta voce facoltativa",prefs.tts) { save(prefs.copy(tts=it)) }
        if(prefs.tts) { Text("Velocità della voce"); Slider(prefs.speechRate,{ save(prefs.copy(speechRate=it)) },valueRange=.5f..1.5f); Text("Vengono usate solo voci locali. Se non sono disponibili, tutte le attività restano utilizzabili.") }
        Text("Lumina ${BuildConfig.VERSION_NAME} · Dati conservati sul dispositivo. Nessun account, pubblicità o tracciamento. Prima di disinstallare, chiedi al docente un backup.",style=MaterialTheme.typography.bodySmall)
    }
}
@Composable fun SettingToggle(label:String,checked:Boolean,onChange:(Boolean)->Unit) { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { Text(label,Modifier.weight(1f)); Switch(checked,onChange) } }

fun guardianStage(data:AppData,profile:ProfileRow):Int {
    val p=LuminaJson.decodeFromString<Preferences>(profile.settings)
    return p.vault.visible(p.economy,Progression.level(data.points(profile.id).xp).number)
}
@Composable fun WorldMapScreen(data:AppData,profile:ProfileRow,prefs:Preferences,vm:LuminaViewModel) {
    val catalog = remember(data.assignments, data.versions, profile.id) { data.catalog(profile.id) }
    val trip=remember(profile.id) { vm.journey }
    LaunchedEffect(trip) { vm.journey=null }
    MapTrail(catalog, prefs, journey=trip, completedFor = { versionId ->
        data.progress.filter { it.profileId == profile.id && it.versionId == versionId && it.completed }
            .map { it.unitId }.toSet()
    }) { versionId, unitId -> vm.begin(versionId, unitId) }
}

@Composable
internal fun MapTrail(
    catalog: List<CatalogEntry>,
    prefs: Preferences,
    completedFor: (String) -> Set<String>,
    journey:Journey?=null,
    onOpen: (String, String) -> Unit
) {
    val state = rememberLazyListState()
    val illustrated = catalog.isNotEmpty() && !prefs.focus && !prefs.highContrast
    Box(Modifier.fillMaxSize()) {
        if (illustrated) MapPanorama(state, prefs.reducedMotion)
        LazyColumn(Modifier.fillMaxSize(), state = state, contentPadding = PaddingValues(24.dp)) {
            val opening = catalog.firstOrNull()?.let { entry ->
                entry.content.chapters.firstOrNull()?.let { MapScene("${entry.version.id}-${it.id}", ArtLibrary.setting(it.setting)) }
            }
            item(contentType = opening) {
                MapHeading("L’atlante di Lumina", "Segui il sentiero: le conoscenze acquisite illuminano il mondo.", illustrated)
            }
            if (catalog.isEmpty()) item {
                LuminaCard {
                    Text("La mappa prenderà forma con i Regni e le Avventure creati nell’Officina.")
                    Text("Non ci sono percorsi pubblicati per questo profilo.")
                }
            }
            var previousScene = opening
            catalog.forEach { (version, adventure) ->
                val allUnits = adventure.units()
                val completed = completedFor(version.id)
                var unitOffset = 0
                adventure.chapters.forEachIndexed { chapterIndex, chapter ->
                    val chapterKey = "${version.id}-${chapter.id}"
                    val art = ArtLibrary.setting(chapter.setting)
                    val scene = previousScene?.takeIf { it.art == art } ?: MapScene(chapterKey, art)
                    previousScene = scene
                    if (chapterIndex == 0) item(key = version.id, contentType = scene) {
                        MapHeading(adventure.subject, adventure.title, illustrated)
                    }
                    item(key = "map-$chapterKey", contentType = scene) {
                        MapHeading(chapter.title, chapter.setting, illustrated)
                    }
                    val startIndex = unitOffset
                    itemsIndexed(chapter.units, key = { _, unit -> "node-${version.id}-${unit.id}" },
                        contentType = { _, _ -> scene }) { i, unit ->
                        val index = startIndex + i
                        val available = index == 0 || unit.id in completed || allUnits[index - 1].id in completed
                        WorldMapNode(unit, index, available, unit.id in completed, prefs) {
                            onOpen(version.id, unit.id)
                        }
                    }
                    unitOffset += chapter.units.size
                }
            }
        }
        if(journey!=null) Travel(state,catalog,journey,prefs)
    }
}

@Composable
private fun MapHeading(title: String, subtitle: String, illustrated: Boolean) {
    if (illustrated) {
        Surface(Modifier.fillMaxWidth().padding(vertical = 8.dp), color = Night.copy(alpha = .82f),
            contentColor = Parchment, shape = MaterialTheme.shapes.medium) {
            Column(Modifier.padding(16.dp)) { SectionTitle(title, subtitle, subtitleColor = Gold) }
        }
    } else {
        SectionTitle(title, subtitle)
        Spacer(Modifier.height(16.dp))
    }
}
@Composable fun WorldMapNode(unit:UnitContent,index:Int,available:Boolean,completed:Boolean,prefs:Preferences,onOpen:()->Unit) {
    val state=if(completed) "Completata" else if(available) "Disponibile" else "Bloccata"
    if(prefs.focus || prefs.highContrast) {
        FramedCard(onClick=onOpen,enabled=available,modifier=Modifier.fillMaxWidth().padding(bottom=12.dp)) {
            Row(Modifier.padding(20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                CinematicIcon(if(available) Icons.Default.Route else Icons.Default.Lock,null)
                Column { Text("TAPPA ${index+1} · $state"); Text(unit.title,style=MaterialTheme.typography.titleLarge) }
            }
        }
    } else BoxWithConstraints(Modifier.fillMaxWidth().heightIn(min=180.dp)) {
        val compact=maxWidth<520.dp
        val left=index%2==0
        val fraction=if(compact) .5f else if(left) .25f else .75f
        val pulse=phase(4400,available && prefs.effects)
        Canvas(Modifier.matchParentSize()) {
            val nodeY=52.dp.toPx()
            val path=Path().apply {
                moveTo(size.width*.5f,0f)
                cubicTo(size.width*.5f,nodeY*.4f,size.width*fraction,nodeY*.6f,size.width*fraction,nodeY)
                cubicTo(size.width*fraction,size.height*.8f,size.width*.5f,size.height*.8f,size.width*.5f,size.height)
            }
            if(available && prefs.effects) {
                val m=androidx.compose.ui.graphics.PathMeasure()
                m.setPath(path,false)
                val point=m.getPosition(pulse.value*m.length)
                drawCircle(Gold.copy(alpha=.25f),13.dp.toPx(),point)
                drawCircle(Parchment,6.dp.toPx(),point)
            }
            drawPath(path,Night.copy(alpha=.8f),style=Stroke(9.dp.toPx(),cap=StrokeCap.Round))
            drawPath(path,if(completed) Color(0xFFA0D5B6) else Gold,style=Stroke(3.dp.toPx(),cap=StrokeCap.Round))
        }
        Column(Modifier.align(if(compact) Alignment.TopCenter else if(left) Alignment.TopStart else Alignment.TopEnd)
            .fillMaxWidth(if(compact) 1f else .5f).padding(horizontal=14.dp,vertical=20.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            FilledIconButton(onClick=onOpen,enabled=available,modifier=Modifier.size(64.dp).border(2.dp,if(completed) Color(0xFFA0D5B6) else Gold,CircleShape),
                colors=IconButtonDefaults.filledIconButtonColors(containerColor=Night,contentColor=Parchment,disabledContainerColor=Night,disabledContentColor=Parchment)) {
                Artifact(if(!available) 11 else if(completed) 15 else 0,Modifier.size(52.dp),"${unit.title}: ${if(available) "apri tappa" else "bloccata"}")
            }
            Surface(color=Night.copy(alpha=.95f),shape=MaterialTheme.shapes.small,border=BorderStroke(1.dp,Brass)) {
                Column(Modifier.padding(12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("TAPPA ${index+1} · $state",color=Gold,style=MaterialTheme.typography.labelLarge)
                    Text(unit.title,color=Parchment,style=MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}
