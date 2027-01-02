package it.lumina.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import it.lumina.app.data.*
import it.lumina.domain.*

// UI receives immutable snapshots. No direct SQL calls from composables.
data class AppData(val profiles:List<ProfileRow>,val adventures:List<AdventureRow>,val versions:List<VersionRow>,val assignments:List<AssignmentRow>,val attempts:List<AttemptRow>,val rewards:List<RewardRow>,val progress:List<ProgressRow>,val sessions:List<SessionRow>,val reviews:List<ReviewRow>,val journal:List<JournalRow>,val unlocks:List<UnlockRow>,val trashed:List<AdventureRow> = emptyList()) {
    fun assigned(profile:String)=assignments.filter { it.profileId==profile }.mapNotNull { assignment -> versions.find { it.id==assignment.versionId } }
    fun points(profile:String)=rewards.filter { it.profileId==profile }.fold(Points()) { p,r -> p+Points(r.intelligence,r.effort,r.concentration,r.growth,r.crystals) }
}
@Composable fun snapshot(vm:LuminaViewModel):AppData {
    val profiles by vm.profiles.collectAsStateWithLifecycle(); val adventures by vm.adventures.collectAsStateWithLifecycle()
    val versions by vm.versions.collectAsStateWithLifecycle(); val assignments by vm.assignments.collectAsStateWithLifecycle()
    val attempts by vm.attempts.collectAsStateWithLifecycle(); val rewards by vm.rewards.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle(); val sessions by vm.sessions.collectAsStateWithLifecycle()
    val reviews by vm.reviews.collectAsStateWithLifecycle(); val journal by vm.journal.collectAsStateWithLifecycle(); val unlocks by vm.unlocks.collectAsStateWithLifecycle()
    val rows=AppData(profiles,adventures,versions,assignments,attempts,rewards,progress,sessions,reviews,journal,unlocks)
    return remember(rows) { rows.visible() }
}
data class Destination(val route:String,val title:String,val icon:ImageVector)
val destinations=listOf(
    Destination("adventure","Avventura",Icons.Default.Explore),Destination("world","Mappa del mondo",Icons.Default.Map),
    Destination("guardian","Custode",Icons.Default.AutoAwesome),Destination("review","Allenamento",Icons.Default.Psychology),
    Destination("grimoire","Grimorio",Icons.AutoMirrored.Filled.MenuBook),Destination("achievements","Achievement",Icons.Default.WorkspacePremium),
    Destination("treasures","Tesori",Icons.Default.Diamond),Destination("journal","Diario",Icons.AutoMirrored.Filled.Notes),Destination("progress","Progressi",Icons.Default.Insights),
    Destination("settings","Accessibilità",Icons.Default.AccessibilityNew),Destination("workshop","Officina del docente",Icons.Default.Handyman)
)
@Composable fun LuminaRoot(vm:LuminaViewModel=hiltViewModel()) {
    val allGames by vm.games.collectAsStateWithLifecycle(); val gameOpen by vm.gameOpen.collectAsStateWithLifecycle()
    val data=snapshot(vm); val selected by vm.selected.collectAsStateWithLifecycle(); val configured by vm.configured.collectAsStateWithLifecycle()
    val games=remember(allGames,data.versions) {
        allGames.filter { game ->
            val id=LuminaJson.decodeFromString<GameState>(game.state).versionId
            data.versions.any { it.id==id }
        }
    }
    val ready by vm.ready.collectAsStateWithLifecycle(); val unlocked by vm.gate.unlocked.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle(); val busy by vm.busy.collectAsStateWithLifecycle(); val session by vm.currentSession.collectAsStateWithLifecycle()
    val realmChoice by vm.realm.collectAsStateWithLifecycle(); val adventureChoice by vm.adventure.collectAsStateWithLifecycle()
    val profile=data.profiles.find { it.id==selected }; val prefs=profile?.let { LuminaJson.decodeFromString<Preferences>(it.settings) } ?: Preferences()
    CompositionLocalProvider(LocalLuminaAudio provides vm.audio, LocalPictureStore provides vm.repository) {
    SoundHost(vm,profile?.id,prefs)
    LuminaTheme(prefs) {
        val view=LocalView.current
        SideEffect {
            (view.context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window,view).apply {
                    isAppearanceLightStatusBars=!prefs.dark
                    isAppearanceLightNavigationBars=!prefs.dark
                }
            }
        }
        TransferHost(vm)
        if(vm.showIntro && profile!=null && ready) {
            if(prefs.animate && prefs.theatre.films && prefs.theatre.intro && !prefs.theatre.economyMode) Prologue { vm.showIntro=false }
            else SideEffect { vm.showIntro=false }
        }
        AppBackdrop {
            if(ready && (configured==false || (unlocked && (data.profiles.isEmpty() || prefs.guardianSelectionRequired)))) {
                RealmBackdrop(RealmScene.FIRST_LIGHT)
            }
            when {
                !ready || configured==null -> Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) { CircularProgressIndicator() }
                configured==false -> SetupScreen(vm,busy)
                data.profiles.isEmpty() -> if(!unlocked) {
                    RealmBackdrop(RealmScene.WORKSHOP)
                    PinScreen(vm,busy)
                } else ProfileForm("Il tuo primo esploratore",busy) { name,g,gn -> vm.action { val id=vm.repository.createProfile(name,g,gn); vm.selected.value=id; vm.gate.close() } }
                profile==null -> Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) { CircularProgressIndicator() }
                prefs.guardianSelectionRequired && !unlocked -> {
                    RealmBackdrop(RealmScene.WORKSHOP)
                    PinScreen(vm,busy)
                }
                prefs.guardianSelectionRequired -> Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
                    SectionTitle("Una nuova avventura, ${profile.name}","Scegli nuovamente il tuo Custode. I percorsi assegnati sono pronti dall’inizio.")
                    Guardian.entries.forEach { g -> OutlinedButton(onClick={ vm.action { vm.repository.chooseInitialGuardian(profile.id,g); vm.gate.close() } },enabled=!busy,modifier=Modifier.fillMaxWidth()) {
                        GuardianArt(g,Modifier.size(80.dp)); Text("${g.title} · ${g.creature}")
                    } }
                }
                gameOpen && games.any { it.profileId==profile.id } -> {
                    RealmBackdrop(RealmScene.SKY)
                    GameScreen(games.first { it.profileId==profile.id },data,profile,vm,busy)
                }
                session!=null && data.versions.any { it.id==session?.versionId } -> ActivityScreen(vm,session!!,data,profile,prefs,busy)
                else -> {
                    val catalog=data.catalog(profile.id)
                    val activeAdventure=adventureChoice?.takeIf { id -> catalog.any { it.content.id==id } }
                    val activeRealm=catalog.find { it.content.id==activeAdventure }?.content?.subject ?: realmChoice?.takeIf { title -> catalog.any { it.content.subject==title } }
                    val selectedIds=catalog.filter { (activeRealm==null || it.content.subject==activeRealm) && (activeAdventure==null || it.content.id==activeAdventure) }.map { it.content.id }.toSet()
                    val scoped=data.scoped(profile.id,selectedIds)
                    val nav=rememberNavController(); val back by nav.currentBackStackEntryAsState(); val route=back?.destination?.route ?: "adventure"
                    var profileMenu by remember { mutableStateOf(false) }; var more by remember { mutableStateOf(false) }
                    val first=if(route in listOf("adventure","world")) catalog.firstOrNull { it.content.id in selectedIds }?.content?.chapters?.firstOrNull() else null
                    LaunchedEffect(route,first?.id,first?.setting,profile.guardian) {
                        vm.audio.scene(SoundScene(route=route,chapterId=first?.id,setting=first?.setting.orEmpty(),guardian=Guardian.valueOf(profile.guardian)))
                    }
                    fun navigate(path:String,cue:SoundEvent=if(path=="guardian") SoundEvent.valueOf(profile.guardian) else SoundEvent.NAVIGATE) {
                        if(path!="guardian") vm.skyRequest=null
                        vm.audio.stopPreview()
                        vm.audio.event(cue)
                        if(route=="workshop" && path!=route) vm.gate.close()
                        nav.navigate(path) { launchSingleTop=true; popUpTo("adventure") { saveState=true }; restoreState=true }
                    }
                    LaunchedEffect(vm.authoring.sharedText) {
                        if (vm.authoring.sharedText != null && route != "workshop") navigate("workshop")
                    }
                    LaunchedEffect(nav) {
                        if (vm.authoring.sharedText != null) return@LaunchedEffect
                        if(vm.skyRequest?.first==profile.id) navigate("guardian")
                        else if(vm.journey!=null) navigate("world",SoundEvent.OPEN)
                    }
                    BackHandler(route!="adventure") { vm.gate.close(); navigate("adventure") }
                    RealmBackdrop(when(route) {
                        "workshop" -> if(unlocked) RealmScene.STUDIO else RealmScene.WORKSHOP
                        "guardian", "progress" -> RealmScene.WILD
                        "review" -> RealmScene.SKY
                        "grimoire" -> RealmScene.STUDY
                        "achievements" -> RealmScene.GALLERY
                        "treasures" -> RealmScene.VAULT
                        "journal" -> RealmScene.JOURNAL
                        "world", "settings" -> RealmScene.ATLAS
                        else -> RealmScene.ADVENTURE
                    })
                    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
                        val wide=maxWidth>=900.dp && maxWidth>maxHeight
                        val showSmallSeal=!wide && maxWidth>=600.dp && !prefs.focus
                        Row(Modifier.fillMaxSize()) {
                            if(wide) Surface(Modifier.width(232.dp).fillMaxHeight(),color=Night,contentColor=Parchment) {
                                Box(Modifier.fillMaxSize()) {
                                    RealmBackdrop(RealmScene.MENU)
                                    Column(Modifier.padding(18.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                        LuminaSeal(Modifier.size(80.dp))
                                        Text("LUMINA",style=MaterialTheme.typography.headlineMedium,color=Gold,modifier=Modifier.padding(vertical=10.dp))
                                        Text("IL TUO MONDO DI SCOPERTE",style=MaterialTheme.typography.labelSmall,modifier=Modifier.padding(bottom=18.dp))
                                        destinations.forEach { d -> NavigationDrawerItem(label={ Text(d.title) },selected=route==d.route,onClick={ navigate(d.route) },icon={ CinematicIcon(d.icon,null) },modifier=Modifier.heightIn(min=54.dp),colors=NavigationDrawerItemDefaults.colors(selectedContainerColor=androidx.compose.ui.graphics.Color(0xC13E324D),unselectedContainerColor=androidx.compose.ui.graphics.Color.Transparent,selectedTextColor=Gold,unselectedTextColor=Parchment,selectedIconColor=Gold,unselectedIconColor=Parchment)) }
                                        Text("Il sapere è un mondo\nda esplorare.",style=MaterialTheme.typography.bodyMedium,modifier=Modifier.padding(12.dp))
                                    }
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    if(showSmallSeal) LuminaSeal(Modifier.size(40.dp))
                                    Text(destinations.find { it.route==route }?.title ?: "",modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                                    AudioQuickControl(vm,profile.id,prefs)
                                    AssistChip(onClick={ navigate("treasures",SoundEvent.CRYSTAL) },label={ Text(data.points(profile.id).crystals.crystalCount()) },leadingIcon={ CinematicIcon(Icons.Default.Diamond,null,Modifier.size(18.dp)) })
                                    Box { TextButton(onClick={ profileMenu=true }) { CinematicIcon(Icons.Default.AccountCircle,null); Spacer(Modifier.width(6.dp)); Text(profile.name,Modifier.widthIn(max=144.dp),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis) }
                                        DropdownMenu(profileMenu,{ profileMenu=false }) { data.profiles.forEach { p -> DropdownMenuItem(text={ Text(p.name) },onClick={ profileMenu=false; vm.choose(p.id); navigate("adventure") }) } }
                                    }
                                }
                                if(games.any { it.profileId==profile.id }) TextButton(onClick={ vm.gameOpen.value=true; vm.gate.close() }) { Text("Riprendi multiplayer") }
                                if(route in listOf("adventure","world","review","grimoire","progress")) CatalogSelector(catalog,activeRealm,activeAdventure,
                                    onRealm={ vm.realm.value=it; vm.adventure.value=null },
                                    onAdventure={ id -> vm.adventure.value=id; if(id!=null) vm.realm.value=catalog.first { it.content.id==id }.content.subject })
                                NavHost(nav,startDestination="adventure",modifier=Modifier.weight(1f)) {
                                    composable("adventure") { AdventureScreen(scoped,profile,prefs,vm,false) }
                                    composable("world") { WorldMapScreen(scoped,profile,prefs,vm) }
                                    composable("guardian") { Column { Companion(data,profile,vm,latest=vm.skyRequest?.takeIf { it.first==profile.id }?.second) } }
                                    composable("treasures") { Treasures(data,profile,vm) }
                                    composable("review") { ReviewScreen(scoped,profile,vm) }
                                    composable("grimoire") { GrimoireScreen(scoped,profile) }
                                    composable("achievements") { AchievementScreen(data,profile) }
                                    composable("journal") { JournalScreen(data,profile,vm) }
                                    composable("progress") { ProgressScreen(scoped,profile,vm) }
                                    composable("settings") { SettingsScreen(profile,prefs,vm) }
                                    composable("workshop") { if(unlocked) WorkshopScreen(data,vm,busy) else PinScreen(vm,busy) }
                                }
                                if(!wide) NavigationBar(containerColor=MaterialTheme.colorScheme.surface) {
                                    destinations.filter { it.route in listOf("adventure","guardian","review") }.forEach { d -> NavigationBarItem(selected=route==d.route,onClick={ navigate(d.route) },icon={ CinematicIcon(d.icon,d.title) },label={ Text(d.title) }) }
                                    NavigationBarItem(selected=more,onClick={ more=true },icon={ CinematicIcon(Icons.Default.MoreHoriz,"Altre sezioni") },label={ Text("Altro") })
                                }
                            }
                        }
                    }
                    if(more) ManuscriptDialog(onDismissRequest={ more=false },title={ Text("Esplora Lumina") },text={ Column(Modifier.verticalScroll(rememberScrollState())) { destinations.drop(1).forEach { d -> TextButton(onClick={ more=false; navigate(d.route) },Modifier.fillMaxWidth()) { CinematicIcon(d.icon,null); Spacer(Modifier.width(12.dp)); Text(d.title) } } } },confirmButton={ TextButton(onClick={ more=false }) { Text("Chiudi") } })
                }
            }
            if(error!=null) ManuscriptDialog(onDismissRequest={ vm.error.value=null },title={ Text("Un momento…") },text={ Text(error!!) },confirmButton={ TextButton(onClick={ vm.error.value=null }) { Text("Ho capito") } })
        }
    }
}
}
@Composable fun SetupScreen(vm:LuminaViewModel,busy:Boolean) {
    var pin by remember { mutableStateOf("") }; var confirm by remember { mutableStateOf("") }; var acknowledged by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            LuminaSeal(Modifier.size(56.dp))
            Text("LUMINA",style=MaterialTheme.typography.headlineLarge,color=MaterialTheme.colorScheme.primary)
        }
        SceneHeader("Un mondo da esplorare",art=ArtLibrary.world)
        SectionTitle("Ogni scoperta accende un mondo", "Il sapere è un mondo da esplorare.")
        LuminaCard(Modifier.widthIn(max=600.dp).fillMaxWidth()) {
            Text("Benvenuto, docente",style=MaterialTheme.typography.titleLarge)
            Text("Crea percorsi e avventure didattiche sul tablet. Gli alunni esplorano con un Custode; tu progetti nell’Officina. Tutto funziona offline.")
            Text("Proteggi l’Officina con un PIN di sei cifre. Non esiste un PIN di emergenza: se lo dimentichi, l’Officina resterà bloccata. Azzerare i dati dell’app elimina i dati locali non salvati.")
            PinField("Crea il PIN docente",pin,{ pin=it }); PinField("Conferma il PIN",confirm,{ confirm=it })
            Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(acknowledged,{ acknowledged=it }); Text("Ho compreso e conserverò il PIN in un luogo sicuro.",Modifier.weight(1f)) }
            PrimaryButton("Crea il tuo mondo",{ vm.action { vm.gate.setup(pin,confirm); pin=""; confirm="" } },enabled=acknowledged && pin.length==6 && pin==confirm && !busy)
        }
    }
}
@Composable fun PinField(label:String,value:String,onChange:(String)->Unit) { OutlinedTextField(value,{ onChange(it.filter(Char::isDigit).take(6)) },Modifier.fillMaxWidth(),label={ Text(label) },singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.NumberPassword)) }
@Composable fun PinScreen(vm:LuminaViewModel,busy:Boolean) {
    var pin by remember { mutableStateOf("") }
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    Box(Modifier.fillMaxSize().imePadding().padding(24.dp),contentAlignment=Alignment.Center) { LuminaCard(Modifier.widthIn(max=520.dp).verticalScroll(rememberScrollState())) {
        CinematicIcon(Icons.Default.Lock,null,Modifier.size(40.dp),tint=MaterialTheme.colorScheme.primary)
        SectionTitle("Officina del docente","Uno spazio protetto per costruire nuove avventure.")
        PinField("PIN docente",pin,{ pin=it })
        PrimaryButton("Apri l’Officina",{ val entered=pin; pin=""; focus.clearFocus(); vm.action { require(vm.gate.unlock(entered)) { "PIN non corretto. Riprova con calma." } } },enabled=pin.length==6 && !busy)
        Text("L’accesso si blocca quando esci, dopo 5 minuti di inattività o quando l’app passa in background.",style=MaterialTheme.typography.bodySmall)
    } }
}
@Composable fun ProfileForm(title:String,busy:Boolean,onSave:(String,Guardian,String)->Unit) {
    var name by rememberSaveable { mutableStateOf("") }; var guardian by rememberSaveable { mutableStateOf(Guardian.FENN) }; var guardianName by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) {
        SectionTitle(title,"Scegli un nome o uno pseudonimo. Non occorrono dati personali.")
        OutlinedTextField(name,{ name=it.take(80) },label={ Text("Nome dell’esploratore") },modifier=Modifier.fillMaxWidth())
        Guardian.entries.forEach { g -> FramedCard(onClick={ guardian=g },Modifier.fillMaxWidth()) { Row(Modifier.padding(10.dp),verticalAlignment=Alignment.CenterVertically) { GuardianArt(g,Modifier.width(90.dp).height(126.dp)); Column(Modifier.weight(1f)) { Text("${g.title} · ${g.creature}",style=MaterialTheme.typography.titleMedium); Text(g.motto) }; RadioButton(guardian==g,{ guardian=g }) } } }
        OutlinedTextField(guardianName,{ guardianName=it.take(80) },label={ Text("Nome del Custode (facoltativo)") },modifier=Modifier.fillMaxWidth())
        Text("Ogni Custode offre le stesse opportunità. Potrai personalizzare accessibilità e dimensione del testo dalla sezione Accessibilità.")
        PrimaryButton("Inizia l’avventura",{ onSave(name,guardian,guardianName) },enabled=name.isNotBlank() && !busy)
    }
}
