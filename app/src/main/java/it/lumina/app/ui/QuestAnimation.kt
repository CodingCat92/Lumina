package it.lumina.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.app.data.ProfileRow
import it.lumina.domain.*
import kotlin.math.*
import kotlinx.coroutines.delay

import androidx.compose.ui.graphics.drawscope.Stroke
import it.lumina.app.data.SessionRow

@Composable internal fun Prologue(done:()->Unit) {
    val progress=remember { Animatable(0f) }
    val audio=LocalLuminaAudio.current
    LaunchedEffect(Unit) {
        audio?.event(SoundEvent.OPEN)
        progress.animateTo(1f,tween(12000,easing=LinearEasing))
        done()
    }
    Dialog(onDismissRequest=done,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Box(Modifier.fillMaxSize().background(Night),contentAlignment=Alignment.Center) {
            CinematicArt(ArtLibrary.world,Modifier.matchParentSize().graphicsLayer {
                alpha=((progress.value-.12f)*2.1f).coerceIn(0f,.65f)
                scaleX=1.36f-.36f*progress.value;scaleY=scaleX
            })
            Ambient(8,Modifier.matchParentSize())
            Magic(Gold,3,Modifier.matchParentSize())
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                CinematicArt(ArtLibrary.emblem,Modifier.size(132.dp).graphicsLayer {
                    alpha=(progress.value*4).coerceAtMost(1f);scaleX=.25f+.75f*alpha;scaleY=scaleX
                }.clip(RoundedCornerShape(66.dp)))
                Row(Modifier.fillMaxWidth(.65f).heightIn(max=140.dp)) {
                    Guardian.entries.forEach { g ->
                        GuardianArt(g,Modifier.weight(1f).aspectRatio(.64f).graphicsLayer {
                            alpha=((progress.value-.26f-.055f*g.ordinal)*7).coerceIn(0f,1f)
                        })
                    }
                }
                Column(Modifier.graphicsLayer { alpha=((progress.value-.52f)*5).coerceIn(0f,1f) }
                    .background(Night.copy(alpha=.78f),RoundedCornerShape(16.dp)).padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Text("LUMINA",style=MaterialTheme.typography.displaySmall,color=Gold)
                    Text("Il sapere è un mondo da esplorare.",color=Parchment)
                }
            }
            Button(done,Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(20.dp)) { Text("Salta") }
        }
    }
}

/** The encounter is a visual account of answered questions. It never writes to the gradebook. */
@Composable internal fun Encounter(data:AppData,profile:ProfileRow,s:SessionRow,chapter:Chapter,ids:List<String>,prefs:Preferences,label:String?=null) {
    val unit=chapter.units.lastOrNull()
    val quizzes=remember(unit,ids) {
        unit?.activities.orEmpty().filter { it.type in AiAuthoring.quizTypes && it.id in ids }.map { it.id }.toSet()
    }
    if(prefs.focus || prefs.highContrast || !prefs.economy.encounters || s.reviewKey!=null ||
        unit?.id!=s.unitId || quizzes.isEmpty() || (!s.done && ids[s.cursor] !in quizzes)) {
        if(label!=null) ChapterScene(chapter,label,chapter.title)
        return
    }
    val strikes=data.attempts.filter { it.sessionId==s.id && it.correct==true }.map { it.activityId }.distinct().count { it in quizzes }
    val enemy=(chapter.id.hashCode() and Int.MAX_VALUE)%3
    val title=listOf("Golem del muschio","Serpente delle maree","Fenice di rame")[enemy]
    val v=prefs.vault
    val spell=if(data.points(profile.id).xp+v.stats(prefs.economy).sum()>=Treasury.spellPower[v.spell]) v.spell else 0
    val hit=s.submitted && s.correct==true && !s.done
    val audio=LocalLuminaAudio.current
    LaunchedEffect(hit,s.cursor) { if(hit && prefs.animate) audio?.event(SoundEvent.BATTLE,2) }
    val message=when {
        s.done -> "Il passaggio è aperto · $strikes magie"
        s.correct==false -> "Rileggi oppure scopri la soluzione."
        else -> Treasury.spells[spell]+" · $strikes/${quizzes.size}"
    }
    ChallengeScene(chapter,label,"Grande Sfida · $title",message,
        if(s.done) 1f else strikes.toFloat()/quizzes.size,enemy,spell,hit,s.done,
        ArtLibrary.guardian(Guardian.valueOf(profile.guardian),guardianStage(data,profile)))
}

@Composable internal fun PageEntrance(key:Any,content:@Composable ()->Unit) {
    val motion=LocalLuminaPreferences.current.animate
    val show=remember(key) { Animatable(if(motion) 0f else 1f) }
    LaunchedEffect(key,motion) { if(motion) show.animateTo(1f,tween(420)) else show.snapTo(1f) }
    Box(Modifier.graphicsLayer {
        alpha=.65f+show.value*.35f
        transformOrigin=TransformOrigin(0f,.5f);rotationY=(1-show.value)*-26
        cameraDistance=16*density
    }) { content() }
}

internal data class Journey(val from:String,val to:String,val who:Guardian,val stage:Int)

/** Map coordinates come from the laid-out rows, including variable-height headings. */
@Composable internal fun Travel(state:LazyListState,catalog:List<CatalogEntry>,trip:Journey,prefs:Preferences) {
    val keys=remember(catalog) {
        buildList {
            add("opening")
            for(entry in catalog) {
                val id=entry.version.id
                add(id)
                for(c in entry.content.chapters) {
                    add("map-$id-${c.id}")
                    c.units.forEach { add("node-$id-${it.id}") }
                }
            }
        }
    }
    val start=keys.indexOf(trip.from);val end=keys.indexOf(trip.to)
    if(start<0 || end<0) return
    val t=remember(trip) { Animatable(0f) }
    var running by remember(trip) { mutableStateOf(false) }
    LaunchedEffect(trip) {
        if(!prefs.animate || start==end) {
            state.scrollToItem(end)
            return@LaunchedEffect
        }
        try {
            state.scrollToItem(start)
            running=true
            t.animateTo(1f,tween(2200,easing=FastOutSlowInEasing))
            if(state.layoutInfo.visibleItemsInfo.none { it.index==end && it.offset+it.size<state.layoutInfo.viewportEndOffset })
                state.animateScrollToItem(end)
        } finally { running=false }
    }
    if(!running) return
    val left=catalog.flatMap { it.content.units().mapIndexed { i,u -> "node-${it.version.id}-${u.id}" to (i%2==0) } }.toMap()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact=maxWidth-48.dp<520.dp
        val path=remember { Path() }
        val meter=remember { PathMeasure() }
        Box(Modifier.size(76.dp).graphicsLayer {
            val rows=state.layoutInfo.visibleItemsInfo
            val a=rows.find { it.index==start }
            val b=rows.find { it.index==end }
            val width=state.layoutInfo.viewportSize.width-48.dp.toPx()
            val k=t.value
            val mid=width*.5f
            val x=if(compact) mid else if(left[trip.from]==true) width*.25f else width*.75f
            val y1=a?.offset?.toFloat() ?: -160.dp.toPx()
            val h=a?.size?.toFloat() ?: 180.dp.toPx()
            val y2=b?.offset?.toFloat() ?: maxOf(y1+h,state.layoutInfo.viewportEndOffset.toFloat())
            val node=52.dp.toPx()
            // Mirror the two cubic segments drawn by WorldMapNode. Cross chapter headings at centre.
            path.reset()
            path.moveTo(x,y1+node)
            path.cubicTo(x,y1+h*.8f,mid,y1+h*.8f,mid,y1+h)
            path.lineTo(mid,y2)
            path.cubicTo(mid,y2+node*.4f,width-x,y2+node*.6f,width-x,y2+node)
            meter.setPath(path,false)
            val point=meter.getPosition(k*meter.length)
            translationX=24.dp.toPx()+point.x-size.width/2
            val hop=when(trip.who) {
                Guardian.DRAKO,Guardian.NYX -> 54*sin(k*PI.toFloat())
                Guardian.NAMI -> 22*sin(k*PI.toFloat()*4)
                else -> abs(18*sin(k*PI.toFloat()*5))
            }
            translationY=24.dp.toPx()+point.y-size.height/2-hop.dp.toPx()
            alpha=if(a==null && b==null) 0f else 1f
        },contentAlignment=Alignment.Center) {
            GuardianArt(trip.who,Modifier.size(56.dp),trip.stage)
            Magic(Gold,2,Modifier.matchParentSize())
        }
    }
}
