package it.lumina.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import it.lumina.app.R
import it.lumina.domain.SoundEvent
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable internal fun KnowledgeExpedition(data:AppData,profileId:String,review:(String,String)->Unit) {
    // Drop the whole previous projection immediately on an assignment or profile change.
    key(profileId,data.assignments) {
        val projection by produceState<KnowledgeIndex?>(null,data) {
            do {
                val now=System.currentTimeMillis()
                value=withContext(Dispatchers.Default) { knowledgeIndex(data,profileId,now) }
                val next=data.reviews.filter { it.profileId==profileId && it.due>now }.minOfOrNull { it.due } ?: break
                delay((next-System.currentTimeMillis()).coerceAtLeast(1L))
            } while(true)
        }
        val index=projection
        if(index==null) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center) { CircularProgressIndicator() }
        else Expedition(index,data.points(profileId).xp) { review(it.version,it.unit) }
    }
}

@Composable private fun Expedition(index:KnowledgeIndex,totalXp:Int,review:(ReviewLink)->Unit) {
    val prefs=LocalLuminaPreferences.current
    val illustrated=!prefs.focus && !prefs.highContrast
    val sound=LocalLuminaAudio.current
    var selection by rememberSaveable { mutableStateOf(index.root.key) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var listOnly by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val selected=index.byKey[selection] ?: index.root
    val parent=index.parent(selected)
    val mapVisible=illustrated && !listOnly
    fun select(next:Branch) {
        sound?.event(SoundEvent.PAGE)
        page=if(selected in next.children) next.children.indexOf(selected)/GEMS_PER_PAGE else 0
        selection=next.key
        refresh++
    }
    fun overview() {
        select(index.root)
        page=0
    }
    BackHandler(parent!=null || listOnly) {
        when {
            listOnly -> listOnly=false
            parent!=null -> select(parent)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().testTag("knowledge-tree").padding(14.dp)) {
        val wide=maxWidth>=760.dp && maxWidth>maxHeight
        val panelWidth=(maxWidth*.32f).coerceIn(314.dp,416.dp)
        val sceneHeight=minOf(maxWidth/1.44f,maxHeight*.49f)
        val scene:@Composable (Modifier)->Unit={ modifier ->
            KnowledgeScene(index,selected,page,refresh,modifier,{ page=it; refresh++ },::select,::overview)
        }
        val details:@Composable (Modifier)->Unit={ modifier ->
            FramedCard(modifier) {
                val siblings=parent?.children.orEmpty()
                val position=siblings.indexOf(selected)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=10.dp,vertical=4.dp),
                    horizontalArrangement=Arrangement.spacedBy(4.dp,Alignment.End),verticalAlignment=Alignment.CenterVertically) {
                    if(parent!=null) TextButton({ select(parent) }) { Text("Indietro") }
                    if(siblings.size>1) {
                        StepButton("‹","Ramo precedente",position>0) { select(siblings[position-1]) }
                        StepButton("›","Ramo successivo",position<siblings.lastIndex) { select(siblings[position+1]) }
                    }
                    if(illustrated) TextButton({ listOnly=!listOnly }) { Text(if(mapVisible) "Elenco" else "Albero") }
                }
                HorizontalDivider()
                key(selected.key,refresh,mapVisible) {
                    BranchDetails(index,selected,totalXp,mapVisible,::select,review)
                }
            }
        }
        when {
            !mapVisible -> details(Modifier.fillMaxSize())
            wide -> Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
                scene(Modifier.weight(1f).fillMaxHeight())
                details(Modifier.width(panelWidth).fillMaxHeight())
            }
            else -> Column(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                scene(Modifier.fillMaxWidth().height(sceneHeight))
                details(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable private fun StepButton(glyph:String,label:String,active:Boolean,click:()->Unit) {
    IconButton(onClick=click,enabled=active,modifier=Modifier.semantics { contentDescription=label }) {
        Text(glyph,style=MaterialTheme.typography.headlineMedium)
    }
}

private fun date(ms:Long):String=Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm"))

private fun Branch.caption()=when {
    locked -> "Bloccata"
    kind==BranchKind.UNIT -> when {
        stats.finished>0 -> "Completata"
        stats.last!=null -> "In corso"
        else -> "Disponibile"
    }
    mastery!=null -> mastery.state
    kind==BranchKind.CRYSTAL -> stats.last?.let(::date).orEmpty()
    kind==BranchKind.AWARDS -> children.size.quantity("traguardo", "traguardi")
    else -> "${stats.finished} / ${stats.units.quantity("tappa", "tappe")}"
}

@Composable private fun BranchDetails(index:KnowledgeIndex,item:Branch,totalXp:Int,mapVisible:Boolean,
                                     select:(Branch)->Unit,review:(ReviewLink)->Unit) {
    val stats=item.stats
    val root=item.kind==BranchKind.ROOT
    val latest=index.latest
    LazyColumn(Modifier.fillMaxWidth(),contentPadding=PaddingValues(17.dp),
        verticalArrangement=Arrangement.spacedBy(11.dp)) {
        item {
            Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
                val trail=index.lineage(item).drop(1).dropLast(1)
                Text(if(root) "$totalXp XP del Custode" else (trail.map { it.title }+item.kind.label).joinToString("  /  "),
                    style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
                Text(item.title,style=MaterialTheme.typography.headlineMedium,
                    modifier=Modifier.semantics { heading() }.testTag("branch-title"))
                if(item.definition.isNotBlank()) Text(item.definition)
                if(!root) Text("${item.bloom.title} · ${item.caption()}",style=MaterialTheme.typography.titleMedium)
                if(item.kind==BranchKind.UNIT && item.locked) Text("Completa la tappa precedente per continuare.")
                if(root) {
                    if(stats.units==0) Text("Ogni avventura assegnata dal docente farà crescere un ramo.")
                    else {
                        Text("${stats.finished.completedOf(stats.units)} · ${(100.0*stats.finished/stats.units).roundToInt()}%")
                        Text("${index.discoveries.size.quantity("concetto scoperto", "concetti scoperti")} · ${index.discoveries.count { it.bloom==Bloom.FRUIT }.quantity("frutto dorato", "frutti dorati")}")
                    }
                }
                if(stats.units>0 && item.kind!=BranchKind.UNIT)
                    LinearProgressIndicator(progress={ stats.finished.toFloat()/stats.units },modifier=Modifier.fillMaxWidth())
                item.mastery?.let { m ->
                    if(m.score==null) Text("Attendiamo le prime prove valutabili per stimare la padronanza.")
                    else {
                        Text("Padronanza stimata · ${(100*m.score!!).roundToInt()}%")
                        LinearProgressIndicator(progress={ m.score!!.toFloat() },modifier=Modifier.fillMaxWidth())
                        Text("${m.validEvidence.quantity("prova considerata", "prove considerate")} · ${m.independent.quantity("successo autonomo", "successi autonomi")}",style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        if(root && latest!=null) item {
            OutlinedButton(onClick={ select(latest) },modifier=Modifier.fillMaxWidth()) { Text("Ultima scoperta") }
        }
        if(!root && !mapVisible) item {
            OutlinedButton(onClick={ select(index.root) },modifier=Modifier.fillMaxWidth()) { Text("Vista completa") }
        }
        item.review?.let { link -> item {
            PrimaryButton("Ripassa la tappa",{ review(link) },Modifier.fillMaxWidth())
        } }
        if(item.children.isNotEmpty()) item {
            Text(when(item.kind) {
                BranchKind.ROOT -> "I tuoi rami"
                BranchKind.REALM -> "Avventure"
                BranchKind.JOURNEY -> "Capitoli"
                BranchKind.CHAPTER -> "Tappe"
                BranchKind.UNIT -> "Concetti incontrati"
                else -> "Cristalli ottenuti"
            },style=MaterialTheme.typography.titleLarge)
        }
        items(item.children,key={ it.key }) { child ->
            BranchRow(child,child.caption(),mapVisible) { select(child) }
        }
        if(!item.award && (stats.last!=null || stats.units>0)) item {
            Column(verticalArrangement=Arrangement.spacedBy(7.dp)) {
                HorizontalDivider()
                Text(if(item.mastery!=null) "Il concetto nell’avventura" else "Il tuo cammino",style=MaterialTheme.typography.titleLarge)
                Text("${stats.correct.quantity("risposta corretta", "risposte corrette")} su ${stats.answered.quantity("tentativo valutabile", "tentativi valutabili")}")
                Text(stats.autonomous.quantity("risposta autonoma corretta", "risposte autonome corrette"))
                Text("${stats.helped.quantity("prova con aiuti", "prove con aiuti")} · livello massimo ${stats.maxHelp}")
                Text(when(item.kind) {
                    BranchKind.CONCEPT -> "${stats.xp} XP dalle prove associate e dai ripassi"
                    BranchKind.CHAPTER, BranchKind.UNIT -> "${stats.xp} XP dalle prove e dai completamenti"
                    else -> "${stats.xp} XP nel percorso"
                })
                stats.last?.let { Text("Ultimo progresso · ${date(it)}") }
                stats.next?.let { Text(if(it<=System.currentTimeMillis()) "Ripasso in programma" else "Prossimo ripasso · ${date(it)}") }
                Text("La padronanza è una stima basata sulle prove recenti.",style=MaterialTheme.typography.bodyMedium)
            }
        }
        if(root && !mapVisible && index.discoveries.isNotEmpty()) {
            item { Text("Tutti i concetti scoperti",style=MaterialTheme.typography.titleLarge) }
            items(index.discoveries,key={ "concept-${it.key}" }) { concept ->
                BranchRow(concept,concept.caption(),false) { select(concept) }
            }
        }
        if(root && mapVisible) item {
            Text("Tocca un simbolo per esplorare il ramo. Trascina per spostarti e allarga due dita per avvicinarti.")
            Text("Le foglie segnano le scoperte. Quando un concetto si consolida, nasce un frutto dorato.")
        }
    }
}

@Composable private fun BranchRow(item:Branch,caption:String,showArt:Boolean,select:()->Unit) {
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.54f))
        .clickable(onClick=select).padding(10.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        if(showArt) BranchGem(item.bloom,Modifier.size(42.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title,style=MaterialTheme.typography.titleMedium)
            Text(caption,style=MaterialTheme.typography.bodyMedium)
        }
        Text("›",style=MaterialTheme.typography.titleLarge)
    }
}

@Composable internal fun BranchGem(bloom:Bloom,modifier:Modifier) {
    CinematicArt(ArtRegion(R.drawable.tree_gems,3,2,bloom.ordinal),
        modifier.clip(CircleShape).background(Night).border(1.dp,Brass,CircleShape).padding(3.dp),
        placeholder=Color.Transparent)
}
