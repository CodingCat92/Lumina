package it.lumina.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import it.lumina.app.data.*
import it.lumina.app.BuildConfig
import it.lumina.domain.*
import java.time.*
import java.time.format.DateTimeFormatter
import kotlin.math.*

@Composable fun AdventureScreen(data:AppData,profile:ProfileRow,prefs:Preferences,vm:LuminaViewModel,world:Boolean) {
    val assigned=data.assigned(profile.id)
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(20.dp)) {
        item { SectionTitle(if(world) "Un mondo che cresce con te" else "Bentornato, ${profile.name}",if(world) "Ogni tappa completata accende una nuova scoperta." else "Non serve correre. La prossima scoperta ti aspetta.",subtitleColor=MaterialTheme.colorScheme.onBackground) }
        if(!prefs.focus && !prefs.highContrast) item {
            Box(Modifier.fillMaxWidth().heightIn(min=240.dp).clip(RoundedCornerShape(16.dp))) {
                Landscape(Modifier.matchParentSize(),assigned.firstOrNull()?.let { LuminaJson.decodeFromString<Adventure>(it.content).chapters.firstOrNull()?.setting })
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Night.copy(alpha=.95f),Night.copy(alpha=.7f),Night.copy(alpha=.3f)))))
                Row(Modifier.fillMaxWidth().padding(24.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("IL TUO VIAGGIO",color=Gold,style=MaterialTheme.typography.labelLarge)
                        Text("Piccoli passi.\nGrandi scoperte.",color=androidx.compose.ui.graphics.Color.White,style=MaterialTheme.typography.headlineMedium)
                        Text("Insieme a ${profile.guardianName}",color=androidx.compose.ui.graphics.Color.White)
                    }
                    GuardianArt(Guardian.valueOf(profile.guardian),Modifier.width(100.dp).height(170.dp),guardianStage(data,profile))
                }
            }
        }
        val pending=data.sessions.filter { it.profileId==profile.id }
        items(pending,key={ "session-${it.id}" }) { s -> LuminaCard { Text("Un viaggio da riprendere",style=MaterialTheme.typography.titleMedium); Text("La sessione conserva la versione con cui hai iniziato."); PrimaryButton("Riprendi",{ vm.resume(s) }) } }
        if(assigned.isEmpty()) item { LuminaCard { Text("Il tuo mondo è pronto a nascere."); Text("Il docente può creare e assegnare un’avventura dall’Officina.") } }
        assigned.forEach { version ->
            val a=LuminaJson.decodeFromString<Adventure>(version.content)
            item(key=version.id) { SectionTitle("${a.subject} · ${a.title}","Versione ${version.number} · ${a.units().size} tappe",subtitleColor=MaterialTheme.colorScheme.onBackground) }
            a.chapters.forEach { chapter ->
                item(key="${version.id}-${chapter.id}") { Column(verticalArrangement=Arrangement.spacedBy(12.dp)) { SceneHeader(chapter.title,chapter.setting,ArtLibrary.setting(chapter.setting)); if(chapter.narrative.isNotBlank()) LuminaCard { Text(chapter.narrative) } } }
                items(chapter.units,key={ "${version.id}-${it.id}" }) { unit ->
                    val completed=data.progress.filter { it.profileId==profile.id && it.versionId==version.id && it.completed }.map { it.unitId }.toSet()
                    val index=a.units().indexOf(unit)
                    val available=index==0 || unit.id in completed || a.units()[index-1].id in completed
                    val attempts=data.attempts.filter { it.profileId==profile.id && it.versionId==version.id && it.unitId==unit.id }
                    val mastery=attempts.filter { it.correct!=null }.map { Evidence(it.activityId,it.correct==true,it.help,it.at) }.let { MemoryEngine.estimate(it,a.rules) }
                    val label=when { !available->"Bloccata"; unit.id in completed && mastery.state=="Consolidato"->"Padroneggiata"; unit.id in completed->"Completata"; attempts.any { it.correct==false }->"Da consolidare"; attempts.isNotEmpty()->"In corso"; else->"Disponibile" }
                    val color=when(label) { "Completata","Padroneggiata"->Emerald; "Bloccata"->Color.Gray; "Da consolidare"->Color(0xFF995B26); "In corso"->Color(0xFF326D9A); else->Arcane }
                    FramedCard(onClick={ vm.begin(version.id,unit.id) },enabled=available,modifier=Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {
                            Box(Modifier.size(56.dp).background(color,CircleShape),contentAlignment=Alignment.Center) { CinematicIcon(when(label) { "Bloccata"->Icons.Default.Lock; "Padroneggiata"->Icons.Default.Star; "Completata"->Icons.Default.Check; else->Icons.Default.Route },null,tint=Color.White) }
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) { Text("TAPPA ${index+1} · $label",style=MaterialTheme.typography.labelMedium,color=if(prefs.dark) MaterialTheme.colorScheme.onSurface else color); Text(unit.title,style=MaterialTheme.typography.titleLarge); Text("${unit.activities.size} prove · circa 5–10 minuti",style=MaterialTheme.typography.bodyMedium) }
                            if(available) CinematicIcon(Icons.AutoMirrored.Filled.ArrowForward,"Apri tappa")
                        }
                    }
                }
            }
        }
    }
}
@Composable fun GuardianOverview(data:AppData,profile:ProfileRow,vm:LuminaViewModel,controls:@Composable ()->Unit) {
    val prefs=LocalLuminaPreferences.current
    val bonus=prefs.vault.stats(prefs.economy)
    val stage=guardianStage(data,profile)

    val points=data.points(profile.id); val level=Progression.level(points.xp); val guardian=Guardian.valueOf(profile.guardian)
    val stats=listOf("Potere arcano" to points.intelligence,"Forza interiore" to points.effort,"Precisione magica" to points.concentration,"Energia vitale" to points.growth)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),verticalArrangement=Arrangement.spacedBy(20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        SectionTitle(profile.guardianName,"${guardian.creature} · Forma $stage · Livello ${level.number}")
        Box(Modifier.fillMaxWidth().height(300.dp),contentAlignment=Alignment.Center) {
            CinematicArt(ArtLibrary.setting(SoundRouting.settings[listOf(0,6,8,9,5)[guardian.ordinal]]),Modifier.matchParentSize())
            Ambient(guardian.ordinal,Modifier.matchParentSize())
            GuardianArt(guardian,Modifier.width(192.dp).height(298.dp),stage)
            if(prefs.vault.worn.any { Treasury.items[it].slot==7 } || prefs.vault.worn.groupBy { Treasury.items[it].collection }.values.any { it.size>=4 })
                Magic(Gold,stage,Modifier.matchParentSize())
        }
        controls()
        Text("Il docente può cambiare il Custode dall’Officina.")
        Text(guardian.motto,style=MaterialTheme.typography.titleMedium)
        LuminaCard(Modifier.fillMaxWidth()) { Text("${points.xp} XP complessivi · ${points.crystals} cristalli"); LinearProgressIndicator(progress={ level.current.toFloat()/level.next },modifier=Modifier.fillMaxWidth()); Text("${level.current} / ${level.next} XP verso il prossimo livello") }
        LuminaCard(Modifier.fillMaxWidth()) {
            Text("Le qualità del tuo Custode",style=MaterialTheme.typography.titleLarge)
            Text("Sono caratteristiche del personaggio, non misure delle tue capacità personali.")
            stats.forEachIndexed { index,(name,value) -> Text("$name · $value + ${bonus[index]} = ${value+bonus[index]} punti"); LinearProgressIndicator(progress={ (value%100)/100f },modifier=Modifier.fillMaxWidth()) }
            Text("Le barre mostrano i punti base verso il prossimo traguardo di 100.",style=MaterialTheme.typography.bodySmall)
            Canvas(Modifier.fillMaxWidth().height(220.dp).semantics { contentDescription=stats.joinToString { "${it.first}: ${it.second} punti" } }) {
                val center=Offset(size.width/2,size.height/2); val radius=min(size.width,size.height)*.43f
                repeat(4) { ring -> val r=radius*(ring+1)/4; drawPath(Path().apply { moveTo(center.x,center.y-r); lineTo(center.x+r,center.y); lineTo(center.x,center.y+r); lineTo(center.x-r,center.y); close() },Color(0x558D80A5),style=Stroke(1.dp.toPx())) }
                val p=Path(); stats.forEachIndexed { index,(_,value) -> val r=radius*(value%100)/100; val angle=-PI/2+index*PI/2; val x=center.x+(cos(angle)*r).toFloat(); val y=center.y+(sin(angle)*r).toFloat(); if(index==0) p.moveTo(x,y) else p.lineTo(x,y) }; p.close(); drawPath(p,Arcane.copy(alpha=.35f)); drawPath(p,Arcane,style=Stroke(2.dp.toPx()))
            }
        }
        LuminaCard(Modifier.fillMaxWidth()) { Text("Incantesimi simbolici",style=MaterialTheme.typography.titleLarge)
            if(points.xp==0) Text("La Scintilla della curiosità si accenderà con i primi XP.")
            else { CinematicIcon(Icons.Default.AutoAwesome,null,tint=MaterialTheme.colorScheme.primary); Text("Scintilla della curiosità · Hai mosso i primi passi nella conoscenza."); OutlinedButton(onClick={ vm.audio.event(SoundEvent.SPELL,2) }) { Text("Ascolta l’incantesimo") } }
            if(points.growth>=50) Text("Radici della crescita · Hai nutrito l’energia del tuo Custode.")
            if(points.intelligence>=100) Text("Luce dell’autonomia · Le tue scoperte illuminano il cammino.")
        }
    }
}
@Composable fun ReviewScreen(data:AppData,profile:ProfileRow,vm:LuminaViewModel) {
    val day by produceState(LocalDate.now()) { while(true) { value=LocalDate.now(); kotlinx.coroutines.delay(30_000) } }
    val conceptIds=conceptsFor(data,profile).map { it.id }.toSet()
    val due=data.reviews.filter { it.profileId==profile.id && it.conceptId in conceptIds && it.due<=System.currentTimeMillis() }
    val attempts=data.attempts.filter { it.profileId==profile.id }
    val encountered=attempts.flatMap { LuminaJson.decodeFromString<List<String>>(it.concepts) }.toSet()
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item { SceneHeader("Memoria di Lumina","Ripassa ciò che hai già incontrato, senza fretta e senza perdere progressi.",ArtLibrary.setting("Giardini della conoscenza")) }
        item { SectionTitle("Le tue missioni","Obiettivi facoltativi creati dal docente. Nessuna penalità per i giorni di pausa.") }
        val missionCourses=data.catalog(profile.id)
        if(missionCourses.none { it.content.missions.any { mission -> mission.enabled } }) item {
            LuminaCard { Text("Non ci sono missioni pubblicate per questa selezione."); Text("Il docente può crearle nel pannello Missioni dell’avventura.") }
        }
        missionCourses.forEach { entry ->
            val events=missionEvents(profile.id,entry.content.id,data.versions,data.attempts,data.progress,data.rewards)
            entry.content.missions.filter { it.enabled }.forEach { mission -> item(key="${entry.content.id}-${mission.id}") {
                val zone=ZoneId.systemDefault()
                val count=MissionEngine.progress(mission,events,day,zone)
                val reward=data.rewards.firstOrNull { it.profileId==profile.id && it.eventKey==MissionEngine.rewardKey(entry.content.id,mission.id,day) }
                LuminaCard(Modifier.fillMaxWidth()) {
                    Text("${entry.content.subject} · ${entry.content.title}",style=MaterialTheme.typography.labelMedium)
                    Text(mission.title,style=MaterialTheme.typography.titleLarge)
                    if(mission.description.isNotBlank()) Text(mission.description)
                    Text("${mission.objective.label} · $count/${mission.target}")
                    LinearProgressIndicator(progress={ count.toFloat()/mission.target },modifier=Modifier.fillMaxWidth())
                    Text(if(reward!=null) "Ricompensa ottenuta oggi · ${reward.crystals} cristalli" else "Ricompensa: ${mission.crystals} cristalli")
                }
            } }
        }

        if(due.isEmpty()) item { LuminaCard { CinematicIcon(Icons.Default.Spa,null); Text("La memoria sta riposando.",style=MaterialTheme.typography.titleLarge); Text("Non hai ripassi in scadenza. Puoi sempre tornare alle tappe già disponibili.") } }
        var available=0
        data.assigned(profile.id).forEach { version ->
            val a=LuminaJson.decodeFromString<Adventure>(version.content)
            val complete=data.progress.filter { it.profileId==profile.id && it.versionId==version.id && it.completed }.map { it.unitId }.toSet()
            a.units().forEachIndexed { index,u ->
                val candidates=MemoryEngine.candidates(u.activities,encountered,due.map { it.conceptId }.toSet())
                if(candidates.isNotEmpty() && (index==0 || u.id in complete || a.units()[index-1].id in complete)) {
                    available++
                    item(key="review-${version.id}-${u.id}") { LuminaCard { Text(u.title,style=MaterialTheme.typography.titleLarge); Text("${candidates.size} prove su concetti già incontrati"); PrimaryButton("Ripassa con il Custode",{ vm.begin(version.id,u.id,true) }) } }
                }
            }
        }
        if(due.isNotEmpty() && available==0) item { Text("I concetti in scadenza non hanno prove assegnate disponibili. Il docente può aggiungerle nell’Officina.") }
    }
}
fun conceptsFor(data:AppData,profile:ProfileRow):List<Concept> = data.assigned(profile.id).flatMap { LuminaJson.decodeFromString<Adventure>(it.content).chapters }.flatMap { it.concepts }.distinctBy { it.id }
fun evidenceFor(data:AppData,profile:ProfileRow,id:String)=data.attempts.filter { it.profileId==profile.id && it.correct!=null && id in LuminaJson.decodeFromString<List<String>>(it.concepts) }.map { Evidence(it.activityId,it.correct==true,it.help,it.at) }
@Composable fun GrimoireScreen(data:AppData,profile:ProfileRow) {
    var query by rememberSaveable { mutableStateOf("") }
    val encountered=data.attempts.filter { it.profileId==profile.id }.flatMap { LuminaJson.decodeFromString<List<String>>(it.concepts) }.toSet()
    val concepts=conceptsFor(data,profile).filter { it.id in encountered && (it.title.contains(query,true) || it.definition.contains(query,true)) }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item { SceneHeader("Il Grimorio della conoscenza","Le pagine si aprono con le tue scoperte.",ArtLibrary.setting("Biblioteca arcana")) }
        item { OutlinedTextField(query,{ query=it },Modifier.fillMaxWidth(),label={ Text("Cerca una conoscenza") },leadingIcon={ CinematicIcon(Icons.Default.Search,null) }) }
        if(concepts.isEmpty()) item { Text("Non ci sono ancora pagine da mostrare. Esplora una tappa per scoprire nuovi concetti.") }
        items(concepts,key={ it.id }) { c -> PageEntrance(c.id) { LuminaCard { CinematicIcon(Icons.Default.AutoStories,null,tint=MaterialTheme.colorScheme.primary); Text(c.title,style=MaterialTheme.typography.titleLarge); Text(c.definition,style=MaterialTheme.typography.bodyLarge); Text(MemoryEngine.estimate(evidenceFor(data,profile,c.id)).state,color=MaterialTheme.colorScheme.secondary) } } }
    }
}
val achievementRules=linkedMapOf("La prima scintilla" to "Completa una tappa.","Apprendista arcano" to "Completa un capitolo.","Mente brillante" to "Raggiungi dieci risposte autonome corrette.","Il coraggio di riprovare" to "Supera una difficoltà incontrata in precedenza.","Custode della memoria" to "Completa cinque ripassi programmati.")
@Composable fun AchievementScreen(data:AppData,profile:ProfileRow) {
    val unlocks=data.unlocks.filter { it.profileId==profile.id }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item { SceneHeader("L’album dei traguardi","${unlocks.size} carte ottenute · ogni scoperta ha il suo tempo",ArtLibrary.setting("Cittadella delle stelle")) }
        achievementRules.forEach { (title,rule) -> item { val unlocked=unlocks.find { it.key==title }; PageEntrance(title) { LuminaCard { Artifact(if(unlocked==null) 11 else listOf(12,5,13,14,3)[achievementRules.keys.indexOf(title)],Modifier.size(100.dp)); Text(title,style=MaterialTheme.typography.titleLarge); Text(rule); Text(unlocked?.let { "Ottenuta il "+Instant.ofEpochMilli(it.at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd/MM/yyyy")) } ?: "Un traguardo ancora da scoprire") } } } }
    }
}
@Composable fun ProgressScreen(data:AppData,profile:ProfileRow) {
    val attempts=data.attempts.filter { it.profileId==profile.id }; val graded=attempts.filter { it.correct!=null }; val concepts=conceptsFor(data,profile)
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
        item { SceneHeader("Il tuo albero della conoscenza","Queste sono stime didattiche: servono a scegliere il prossimo passo.",ArtLibrary.setting("Giardini della conoscenza")) }
        item { LuminaCard { Text("${data.progress.filter { it.profileId==profile.id && it.completed }.distinctBy { it.unitId }.size} tappe completate",style=MaterialTheme.typography.titleLarge); Text("${graded.count { it.correct==true && it.help==0 }} risposte autonome corrette · ${graded.size} tentativi valutabili"); Text("${data.points(profile.id).xp} XP del Custode") } }
        item {
            val seen=remember(data.attempts,concepts,profile.id) {
                val exposed=attempts.flatMap { LuminaJson.decodeFromString<List<String>>(it.concepts) }.toSet()
                concepts.filter { it.id in exposed }
            }
            var selectedLeaf by remember(seen) { mutableStateOf<Concept?>(null) }
            val ripe=remember(seen,data.attempts) { seen.filter { MemoryEngine.estimate(evidenceFor(data,profile,it.id)).state=="Consolidato" }.map { it.id }.toSet() }
            KnowledgeTree(seen,ripe) { selectedLeaf=seen[it] }
            if(seen.isNotEmpty()) Text("${seen.size} concetti scoperti · ${ripe.size} frutti dorati")
            selectedLeaf?.let { c -> LuminaCard { Text(c.title,style=MaterialTheme.typography.titleLarge); Text(c.definition) } }
        }
        items(concepts,key={ it.id }) { concept -> val mastery=MemoryEngine.estimate(evidenceFor(data,profile,concept.id)); LuminaCard { Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { CinematicIcon(if(mastery.state=="Consolidato") Icons.Default.Park else Icons.Default.Eco,null,tint=Emerald); Text(concept.title,style=MaterialTheme.typography.titleLarge) }; Text(mastery.state); mastery.score?.let { score -> LinearProgressIndicator(progress={ score.toFloat() },Modifier.fillMaxWidth()); Text("${(score*100).roundToInt()}% · ${mastery.validEvidence} evidenze · ${mastery.independent} successi autonomi") }; if(mastery.score==null) Text("Nessuna evidenza valutabile: non significa mancata acquisizione.") } }
    }
}
@Composable fun JournalScreen(data:AppData,profile:ProfileRow,vm:LuminaViewModel) {
    var selected by rememberSaveable(profile.id) { mutableStateOf<String?>(null) }; var title by rememberSaveable(profile.id,selected) { mutableStateOf(data.journal.find { it.id==selected && it.profileId==profile.id }?.title ?: "") }; var text by rememberSaveable(profile.id,selected) { mutableStateOf(data.journal.find { it.id==selected && it.profileId==profile.id }?.text ?: "") }; var query by rememberSaveable { mutableStateOf("") }; var delete by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        SceneHeader("Diario dell’esploratore","Le annotazioni appartengono al tuo profilo. Il docente può leggerle nei backup e nell’Officina; non vengono pubblicate.",ArtLibrary.journal)
        if(selected==null) {
            PrimaryButton("Una nuova scoperta",{ selected=newId(); title=""; text="" })
            OutlinedTextField(query,{ query=it },Modifier.fillMaxWidth(),label={ Text("Cerca nel diario") })
            data.journal.filter { it.profileId==profile.id && (it.title.contains(query,true) || it.text.contains(query,true)) }.forEach { note -> FramedCard(onClick={ selected=note.id; title=note.title; text=note.text },Modifier.fillMaxWidth()) { Column(Modifier.padding(18.dp)) { Text(note.title.ifBlank { "Senza titolo" },style=MaterialTheme.typography.titleLarge); Text(note.text.take(160)) } } }
        } else {
            OutlinedTextField(title,{ value -> title=value; val noteId=selected!!; val body=text; vm.action { vm.repository.saveNote(profile.id,noteId,value,body) } },Modifier.fillMaxWidth(),label={ Text("Titolo") })
            OutlinedTextField(text,{ value -> text=value; val noteId=selected!!; val heading=title; vm.action { vm.repository.saveNote(profile.id,noteId,heading,value) } },Modifier.fillMaxWidth().heightIn(min=240.dp),label={ Text("Che cosa hai scoperto?") })
            Text("Salvataggio automatico",style=MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) { MetalButton(onClick={ val id=selected!!; vm.action { vm.repository.saveNote(profile.id,id,title,text); selected=null } }) { Text("Salva e torna") }; TextButton(onClick={ delete=true }) { Text("Elimina") } }
        }
    }
    if(delete) AlertDialog(onDismissRequest={ delete=false },title={ Text("Eliminare questa annotazione?") },text={ Text("Questa operazione non può essere annullata.") },confirmButton={ TextButton(onClick={ val id=selected!!; vm.action { vm.repository.deleteNote(profile.id,id); selected=null }; delete=false }) { Text("Elimina") } },dismissButton={ TextButton(onClick={ delete=false }) { Text("Conserva") } })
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
    MapTrail(catalog, prefs, completedFor = { versionId ->
        data.progress.filter { it.profileId == profile.id && it.versionId == versionId && it.completed }
            .map { it.unitId }.toSet()
    }) { versionId, unitId -> vm.begin(versionId, unitId) }
}

@Composable
internal fun MapTrail(
    catalog: List<CatalogEntry>,
    prefs: Preferences,
    completedFor: (String) -> Set<String>,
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
