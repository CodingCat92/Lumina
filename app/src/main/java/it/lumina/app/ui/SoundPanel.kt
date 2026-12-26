package it.lumina.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.lumina.app.audio.LuminaAudio
import it.lumina.domain.*

val LocalLuminaAudio=staticCompositionLocalOf<LuminaAudio?> { null }
@Composable fun SoundHost(vm:LuminaViewModel,profileId:String?,prefs:Preferences) {
    val owner=LocalLifecycleOwner.current
    val library by vm.sounds.library.collectAsStateWithLifecycle(); val catalog by vm.sounds.catalog.collectAsStateWithLifecycle()
    LaunchedEffect(profileId,prefs) { vm.audio.configure(profileId,prefs) }
    LaunchedEffect(library,catalog) { vm.audio.refresh() }
    DisposableEffect(owner) {
        vm.audio.foreground(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_START) vm.audio.foreground(true) else if(event==Lifecycle.Event.ON_STOP) vm.audio.foreground(false) }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); vm.audio.foreground(false) }
    }
}
@Composable fun AudioQuickControl(vm:LuminaViewModel,profileId:String,prefs:Preferences) {
    var open by remember { mutableStateOf(false) }; val interrupted by vm.audio.interrupted.collectAsStateWithLifecycle()
    IconButton(onClick={ open=true }) { Icon(if(prefs.audio.muted || interrupted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,if(prefs.audio.muted) "Audio disattivato: apri i controlli" else "Controlli audio") }
    if(open) ManuscriptDialog(onDismissRequest={ open=false },title={ Text("Il suono di Lumina") },text={ Column(Modifier.verticalScroll(rememberScrollState())) { AudioControls(vm,profileId,prefs) } },confirmButton={ TextButton(onClick={ open=false }) { Text("Chiudi") } })
}
@Composable fun AudioControls(vm:LuminaViewModel,profileId:String,prefs:Preferences) {
    fun save(audio:AudioPreferences) { val next=prefs.copy(audio=audio.safe()); vm.audio.configure(profileId,next); vm.audio.resumeAudio(); vm.action { vm.repository.preferences(profileId,next) } }
    val interrupted by vm.audio.interrupted.collectAsStateWithLifecycle()
    SettingToggle("Audio attivo",!prefs.audio.muted) { save(prefs.audio.copy(muted=!it)) }
    if(interrupted && !prefs.audio.muted) OutlinedButton(onClick={ vm.audio.resumeAudio() }) { Text("Riprendi l’audio") }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick={ save(AudioPreferences.cinematic()) }) { Text("Cinematico") }
        OutlinedButton(onClick={ save(AudioPreferences.discreet()) }) { Text("Discreto") }
        OutlinedButton(onClick={ save(prefs.audio.copy(muted=true)) }) { Text("Silenzioso") }
    }
    AudioVolume("Musica",prefs.audio.music) { save(prefs.audio.copy(music=it)) }
    AudioVolume("Ambienti",prefs.audio.ambience) { save(prefs.audio.copy(ambience=it)) }
    AudioVolume("Effetti",prefs.audio.effects) { save(prefs.audio.copy(effects=it)) }
    AudioVolume("Voce didattica",prefs.audio.voice) { save(prefs.audio.copy(voice=it)) }
    SettingToggle("Feedback sonori essenziali in Focus",prefs.audio.focusEffects) { save(prefs.audio.copy(focusEffects=it)) }
    Text("In Focus musica e ambienti restano spenti. La musica si abbassa durante la lettura vocale. Le impostazioni sono personali; le associazioni si modificano soltanto nell’Officina.",style=MaterialTheme.typography.bodySmall)
}
@Composable private fun AudioVolume(title:String,value:Float,onSave:(Float)->Unit) {
    var level by remember(value) { mutableFloatStateOf(value) }
    Text("$title · ${(level*100).toInt()}%")
    Slider(value=level,onValueChange={ level=it },onValueChangeFinished={ onSave(level) })
}
@Composable fun SoundPanel(data:AppData,vm:LuminaViewModel,busy:Boolean) {
    val library by vm.sounds.library.collectAsStateWithLifecycle(); val catalog by vm.sounds.catalog.collectAsStateWithLifecycle()
    val preview by vm.audio.preview.collectAsStateWithLifecycle(); val message by vm.audio.message.collectAsStateWithLifecycle()
    val all=catalog+library.custom
    val eventNames=remember { SoundEvent.entries.associate { it.name.lowercase() to it.title } }
    var tab by remember { mutableStateOf("Libreria") }; var query by remember { mutableStateOf("") }; var channel by remember { mutableStateOf<SoundChannel?>(null) }
    var scope by remember { mutableStateOf("global") }; var event by remember { mutableStateOf(SoundEvent.MUSIC) }
    var selecting by remember { mutableStateOf(false) }; var deleting by remember { mutableStateOf<SoundTrack?>(null) }
    var title by remember { mutableStateOf("") }; var license by remember { mutableStateOf("") }; var importChannel by remember { mutableStateOf(SoundChannel.MUSIC) }
    val selectedProfile=data.profiles.find { it.id==vm.selected.value }
    val courses=remember(data.adventures) { data.adventures.map { LuminaJson.decodeFromString<Adventure>(it.draft) } }
    val scopes=listOf("global" to "Tutta Lumina")+SoundRouting.settings.map { "environment:$it" to "Ambiente · $it" }+Guardian.entries.map { "guardian:${it.name}" to "Custode · ${it.title}" }+courses.flatMap { a -> a.chapters.flatMap { c -> listOf("chapter:${c.id}" to "${a.title} / ${c.title}")+c.units.map { "unit:${it.id}" to "${a.title} / ${c.title} / ${it.title}" } } }
    DisposableEffect(Unit) { onDispose { vm.audio.stopPreview() } }
    LazyColumn(Modifier.testTag("sound-panel"),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { SectionTitle("Suoni e musica","Orchestra, mistero e meraviglia. ${catalog.size} suoni inclusi, ${library.custom.size} importati. Tutto disponibile offline.") }
        item { Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) { listOf("Libreria","Associazioni","Importa e conserva","Volumi").forEach { label -> FilterChip(tab==label,{ tab=label },label={ Text(label) }) } } }
        if(message!=null) item { Text(message!!); TextButton(onClick={ vm.audio.clearMessage() }) { Text("Chiudi messaggio") } }
        if(preview!=null) item { OutlinedButton(onClick={ vm.audio.stopPreview() }) { Text("Ferma anteprima · ${all.find { it.id==preview }?.title.orEmpty()}") } }
        when(tab) {
            "Volumi" -> item { if(selectedProfile!=null) { Text("Impostazioni di ${selectedProfile.name}"); AudioControls(vm,selectedProfile.id,LuminaJson.decodeFromString(selectedProfile.settings)) } }
            "Libreria" -> {
                item { Text("Le anteprime si ascoltano al 65% del volume multimediale del dispositivo. Per iniziare, attiva l’audio dai controlli in alto.",style=MaterialTheme.typography.bodySmall) }
                item { OutlinedTextField(query,{ query=it },label={ Text("Cerca titolo, atmosfera o evento") },modifier=Modifier.fillMaxWidth()); Row(Modifier.horizontalScroll(rememberScrollState())) { FilterChip(channel==null,{ channel=null },label={ Text("Tutti") }); SoundChannel.entries.forEach { c -> FilterChip(channel==c,{ channel=c },label={ Text(c.title) }) } } }
                items(all.filter { (channel==null || it.channel==channel) && (it.title+" "+it.description+" "+eventNames[it.id.substringBeforeLast('_')].orEmpty()).contains(query.trim(),true) },key={ it.id }) { track -> LuminaCard(Modifier.fillMaxWidth()) {
                    Text(track.title,style=MaterialTheme.typography.titleMedium); Text("${track.channel.title} · ${track.seconds.toInt()} s"); Text(track.description)
                    Row { OutlinedButton(onClick={ vm.gate.authorize(); vm.audio.audition(track) }) { Text("Ascolta") }; if(track.imported) TextButton(onClick={ deleting=track }) { Text("Elimina") } }
                    Text(track.license,style=MaterialTheme.typography.bodySmall)
                } }
            }
            "Associazioni" -> {
                item { Text("La tappa prevale sul capitolo, poi sull’ambientazione, sul Custode e sulle impostazioni generali. Il silenzio è una scelta esplicita. Le modifiche sonore valgono subito, senza alterare attività o progressi.") }
                item { SoundChoice("Dove",scope,scopes) { scope=it }; SoundChoice("Evento",event.name,SoundEvent.entries.map { it.name to it.title }) { event=SoundEvent.valueOf(it) } }
                item {
                    val ids=library.bindings[SoundRouting.key(scope,event)]
                    Text(when { ids==null -> "Selezione automatica"; ids.isEmpty() -> "Silenzio"; else -> ids.mapNotNull { id -> all.find { it.id==id }?.title }.joinToString("\n") })
                    PrimaryButton("Scegli dalla libreria",{ selecting=true },enabled=!busy)
                    TextButton(onClick={ vm.action { vm.sounds.assign(scope,event,emptyList()) } },enabled=!busy) { Text("Silenzia questo evento") }
                    TextButton(onClick={ vm.action { vm.sounds.assign(scope,event,null) } },enabled=!busy) { Text("Ripristina selezione automatica") }
                }
            }
            "Importa e conserva" -> {
                item { Text("Importa audio locali fino a 20 MB e 3 minuti: MP3, Ogg Vorbis, WAV o AAC compatibili con Android. Usa materiali di cui puoi disporre e annotane la provenienza. Dopo il selettore Android reinserisci il PIN per completare l’importazione.") }
                item { OutlinedTextField(title,{ title=it },label={ Text("Titolo del suono") }); OutlinedTextField(license,{ license=it },label={ Text("Autore, provenienza e licenza") }); SoundChoice("Categoria",importChannel.name,SoundChannel.entries.map { it.name to it.title }) { importChannel=SoundChannel.valueOf(it) } }
                item { PrimaryButton("Scegli file audio",{ vm.gate.authorize(); vm.transfer.value=TransferPlan("audio",audioTitle=title,audioLicense=license,audioChannel=importChannel) },enabled=title.isNotBlank() && license.isNotBlank() && !busy) }
                item { HorizontalDivider(); Text("Conserva la libreria sonora",style=MaterialTheme.typography.titleLarge); Text("Il pacchetto .luminasound conserva file importati e associazioni. Esportalo insieme al backup didattico: il backup dei progressi conserva i volumi personali, ma non gli allegati sonori. I suoni inclusi nell’app non richiedono backup.") }
                item { PrimaryButton("Esporta libreria .luminasound",{ vm.gate.authorize(); vm.transfer.value=TransferPlan("sound-export") },enabled=!busy); OutlinedButton(onClick={ vm.gate.authorize(); vm.transfer.value=TransferPlan("sound-import") },enabled=!busy) { Text("Importa libreria .luminasound") }; Text("Il pacchetto audio non è cifrato: condividi solo file adatti alla destinazione. I conflitti di associazione vengono segnalati.",style=MaterialTheme.typography.bodySmall) }
            }
        }
    }
    if(selecting) {
        var choices by remember(scope,event) { mutableStateOf(library.bindings[SoundRouting.key(scope,event)] ?: emptyList()) }
        ManuscriptDialog(onDismissRequest={ selecting=false; vm.audio.stopPreview() },title={ Text("Suoni per ${event.title}") },text={ Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(if(event.channel==SoundChannel.EFFECT) "Seleziona più varianti per evitare ripetizioni consecutive." else "Seleziona una traccia continua.")
            all.filter { it.channel==event.channel }.forEach { track ->
                SettingToggle(track.title,track.id in choices) { yes -> choices=if(!yes) choices-track.id else if(event.channel==SoundChannel.EFFECT) choices+track.id else listOf(track.id) }
                TextButton(onClick={ vm.gate.authorize(); vm.audio.audition(track) }) { Text("Ascolta ${track.title}") }
            }
        } },confirmButton={ TextButton(onClick={ val ids=choices; vm.action { vm.sounds.assign(scope,event,ids); vm.audio.stopPreview(); selecting=false } },enabled=!busy) { Text("Salva associazione") } },dismissButton={ TextButton(onClick={ selecting=false; vm.audio.stopPreview() }) { Text("Annulla") } })
    }
    deleting?.let { track -> ManuscriptDialog(onDismissRequest={ deleting=null },title={ Text("Eliminare ${track.title}?") },text={ Text("Verranno rimossi il file importato e i suoi collegamenti. Le associazioni rimaste senza suoni torneranno automatiche.") },confirmButton={ TextButton(onClick={ vm.audio.stopPreview(); vm.action { vm.sounds.remove(track.id); deleting=null; vm.audio.refresh() } }) { Text("Elimina") } },dismissButton={ TextButton(onClick={ deleting=null }) { Text("Annulla") } }) }
}
@Composable private fun SoundChoice(label:String,value:String,options:List<Pair<String,String>>,onChange:(String)->Unit) {
    var open by remember { mutableStateOf(false) }
    Text(label,style=MaterialTheme.typography.labelLarge)
    Box { OutlinedButton(onClick={ open=true }) { Text(options.find { it.first==value }?.second ?: value) }; DropdownMenu(open,{ open=false }) { options.forEach { (id,title) -> DropdownMenuItem(text={ Text(title) },onClick={ onChange(id); open=false }) } } }
}
