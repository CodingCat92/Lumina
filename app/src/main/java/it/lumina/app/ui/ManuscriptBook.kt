package it.lumina.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.lumina.app.data.AttemptRow
import it.lumina.domain.*
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class Leaf(
    val chapter: String, val concept: Concept, val state: String, val note: String
)

/** Keep the concept identity across republication, but never mix profiles or courses.
 * A marginal note can quote only a reading the student actually completed. */
private fun leaves(data: AppData, profile: String): List<Leaf> {
    val versions = data.versions.associate { it.id to it.adventureId }
    val seen = mutableMapOf<Pair<String,String>,MutableList<AttemptRow>>()
    for (a in data.attempts) {
        if (a.profileId != profile) continue
        val course = versions[a.versionId] ?: continue
        for (c in LuminaJson.decodeFromString<List<String>>(a.concepts)) {
            seen.getOrPut(course to c) { mutableListOf() }.add(a)
        }
    }
    return buildList {
        for ((version, adventure) in data.catalog(profile)) {
            val readings = adventure.activities().filter { it.type == ActivityType.TEXT }.associateBy { it.id }
            for (chapter in adventure.chapters) for (concept in chapter.concepts) {
                val rows = seen.remove(version.adventureId to concept.id) ?: continue
                val mastery = MemoryEngine.estimate(rows.mapNotNull { a ->
                    a.correct?.let { Evidence(a.activityId,it,a.help,a.at) }
                },adventure.rules)
                val reading = rows.asReversed().firstNotNullOfOrNull { a ->
                    if (a.versionId != version.id) null else readings[a.activityId]
                }
                val note = reading?.body?.trim()?.takeIf { it.isNotBlank() && it != concept.definition.trim() }
                    ?.let { if (it.length <= 420) it else it.take(419).substringBeforeLast(' ') + "…" }
                    ?: if (mastery.validEvidence == 0) "Hai incontrato questo concetto. Puoi tornare alla lettura in «${chapter.title}»."
                    else "Nelle ultime prove valutabili hai risposto correttamente senza aiuti ${mastery.independent.quantity("volta","volte")} su ${mastery.validEvidence}."
                val images=rows.filter { it.versionId==version.id }.mapNotNull { readings[it.activityId] }
                    .flatMap { it.pictures }.filter { it.position==PicturePosition.GRIMOIRE }.distinct()
                add(Leaf(chapter.title,concept.copy(pictures=concept.pictures+images),mastery.state,note))
            }
        }
    }
}

@Composable
internal fun ManuscriptBook(data: AppData, profile: String) {
    val pages = remember(data.versions,data.assignments,data.attempts,profile) { leaves(data,profile) }
    val sound = LocalLuminaAudio.current
    val p = LocalLuminaPreferences.current
    val scale = LocalDensity.current.fontScale
    var query by rememberSaveable(profile) { mutableStateOf("") }
    var anchor by rememberSaveable(profile) { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(0) }
    val visible = remember(pages,query) {
        val q = query.trim()
        pages.filter { it.chapter.contains(q,true) || it.concept.title.contains(q,true) ||
            it.concept.definition.contains(q,true) }
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val count = if (maxWidth >= 740.dp * scale && maxWidth > maxHeight && visible.size > 1) 2 else 1
        val first = anchor.coerceIn(0,visible.lastIndex.coerceAtLeast(0)) / count * count
        val last = minOf(first+count,visible.size)
        val compact = maxWidth < 490.dp * scale
        val illustrated = showStudentArt()
        val minimum = (maxHeight-185.dp).coerceIn(300.dp,630.dp)
        fun turn(step:Int) {
            val next = first + step * count
            if (next !in visible.indices) return
            direction = step
            anchor = next
            sound?.event(SoundEvent.PAGE)
            scope.launch { scroll.scrollTo(0) }
        }
        if (illustrated) {
            CinematicArt(ArtLibrary.setting("Biblioteca arcana"), Modifier.matchParentSize())
            Spacer(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(
                Night.copy(alpha=.54f),Color(0x9a160c03)
            ))))
        }
        val text = if (illustrated) Parchment else MaterialTheme.colorScheme.onSurface
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(if (compact) 9.dp else 18.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(
                query,{ query=it; anchor=0; direction=0 },Modifier.widthIn(max=760.dp).fillMaxWidth().testTag("codex-query"),
                label={ Text("Cerca una conoscenza") },singleLine=true,
                leadingIcon={ CinematicIcon(Icons.Default.Search,null) },
                colors=OutlinedTextFieldDefaults.colors(
                    focusedContainerColor=MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor=MaterialTheme.colorScheme.surface,
                    focusedLabelColor=if (illustrated) Gold else MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor=if (query.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else text
                )
            )
            if (visible.isEmpty()) {
                BoundPage {
                    Text("Il Grimorio della conoscenza",style=MaterialTheme.typography.headlineMedium)
                    Text(if (pages.isEmpty()) "Non ci sono ancora pagine da mostrare. Esplora una tappa per scoprire nuovi concetti."
                        else "Nessuna pagina corrisponde alla ricerca.")
                    if (query.isNotBlank()) OutlinedButton({ query="" }) { Text("Mostra tutte le pagine") }
                }
                return@Column
            }
            val shell = if (!illustrated) Modifier else Modifier.shadow(7.dp,PaperShape)
                .background(Color(0xff492819),PaperShape).border(1.dp,Brass,PaperShape).padding(5.dp)
                .border(1.dp,Brass,PaperShape).padding(5.dp)
            Row(Modifier.widthIn(max=1240.dp).fillMaxWidth().then(shell)
                .height(IntrinsicSize.Min).pointerInput(first,count,visible) {
                    var drag=0f
                    detectHorizontalDragGestures(onDragStart={ drag=0f },onDragEnd={
                        if (abs(drag)>52.dp.toPx()) turn(if (drag<0) 1 else -1)
                    }) { _,dx -> drag+=dx }
                }) {
                for (i in first until last) {
                    val side=if (last-first==1) 0 else if (i==first) -1 else 1
                    val leaf=visible[i]
                    key(first,leaf.concept.id,i) {
                        val flip = remember { Animatable(if (p.animate && direction!=0 &&
                            (side==0 || side == -direction)) direction * 68f else 0f) }
                        LaunchedEffect(p.animate) {
                            if (p.animate) flip.animateTo(0f,tween(450)) else flip.snapTo(0f)
                        }
                        Folio(leaf,i,side,Modifier.weight(1f).heightIn(min=minimum).fillMaxHeight()
                            .graphicsLayer {
                                cameraDistance = 32f * density
                                transformOrigin = TransformOrigin(if (direction>0) 1f else 0f,.5f)
                                rotationY=flip.value
                            })
                    }
                }
            }
            val summary = if (last-first==1) "Pagina ${first+1} di ${visible.size}" else "Pagine ${first+1} – $last di ${visible.size}"
            val counter:@Composable ()->Unit={
                Text(summary,style=MaterialTheme.typography.titleMedium,color=text,
                    modifier=Modifier.semantics { liveRegion=LiveRegionMode.Polite },textAlign=TextAlign.Center)
            }
            if (compact) counter()
            Row(Modifier.widthIn(max=700.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
                verticalAlignment=Alignment.CenterVertically) {
                MetalButton({ turn(-1) },enabled=first>0) { Text("Indietro") }
                if (!compact) counter()
                MetalButton({ turn(1) },enabled=last<visible.size) { Text("Sfoglia") }
            }
            if (query.isNotEmpty()) Text("${visible.size} di ${pages.size.quantity("pagina","pagine")} · Cerca anche per capitolo",
                color=text,textAlign=TextAlign.Center)
        }
    }
}

/** A small copperplate vignette at the head of each sheet. Ink only, so the
 * illustration follows the page when it turns, including in the night palette. */
@Composable
private fun Headpiece(book: Boolean, ink: Color) {
    val outline = remember(book) {
        val path = if (book) buildString {
            append("M13 40Q52 21 100 48Q142 23 187 40V98Q137 86 100 111Q56 86 13 98ZM13 48L4 53V107Q51 95 100 116Q145 95 196 107V53L187 47M100 48V110 M20 46Q60 31 94 52M106 52Q143 31 180 46")
            repeat(8) { i -> append("M22 ${52+i*5}q30 -11 63 5M115 ${57+i*5}q28 -14 61 -5") }
            append("M100 4L104 19L118 23L104 27L100 41L96 27L82 23L96 19Z")
        } else buildString {
            append("M85 95Q93 78 102 66Q103 36 123 26L119 38Q135 15 170 6Q163 30 134 50L148 45Q131 60 105 65L86 95ZM85 95Q113 46 164 10M107 62Q138 40 158 18M105 64Q113 33 132 28")
            repeat(12) { i -> append("M${106+4*i} ${59-4*i}l${3+i/4} ${-11-i%4} M${108+4*i} ${60-4*i}l${19-i} ${-6-i%4}") }
            append("M69 85l-14 8v17q19 9 44 0V93l-14 -8V73H69v12M56 96q17 8 42 0M56 107q15 7 42 0M69 84q7 3 16 0M18 114h127m-101 3h54m12 -6h66M17 107q17 -13 22 -4t-15 -1q8 -11 20 -7m66 7q28 -14 12 -10t12 6q20 -6 28 0")
        }
        PathParser().parsePathString(path).toPath()
    }
    Canvas(Modifier.size(100.dp,60.dp)) {
        scale(size.width/200f,size.height/120f,Offset.Zero) {
            drawPath(outline,ink,style=Stroke(1.9f,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
    }
}

@Composable
private fun Folio(leaf:Leaf, index:Int, side:Int, modifier:Modifier) {
    val p = LocalLuminaPreferences.current
    val illustrated = showStudentArt()
    val ink = if (!illustrated) MaterialTheme.colorScheme.onSurface
        else if (p.dark) Color(0xffffefcf) else Color(0xff352011)
    val rubric = if (!illustrated) ink else if (p.dark) Gold else Color(0xff74391a)
    val seal = if (leaf.state == "Consolidato") Color(0xff1a5646) else Color(0xff852e21)
    var expanded by rememberSaveable(leaf.concept.id) { mutableStateOf(false) }
    Column(modifier.manuscript(side,illuminated=true).padding(if (illustrated) 30.dp else 15.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(leaf.chapter,style=MaterialTheme.typography.labelLarge,color=rubric,textAlign=TextAlign.Center)
        if (illustrated) Headpiece(index%2==1,rubric)
        Text(leaf.concept.title,style=MaterialTheme.typography.headlineMedium,
            fontFamily=if(p.readableFont) Readable else FontFamily.Serif,
            fontWeight=FontWeight.Bold,color=ink,textAlign=TextAlign.Center,
            modifier=Modifier.semantics { heading() })
        if (illustrated) Spacer(Modifier.size(132.dp,1.dp).background(Brush.horizontalGradient(
            listOf(Color.Transparent,rubric,Color.Transparent))))
        if (leaf.concept.definition.isNotBlank()) {
            Text(leaf.concept.definition,style=MaterialTheme.typography.bodyLarge,
                color=ink,lineHeight=28.sp,modifier=Modifier.fillMaxWidth())
        }
        CoursePictures(leaf.concept.pictures)
        TextButton({expanded=!expanded},modifier=Modifier.testTag("codex-note-$index")) {
            Text(if(expanded) "Chiudi la nota" else "Apri la nota a margine",
                color=rubric,textAlign=TextAlign.Center,fontWeight=FontWeight.Bold)
        }
        if(expanded) Text(leaf.note,style=MaterialTheme.typography.bodyMedium,color=ink,
            modifier=Modifier.fillMaxWidth().background(rubric.copy(alpha=.075f)).padding(12.dp))
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            if (illustrated) Canvas(Modifier.size(34.dp).shadow(3.dp,CircleShape).clip(CircleShape)) {
                drawCircle(Brush.radialGradient(listOf(seal,seal.copy(alpha=.92f),Color(0xff41180f))))
                drawCircle(Gold.copy(alpha=.75f),size.width*.4f,style=Stroke(1.dp.toPx()))
                val stamp = Path().apply {
                    moveTo(25f,11f); lineTo(28f,21f); lineTo(36f,25f); lineTo(28f,28f)
                    lineTo(25f,39f); lineTo(22f,28f); lineTo(14f,25f); lineTo(22f,21f); close()
                }
                scale(size.width/50f,size.height/50f, Offset.Zero) { drawPath(stamp,Gold) }
            }
            Text(leaf.state,style=MaterialTheme.typography.titleMedium,color=ink,modifier=Modifier.weight(1f))
            Text("${index+1}",style=MaterialTheme.typography.labelLarge,color=rubric)
        }
    }
}
