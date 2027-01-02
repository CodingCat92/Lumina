package it.lumina.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import it.lumina.app.data.*
import it.lumina.domain.*
import kotlinx.serialization.encodeToString

@OptIn(ExperimentalLayoutApi::class)
@Composable fun WorkshopScreen(data:AppData,vm:LuminaViewModel,busy:Boolean) {
    var fileMode by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf("Percorsi") }; var editing by rememberSaveable { mutableStateOf<String?>(null) }; var addingProfile by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(vm.authoring.openStudio) {
        if(vm.authoring.openStudio) {
            editing=null
            addingProfile=false
            tab="ChatGPT"; fileMode=false
            vm.authoring.openStudio=false
        }
    }
    LaunchedEffect(vm.authoring.fileReady) {
        if(vm.authoring.fileReady) {
            tab="ChatGPT"; fileMode=true
            vm.authoring.fileReady=false
        }
    }
    LaunchedEffect(vm.pictureReturn) {
        vm.pictureReturn?.let { request ->
            if (request.course.isEmpty()) {
                tab="Immagini"
                editing=null
                vm.pictureReturn=null
            } else editing=request.course
        }
    }
    val row=data.adventures.find { it.id==editing }
    if(row!=null) { AdventureEditor(row,data,vm,busy) { editing=null }; return }
    if(addingProfile) { Column { TextButton(onClick={ addingProfile=false }) { Text("Torna ai profili") }; ProfileForm("Un nuovo esploratore",busy) { name,g,gn -> vm.action { vm.repository.createProfile(name,g,gn); addingProfile=false } } }; return }
    Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) { CinematicIcon(Icons.Default.Handyman,null,Modifier.size(42.dp)); Text("Officina del docente",style=MaterialTheme.typography.headlineMedium,modifier=Modifier.weight(1f)); TextButton(onClick={ vm.gate.close() }) { CinematicIcon(Icons.Default.Lock,null); Text("Blocca") } }
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("Percorsi","Cestino","Profili","Report","ChatGPT","Immagini","Multiplayer","Suoni e musica","Trasferimenti","Economia e Custodi","Azzeramenti","PIN").forEach { label -> FilterChip(tab==label,{ tab=label; if(label=="ChatGPT") fileMode=false },label={ Text(label) }) } }
        when(tab) {
            "Economia e Custodi" -> EconomyPanel(data,vm,busy)
            "Percorsi" -> LazyColumn(verticalArrangement=Arrangement.spacedBy(14.dp)) {
                item { SceneHeader("La tua Officina","Dai forma ai mondi della conoscenza.",ArtLibrary.workshop) }
                item { PrimaryButton("Crea un’avventura da zero",{ val a=Adventure(); vm.action { vm.repository.saveDraft(a); editing=a.id } }) }
                item { OutlinedButton(onClick={ vm.action { editing=vm.repository.addExample() } },modifier=Modifier.fillMaxWidth()) { Text("Aggiungi l’esempio facoltativo sui vulcani") }; Text("Gli esempi sono copie modificabili: nessuna disciplina è obbligatoria.",style=MaterialTheme.typography.bodySmall) }
                items(data.adventures,key={ it.id }) { a -> LuminaCard(Modifier.fillMaxWidth().testTag("workshop-course")) {
                    Text(a.title.ifBlank { "Avventura da nominare" },style=MaterialTheme.typography.titleLarge)
                    val versions=data.versions.filter { it.adventureId==a.id }
                    Text(if(a.archived) "Archiviato · le assegnazioni restano consultabili" else if(versions.isEmpty()) "Bozza" else "${versions.size} versioni pubblicate · visibile a ${data.assignments.count { it.adventureId==a.id }} profili")
                    FlowRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        MetalButton(onClick={ editing=a.id },enabled=!busy) { Text("Modifica") }
                        OutlinedButton(onClick={ vm.action { vm.repository.saveDraft(LuminaJson.decodeFromString<Adventure>(a.draft).independentCopy()) } },enabled=!busy) { Text("Duplica") }
                        TextButton(onClick={ vm.action { vm.repository.archive(a.id) } },enabled=!busy) { Text(if(a.archived) "Ripristina" else "Archivia") }
                        TrashButton(TrashOperation.MOVE,a,vm,busy)
                    }
                } }
            }
            "Cestino" -> TrashPanel(data.trashed,vm,busy) { tab="Percorsi" }
            "Profili" -> ProfilesPanel(data,vm,busy) { addingProfile=true }
            "Report" -> ReportsPanel(data,vm)
            "Suoni e musica" -> SoundPanel(data,vm,busy)
            "Multiplayer" -> GameSetup(data,vm,busy)
            "Immagini" -> PictureArchive(vm,busy)
            "ChatGPT" -> {
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    FilterChip(!fileMode,{ fileMode=false },label={ Text("Progetto guidato") })
                    FilterChip(fileMode,{ fileMode=true },label={ Text("Importa o incolla") })
                }
                Box(Modifier.weight(1f)) {
                    if(fileMode) AiPanel(data,vm,busy) else AdventureStudio(vm) { fileMode=true }
                }
            }
            "Trasferimenti" -> TransfersPanel(data,vm)
            "Azzeramenti" -> ResetPanel(data,vm,busy,onBackup={ tab="Trasferimenti" },onTrash={ tab="Cestino" })
            "PIN" -> PinChangePanel(vm,busy)
        }
    }
}
@Composable fun ProfilesPanel(data:AppData,vm:LuminaViewModel,busy:Boolean,onAdd:()->Unit) {
    var removing by remember { mutableStateOf<ProfileRow?>(null) }; var editing by remember { mutableStateOf<ProfileRow?>(null) }
    LazyColumn(verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item { PrimaryButton("Aggiungi un profilo",onAdd) }
        items(data.profiles,key={ it.id }) { p -> LuminaCard(Modifier.fillMaxWidth()) {
            Text(p.name,style=MaterialTheme.typography.titleLarge); Text("${p.guardianName} · ${Guardian.valueOf(p.guardian).creature}")
            Row { TextButton(onClick={ editing=p }) { Text("Rinomina") }; TextButton(onClick={ removing=p },enabled=data.profiles.size>1) { Text("Elimina profilo e progressi") } }
            Text("Assegna una versione pubblicata. Le sessioni in corso mantengono la versione precedente.")
            data.adventures.forEach { a ->
                val versions=data.versions.filter { it.adventureId==a.id }.sortedByDescending { it.number }
                if(data.assignments.any { it.profileId==p.id && it.adventureId==a.id }) TextButton(onClick={ vm.action { vm.repository.unassign(p.id,a.id) } }) { Text("Nascondi ${a.title} a questo profilo") }
                versions.filter { !a.archived || data.assignments.any { assigned -> assigned.profileId==p.id && assigned.versionId==it.id } }.forEach { v -> val assigned=data.assignments.any { it.profileId==p.id && it.versionId==v.id }; FilterChip(assigned,{ vm.action { vm.repository.assign(p.id,v.id) } },label={ Text("${a.title} · v${v.number}") },enabled=!busy) }
            }
        } }
    }
    removing?.let { p -> ManuscriptDialog(onDismissRequest={ removing=null },title={ Text("Eliminare ${p.name}?") },text={ Text("Tutti i progressi, le risposte, le ricompense e il diario di questo profilo saranno eliminati. Esporta prima un backup se vuoi conservarli.") },confirmButton={ TextButton(onClick={ vm.action { vm.repository.removeProfile(p.id) }; removing=null }) { Text("Elimina definitivamente") } },dismissButton={ TextButton(onClick={ removing=null }) { Text("Annulla") } }) }
    editing?.let { p -> var name by remember(p.id) { mutableStateOf(p.name) }; var guardianName by remember(p.id) { mutableStateOf(p.guardianName) }
        ManuscriptDialog(onDismissRequest={ editing=null },title={ Text("Personalizza il profilo") },text={ Column { OutlinedTextField(name,{ name=it },label={ Text("Nome") }); OutlinedTextField(guardianName,{ guardianName=it },label={ Text("Nome del Custode") }) } },confirmButton={ TextButton(onClick={ vm.action { vm.repository.editProfile(p.copy(name=name,guardianName=guardianName)) }; editing=null },enabled=name.isNotBlank() && guardianName.isNotBlank()) { Text("Salva") } },dismissButton={ TextButton(onClick={ editing=null }) { Text("Annulla") } })
    }
}
@Composable fun ReportsPanel(data:AppData,vm:LuminaViewModel) {
    var id by rememberSaveable { mutableStateOf(data.profiles.firstOrNull()?.id) }
    val profile=data.profiles.find { it.id==id } ?: return
    LazyColumn(verticalArrangement=Arrangement.spacedBy(16.dp)) {
        item { Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { data.profiles.forEach { p -> FilterChip(id==p.id,{ id=p.id },label={ Text(p.name) }) } } }
        item { SceneHeader("Report di ${profile.name}","Le caratteristiche RPG appartengono al Custode e non hanno valore diagnostico.",ArtLibrary.journal) }
        items(conceptsFor(data,profile),key={ it.id }) { c -> val evidence=evidenceFor(data,profile,c.id); val m=MemoryEngine.estimate(evidence); LuminaCard { Text(c.title,style=MaterialTheme.typography.titleMedium); Text("${m.state} · ${evidence.size} tentativi valutabili · ${evidence.count { it.help>0 }} assistiti"); val alternatives=data.assigned(profile.id).flatMap { LuminaJson.decodeFromString<Adventure>(it.content).activities() }.filter { c.id in it.concepts && it.type.graded }.distinctBy { it.id }.size; Text("$alternatives prove alternative disponibili"); if(alternatives<2) Text("Aggiungi altre prove per variare il ripasso.",color=MaterialTheme.colorScheme.error) } }
        item { Text("Risposte e riflessioni",style=MaterialTheme.typography.titleLarge) }
        items(data.attempts.filter { it.profileId==id }.takeLast(100).reversed(),key={ it.id }) { a -> LuminaCard { val version=data.versions.find { it.id==a.versionId }; val activity=version?.let { LuminaJson.decodeFromString<Adventure>(it.content).activities().find { it.id==a.activityId } }; Text(activity?.prompt ?: a.activityId,style=MaterialTheme.typography.titleMedium); val answers=LuminaJson.decodeFromString<List<String>>(a.response).map { answer -> activity?.options?.find { it.id==answer }?.text ?: answer }; Text(answers.joinToString(" · ")); Text("${a.correct?.let { if(it) "Corretta" else "Da approfondire" } ?: "Non valutata automaticamente"} · aiuto ${a.help} · ${a.elapsedMs/1000} s") } }
        item { Text("Diario del profilo",style=MaterialTheme.typography.titleLarge) }
        items(data.journal.filter { it.profileId==id },key={ it.id }) { note -> LuminaCard { Text(note.title,style=MaterialTheme.typography.titleMedium); Text(note.text) } }
        item { Text("Sblocco manuale delle tappe",style=MaterialTheme.typography.titleLarge) }
        data.assigned(profile.id).forEach { v -> val a=LuminaJson.decodeFromString<Adventure>(v.content); items(a.units(),key={ "manual-${v.id}-${it.id}" }) { u -> OutlinedButton(onClick={ vm.action { vm.repository.unlockUnit(profile.id,v.id,u.id) } }) { Text("Segna completata: ${u.title}") } } }
    }
}
@Composable fun PinChangePanel(vm:LuminaViewModel,busy:Boolean) {
    var old by remember { mutableStateOf("") }; var pin by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf("") }
    Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) { Text("Modifica il PIN docente",style=MaterialTheme.typography.titleLarge); Text("È sempre necessario conoscere il PIN precedente."); PinField("PIN precedente",old,{ old=it }); PinField("Nuovo PIN",pin,{ pin=it }); PinField("Conferma nuovo PIN",confirm,{ confirm=it }); PrimaryButton("Modifica e blocca",{ val previous=old; val next=pin; val repeated=confirm; old=""; pin=""; confirm=""; vm.action { vm.gate.change(previous,next,repeated) } },enabled=!busy && old.length==6 && pin.length==6 && pin==confirm) }
}
@Composable fun AdventureEditor(row:AdventureRow,data:AppData,vm:LuminaViewModel,busy:Boolean,onBack:()->Unit) {
    var imagesOpen by remember(row.id) { mutableStateOf(vm.pictureReturn?.course==row.id) }
    LaunchedEffect(vm.pictureReturn) { if(vm.pictureReturn?.course==row.id) imagesOpen=true }
    var draft by remember(row.id) { mutableStateOf(LuminaJson.decodeFromString<Adventure>(row.draft)) }
    val undo=remember(row.id) { mutableStateListOf<Adventure>() }; val redo=remember(row.id) { mutableStateListOf<Adventure>() }
    var chapterId by rememberSaveable(row.id) { mutableStateOf(draft.chapters.firstOrNull()?.id) }
    var unitId by rememberSaveable(row.id) { mutableStateOf(draft.units().firstOrNull()?.id) }
    var activityId by rememberSaveable(row.id) { mutableStateOf<String?>(null) }
    var pane by rememberSaveable { mutableIntStateOf(0) }; var errors by remember { mutableStateOf<List<String>?>(null) }; var preview by remember { mutableStateOf<List<Activity>?>(null) }; var pendingDelete by remember { mutableStateOf<(() -> Unit)?>(null) }
    var bossesOpen by remember { mutableStateOf(false) }
    var publishing by remember { mutableStateOf(false) }; var missionsOpen by remember { mutableStateOf(false) }
    val chapter=draft.chapters.find { it.id==chapterId }; val unit=chapter?.units?.find { it.id==unitId }; val activity=unit?.activities?.find { it.id==activityId }
    fun change(next:Adventure) { undo.add(draft); redo.clear(); draft=next; vm.action { vm.repository.saveDraft(next) } }
    fun chapterChange(next:Chapter) { change(draft.copy(chapters=draft.chapters.map { if(it.id==next.id) next else it })) }
    fun unitChange(next:UnitContent) { if(chapter!=null) chapterChange(chapter.copy(units=chapter.units.map { if(it.id==next.id) next else it })) }
    fun activityChange(next:Activity) { if(unit!=null) unitChange(unit.copy(activities=unit.activities.map { if(it.id==next.id) next else it })) }
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            IconButton(onClick=onBack) { CinematicIcon(Icons.AutoMirrored.Filled.ArrowBack,"Torna ai percorsi") }
            Text("Bozza · ${draft.title}",style=MaterialTheme.typography.titleMedium)
            IconButton(onClick={ if(undo.isNotEmpty()) { redo.add(draft); draft=undo.removeAt(undo.lastIndex); val save=draft; vm.action { vm.repository.saveDraft(save) } } },enabled=undo.isNotEmpty()) { CinematicIcon(Icons.AutoMirrored.Filled.Undo,"Annulla") }
            IconButton(onClick={ if(redo.isNotEmpty()) { undo.add(draft); draft=redo.removeAt(redo.lastIndex); val save=draft; vm.action { vm.repository.saveDraft(save) } } },enabled=redo.isNotEmpty()) { CinematicIcon(Icons.AutoMirrored.Filled.Redo,"Ripristina") }
            OutlinedButton(onClick={ preview=unit?.activities ?: draft.activities() },enabled=draft.activities().isNotEmpty()) { Text("Anteprima") }
            OutlinedButton(onClick={ imagesOpen=true }) { Text("Immagini") }
            OutlinedButton(onClick={ bossesOpen=true }) { Text("Boss e arena") }
            OutlinedButton(onClick={ missionsOpen=true }) { Text("Missioni") }
            MetalButton(onClick={ val problems=Validator.adventure(draft)+AiAuthoring.structureErrors(draft)+draft.pictureProblems(); if(problems.isNotEmpty()) errors=problems else publishing=true },enabled=!busy) { Text("Pubblica") }
        }
        Text("Modifica la bozza, poi pubblica per aggiornare Avventura, Mappa, Allenamento, Grimorio e Progressi dei profili scelti.",style=MaterialTheme.typography.bodySmall)
        BoxWithConstraints(Modifier.weight(1f)) {
            val wide=maxWidth>=1000.dp
            if(!wide) Column { Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("Struttura","Prove","Proprietà").forEachIndexed { index,title -> FilterChip(pane==index,{ pane=index },label={ Text(title) }) } }; Box(Modifier.weight(1f)) {
                when(pane) {
                    0 -> HierarchyPanel(draft,chapterId,unitId,::change,::chapterChange,{ c,u -> chapterId=c; unitId=u; activityId=null; pane=1 },{ pendingDelete=it })
                    1 -> UnitPanel(unit,::unitChange,{ activityId=it; pane=2 },{ pendingDelete=it })
                    2 -> if(activity!=null) ActivityEditor(activity,draft.chapters.flatMap { it.concepts },::activityChange) else Text("Seleziona una prova dal pannello Prove.")
                }
            } } else Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(18.dp)) {
                Box(Modifier.weight(.28f)) { HierarchyPanel(draft,chapterId,unitId,::change,::chapterChange,{ c,u -> chapterId=c; unitId=u; activityId=null },{ pendingDelete=it }) }
                Box(Modifier.weight(.25f)) { UnitPanel(unit,::unitChange,{ activityId=it },{ pendingDelete=it }) }
                Box(Modifier.weight(.47f)) { if(activity!=null) ActivityEditor(activity,draft.chapters.flatMap { it.concepts },::activityChange) else Text("Seleziona una prova per modificarne contenuti, aiuti e soluzioni.") }
            }
        }
    }
    if(imagesOpen) PictureEditor(draft,vm,activity?.id ?: unit?.id ?: chapter?.id ?: draft.id,busy,::change) { imagesOpen=false }
    if(bossesOpen) BossEditor(draft,unitId,{ change(it); bossesOpen=false },{ bossesOpen=false })
    if(missionsOpen) MissionEditorDialog(draft.missions,{ change(draft.copy(missions=it)) }) { missionsOpen=false }
    if(publishing) {
        var recipients by remember { mutableStateOf(data.assignments.filter { it.adventureId==draft.id }.map { it.profileId }.toSet().ifEmpty { setOfNotNull(vm.selected.value) }) }
        ManuscriptDialog(onDismissRequest={ publishing=false },title={ Text("Rendi visibile l’avventura") },text={ Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("I profili selezionati vedranno nomi, prove, concetti e missioni aggiornati in tutte le sezioni. Le sessioni già iniziate conservano i propri contenuti.")
            data.profiles.forEach { profile -> SettingToggle(profile.name,profile.id in recipients) { enabled -> recipients=if(enabled) recipients+profile.id else recipients-profile.id } }
            Text(if(recipients.isEmpty()) "Nessun profilo selezionato: il percorso sarà pubblicato senza comparire nei menu degli alunni." else "I profili non selezionati manterranno le loro assegnazioni precedenti.",style=MaterialTheme.typography.bodySmall)
        } },confirmButton={ TextButton(onClick={ val selected=recipients; vm.action { vm.repository.publish(draft,selected); if(vm.selected.value in selected) { vm.realm.value=draft.subject; vm.adventure.value=draft.id }; publishing=false; errors=listOf("Avventura pubblicata e resa disponibile a ${selected.size} profili. Puoi selezionarla nei menu Regno e Avventura delle sezioni didattiche.") } },enabled=!busy) { Text(if(recipients.isEmpty()) "Pubblica soltanto" else "Pubblica e aggiorna") } },dismissButton={ TextButton(onClick={ publishing=false }) { Text("Torna alla bozza") } })
    }
    errors?.let { list -> ManuscriptDialog(onDismissRequest={ errors=null },title={ Text("Pubblicazione") },text={ Column(Modifier.verticalScroll(rememberScrollState())) { list.forEach { Text(it,Modifier.padding(vertical=6.dp)) } } },confirmButton={ TextButton(onClick={ errors=null }) { Text("Ho capito") } }) }
    pendingDelete?.let { operation -> ManuscriptDialog(onDismissRequest={ pendingDelete=null },title={ Text("Eliminare dalla bozza?") },text={ Text("Le versioni pubblicate e lo storico degli alunni restano conservati. Puoi usare Annulla finché l’editor resta aperto.") },confirmButton={ TextButton(onClick={ operation(); pendingDelete=null }) { Text("Elimina") } },dismissButton={ TextButton(onClick={ pendingDelete=null }) { Text("Conserva") } }) }
    preview?.let { activities -> PreviewDialog(activities) { preview=null } }
}
private fun <T> moved(list:List<T>,from:Int,to:Int)=list.toMutableList().apply { java.util.Collections.swap(this,from,to) }.toList()
@Composable fun HierarchyPanel(draft:Adventure,chapterId:String?,unitId:String?,onDraft:(Adventure)->Unit,onChapter:(Chapter)->Unit,onSelect:(String,String?)->Unit,onDelete:(()->Unit)->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text("Regno e avventura",style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(draft.subject,{ onDraft(draft.copy(subject=it)) },label={ Text("Regno / materia") },modifier=Modifier.fillMaxWidth().testTag("realm-name"))
        OutlinedTextField(draft.title,{ onDraft(draft.copy(title=it)) },label={ Text("Avventura / percorso") },modifier=Modifier.fillMaxWidth().testTag("adventure-name"))
        RelicEditor(draft.relic) { onDraft(draft.copy(relic=it)) }
        Text("Avanzamento",style=MaterialTheme.typography.titleMedium)
        FilterChip(draft.rules.unlock==UnlockMode.COMPLETION,{ onDraft(draft.copy(rules=draft.rules.copy(unlock=UnlockMode.COMPLETION))) },label={ Text("Attività obbligatorie completate") })
        OutlinedButton(onClick={ val c=Chapter(); onDraft(draft.copy(chapters=draft.chapters+c)); onSelect(c.id,null) }) { Text("Aggiungi capitolo") }
        draft.chapters.forEachIndexed { ci,c ->
            FramedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
                TextButton(onClick={ onSelect(c.id,c.units.firstOrNull()?.id) }) { Text(c.title) }
                if(chapterId==c.id) {
                    OutlinedTextField(c.title,{ onChapter(c.copy(title=it)) },label={ Text("Titolo capitolo") },modifier=Modifier.fillMaxWidth().testTag("chapter-name"))
                    if(!LocalLuminaPreferences.current.focus) CinematicArt(ArtLibrary.setting(c.setting),Modifier.fillMaxWidth().height(100.dp))
                    var settingOpen by remember { mutableStateOf(false) }
                    Box { OutlinedButton(onClick={ settingOpen=true }) { Text(c.setting) }; DropdownMenu(settingOpen,{ settingOpen=false }) { ArtLibrary.settings.forEach { title -> DropdownMenuItem(text={ Text(title) },onClick={ onChapter(c.copy(setting=title)); settingOpen=false }) } } }
                    OutlinedTextField(c.narrative,{ onChapter(c.copy(narrative=it)) },label={ Text("Introduzione narrativa") },modifier=Modifier.fillMaxWidth(),minLines=3)
                    MoveControls(ci,draft.chapters.size,{ onDraft(draft.copy(chapters=moved(draft.chapters,ci,it))) },{ onDelete { onDraft(draft.copy(chapters=draft.chapters.filterNot { it.id==c.id })) } })
                    c.units.forEachIndexed { ui,u ->
                        FilterChip(unitId==u.id,{ onSelect(c.id,u.id) },label={ Text("${ui+1}. ${u.title}") })
                        MoveControls(ui,c.units.size,{ onChapter(c.copy(units=moved(c.units,ui,it))) },{ onDelete { onChapter(c.copy(units=c.units.filterNot { it.id==u.id })) } })
                    }
                    OutlinedButton(onClick={ val u=UnitContent(); onChapter(c.copy(units=c.units+u)); onSelect(c.id,u.id) }) { Text("Aggiungi tappa") }
                    Text("Nuclei concettuali",style=MaterialTheme.typography.titleMedium)
                    c.concepts.forEach { concept ->
                        OutlinedTextField(concept.title,{ value -> onChapter(c.copy(concepts=c.concepts.map { if(it.id==concept.id) it.copy(title=value) else it })) },label={ Text("Nome del nucleo") },modifier=Modifier.fillMaxWidth())
                        OutlinedTextField(concept.definition,{ value -> onChapter(c.copy(concepts=c.concepts.map { if(it.id==concept.id) it.copy(definition=value) else it })) },label={ Text("Definizione per il Grimorio") },modifier=Modifier.fillMaxWidth(),minLines=2)
                    }
                    TextButton(onClick={ onChapter(c.copy(concepts=c.concepts+Concept())) }) { Text("Aggiungi nucleo") }
                }
            } }
        }
    }
}
@Composable fun MoveControls(index:Int,size:Int,onMove:(Int)->Unit,onDelete:()->Unit) { Row { IconButton(onClick={ onMove(index-1) },enabled=index>0) { CinematicIcon(Icons.Default.ArrowUpward,"Sposta in alto") }; IconButton(onClick={ onMove(index+1) },enabled=index<size-1) { CinematicIcon(Icons.Default.ArrowDownward,"Sposta in basso") }; IconButton(onClick=onDelete) { CinematicIcon(Icons.Default.DeleteOutline,"Elimina dalla bozza") } } }
@Composable fun UnitPanel(unit:UnitContent?,onChange:(UnitContent)->Unit,onSelect:(String)->Unit,onDelete:(()->Unit)->Unit) {
    if(unit==null) { Text("Crea o seleziona una tappa."); return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Tappa / blocco",style=MaterialTheme.typography.titleLarge)
        Text("${unit.activities.count { it.type==ActivityType.TEXT }} schermate informative · ${unit.activities.count { it.type in AiAuthoring.quizTypes }} quiz")
        OutlinedTextField(unit.title,{ onChange(unit.copy(title=it)) },label={ Text("Nome della tappa") },modifier=Modifier.fillMaxWidth().testTag("unit-name"))
        var adding by remember { mutableStateOf(false) }
        Box { MetalButton(onClick={ adding=true },modifier=Modifier.fillMaxWidth()) { Text("Aggiungi una prova") }; DropdownMenu(adding,{ adding=false }) { (listOf(ActivityType.TEXT)+AiAuthoring.quizTypes+ActivityType.REFLECTION).forEach { type -> DropdownMenuItem(text={ Text(type.title) },onClick={ val a=newActivity(type); onChange(unit.copy(activities=unit.activities+a)); onSelect(a.id); adding=false }) } } }
        Text("Tieni premuta una prova per trascinarla, oppure usa le frecce.",style=MaterialTheme.typography.bodySmall)
        unit.activities.forEachIndexed { index,a ->
            var drag by remember(a.id) { mutableFloatStateOf(0f) }
            FramedCard(onClick={ onSelect(a.id) },modifier=Modifier.fillMaxWidth().graphicsLayer { translationY=drag; alpha=if(drag==0f) 1f else .8f }.pointerInput(unit) {
                detectDragGesturesAfterLongPress(
                    onDrag={ change,offset -> change.consume(); drag+=offset.y },
                    onDragCancel={ drag=0f },
                    onDragEnd={ val target=(index+(drag/150.dp.toPx()).roundToInt()).coerceIn(0,unit.activities.lastIndex); drag=0f; if(target!=index) { val reordered=unit.activities.toMutableList(); reordered.add(target,reordered.removeAt(index)); onChange(unit.copy(activities=reordered)) } }
                )
            }) { Column(Modifier.padding(12.dp)) { Text("${index+1}. ${a.title}",style=MaterialTheme.typography.titleMedium); Text(a.type.title); MoveControls(index,unit.activities.size,{ onChange(unit.copy(activities=moved(unit.activities,index,it))) },{ onDelete { onChange(unit.copy(activities=unit.activities.filterNot { it.id==a.id })) } }); TextButton(onClick={ val copy=a.copy(id=newId(),title=a.title+" (copia)"); onChange(unit.copy(activities=unit.activities+copy)); onSelect(copy.id) }) { Text("Duplica prova") } } } }
    }
}
fun newActivity(type:ActivityType):Activity {
    val options=if(type==ActivityType.TRUE_FALSE) listOf(Option(text="Vero"),Option(text="Falso")) else if(type in listOf(ActivityType.SINGLE,ActivityType.MULTIPLE,ActivityType.MATCH,ActivityType.ORDER)) listOf(Option(),Option()) else emptyList()
    return Activity(title=type.title,type=type,options=options,answers=if(type==ActivityType.ORDER) options.map { it.id } else if(type==ActivityType.MATCH) options.map { it.match } else emptyList())
}
@Composable fun ActivityEditor(a:Activity,concepts:List<Concept>,onChange:(Activity)->Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) {
        if(a.type !in AiAuthoring.quizTypes && a.type!=ActivityType.TEXT && a.type!=ActivityType.REFLECTION) {
            Text("Tipo precedente: converti questa prova prima di pubblicare.")
            AiAuthoring.quizTypes.forEach { type -> OutlinedButton(onClick={ val fresh=newActivity(type); onChange(fresh.copy(id=a.id,title=a.title,prompt=a.prompt,body=a.body,concepts=a.concepts,explanation=a.explanation,hints=a.hints)) }) { Text("Converti in ${type.title}") } }
            return@Column
        }
        Text(a.type.title,style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(a.title,{ onChange(a.copy(title=it)) },Modifier.fillMaxWidth(),label={ Text("Titolo interno") })
        OutlinedTextField(a.prompt,{ onChange(a.copy(prompt=it)) },Modifier.fillMaxWidth().testTag("activity-prompt"),label={ Text("Consegna") },minLines=2)
        OutlinedTextField(a.body,{ onChange(a.copy(body=it)) },Modifier.fillMaxWidth(),label={ Text("Contenuto / spiegazione iniziale") },minLines=3)
        if(a.type==ActivityType.TEXT) {
            OutlinedTextField(a.readingTarget.takeIf { it>0 }?.toString().orEmpty(),{ onChange(a.copy(readingTarget=it.toIntOrNull()?.coerceAtLeast(0) ?: 0)) },label={ Text("Lunghezza desiderata (facoltativa)") })
            SettingToggle("Obiettivo in righe di testo",a.readingTargetLines) { onChange(a.copy(readingTargetLines=it)) }
            Text("${AiAuthoring.words(a.body)} parole · ${a.body.lines().size} righe di testo. L’obiettivo non limita il contenuto o la leggibilità.")
        }
        if(a.options.isNotEmpty() || a.type in AiAuthoring.quizTypes) {
            val pairing=a.type==ActivityType.MATCH
            Text(when(a.type) {
                ActivityType.ORDER -> "Tessere nell’ordine corretto"
                ActivityType.MATCH -> "Coppie corrette"
                else -> "Opzioni e soluzioni"
            },style=MaterialTheme.typography.titleMedium)
            if(pairing) Text("Inserisci almeno due coppie. Puoi usare parole e definizioni, sinonimi o traduzioni. Lumina mescola le due colonne durante il gioco.")
            a.options.forEachIndexed { index,o ->
                OutlinedTextField(o.text,{ value -> onChange(a.copy(options=a.options.map { if(it.id==o.id) it.copy(text=value) else it })) },Modifier.fillMaxWidth(),label={ Text(if(pairing) "Coppia ${index+1} · Termine" else "Opzione ${index+1}") })
                if(pairing) OutlinedTextField(o.match,{ value -> val options=a.options.map { if(it.id==o.id) it.copy(match=value) else it }; onChange(a.copy(options=options,answers=options.map { it.match })) },Modifier.fillMaxWidth(),label={ Text("Coppia ${index+1} · Parola o definizione") })
                if(a.type in listOf(ActivityType.SINGLE,ActivityType.MULTIPLE,ActivityType.TRUE_FALSE)) SettingToggle("Soluzione corretta",o.id in a.answers) { checked -> onChange(a.copy(answers=if(a.type==ActivityType.MULTIPLE) if(checked) a.answers+o.id else a.answers-o.id else if(checked) listOf(o.id) else emptyList())) }
                if(a.type!=ActivityType.TRUE_FALSE) TextButton(onClick={ val options=a.options.filterNot { it.id==o.id }; onChange(a.copy(options=options,answers=when(a.type) { ActivityType.MATCH->options.map { it.match }; ActivityType.ORDER->options.map { it.id }; else->a.answers-o.id })) }) { Text(if(pairing) "Rimuovi coppia" else "Rimuovi opzione") }
            }
            if(a.type!=ActivityType.TRUE_FALSE) OutlinedButton(onClick={ val options=a.options+Option(); onChange(a.copy(options=options,answers=when(a.type) { ActivityType.ORDER->options.map { it.id }; ActivityType.MATCH->options.map { it.match }; else->a.answers })) }) { Text(if(pairing) "Aggiungi coppia" else "Aggiungi opzione") }
        }
        if(a.type in listOf(ActivityType.SHORT,ActivityType.COMPLETION)) {
            OutlinedTextField(a.answers.joinToString("\n"),{ onChange(a.copy(answers=it.split('\n').filter(String::isNotBlank))) },Modifier.fillMaxWidth(),label={ Text("Risposte equivalenti, una per riga") },minLines=2)
            SettingToggle("Ignora maiuscole",a.normalization.ignoreCase) { onChange(a.copy(normalization=a.normalization.copy(ignoreCase=it))) }
            SettingToggle("Ignora punteggiatura",a.normalization.ignorePunctuation) { onChange(a.copy(normalization=a.normalization.copy(ignorePunctuation=it))) }
            SettingToggle("Ignora accenti",a.normalization.ignoreAccents) { onChange(a.copy(normalization=a.normalization.copy(ignoreAccents=it))) }
        }
        if(a.type==ActivityType.OPEN) Text("Questa risposta viene registrata per il docente, senza valutazione automatica e senza bloccare la tappa.")
        Text("Feedback e aiuti",style=MaterialTheme.typography.titleLarge)
        OutlinedTextField(a.positive,{ onChange(a.copy(positive=it)) },Modifier.fillMaxWidth(),label={ Text("Feedback positivo") })
        OutlinedTextField(a.corrective,{ onChange(a.copy(corrective=it)) },Modifier.fillMaxWidth(),label={ Text("Feedback per il recupero") })
        OutlinedTextField(a.explanation,{ onChange(a.copy(explanation=it)) },Modifier.fillMaxWidth(),label={ Text("Spiegazione della soluzione") },minLines=2)
        a.hints.forEachIndexed { index,hint -> OutlinedTextField(hint,{ value -> onChange(a.copy(hints=a.hints.mapIndexed { i,s -> if(i==index) value else s })) },Modifier.fillMaxWidth(),label={ Text("Aiuto ${index+1}"+if(index==3) " · soluzione completa" else "") }) }
        if(a.hints.size<4) TextButton(onClick={ onChange(a.copy(hints=a.hints+"")) }) { Text("Aggiungi livello di aiuto") }
        if(a.hints.isNotEmpty()) TextButton(onClick={ onChange(a.copy(hints=a.hints.dropLast(1))) }) { Text("Rimuovi ultimo aiuto") }
        Text("Nuclei associati",style=MaterialTheme.typography.titleMedium)
        if(concepts.isEmpty()) Text("Crea i nuclei nel pannello Struttura.")
        concepts.forEach { c -> FilterChip(c.id in a.concepts,{ onChange(a.copy(concepts=if(c.id in a.concepts) a.concepts-c.id else a.concepts+c.id)) },label={ Text(c.title.ifBlank { "Nucleo senza nome" }) }) }
        SettingToggle("Obbligatoria",a.required) { onChange(a.copy(required=it)) }; SettingToggle("Disponibile nel ripasso",a.reviewable) { onChange(a.copy(reviewable=it)) }
        Text("Timer",style=MaterialTheme.typography.titleMedium)
        TimerMode.entries.forEach { mode -> FilterChip(a.timer==mode,{ onChange(a.copy(timer=mode)) },label={ Text(when(mode) { TimerMode.FREE->"Libera"; TimerMode.STOPWATCH->"Cronometro"; TimerMode.CHALLENGE->"Sfida con bonus"; TimerMode.COUNTDOWN->"Conto alla rovescia" }) }) }
        if(a.timer!=TimerMode.FREE) OutlinedTextField(a.seconds.toString(),{ it.toIntOrNull()?.let { seconds -> onChange(a.copy(seconds=seconds)) } },Modifier.fillMaxWidth(),label={ Text("Durata in secondi") })
        Validator.activity(a).forEach { Text(it,color=MaterialTheme.colorScheme.error) }
    }
}
@Composable fun PreviewDialog(activities:List<Activity>,onClose:()->Unit) {
    var index by remember { mutableIntStateOf(0) }; var response by remember(index) { mutableStateOf<List<String>>(emptyList()) }; var feedback by remember(index) { mutableStateOf<String?>(null) }
    if(activities.isEmpty()) return
    val a=activities[index]
    ManuscriptDialog(onDismissRequest=onClose,title={ Text("Anteprima · ${index+1}/${activities.size}") },text={ Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)) { Text("Simulazione: nessun progresso o premio viene registrato.",style=MaterialTheme.typography.bodySmall); IllustratedText(a); ActivityInput(a,response,{ response=it },false); feedback?.let { Text(it) } } },confirmButton={ Row { TextButton(onClick={ feedback=Evaluator.check(a,response).feedback }) { Text("Verifica") }; TextButton(onClick={ if(index<activities.lastIndex) index++ else onClose() }) { Text(if(index<activities.lastIndex) "Avanti" else "Chiudi") } } },dismissButton={ TextButton(onClick=onClose) { Text("Esci") } })
}
