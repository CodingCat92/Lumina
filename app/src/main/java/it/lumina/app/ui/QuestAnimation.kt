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
@Composable internal fun Encounter(data:AppData,profile:ProfileRow,s:SessionRow,chapter:Chapter,ids:List<String>,prefs:Preferences) {
    if(prefs.focus || prefs.highContrast || !prefs.economy.encounters || s.reviewKey!=null ||
        chapter.units.lastOrNull()?.id!=s.unitId) return
    val unit=chapter.units.last()
    val quizzes=unit.activities.filter { it.type in AiAuthoring.quizTypes && it.id in ids }.map { it.id }
    if(quizzes.isEmpty() || (!s.done && ids[s.cursor] !in quizzes)) return
    val strikes=data.attempts.filter { it.sessionId==s.id && it.correct==true }.map { it.activityId }.distinct().count { it in quizzes }
    val enemy=(chapter.id.hashCode() and Int.MAX_VALUE)%3
    val title=listOf("Golem del muschio","Serpente delle maree","Fenice di rame")[enemy]
    val v=prefs.vault
    val spell=if(data.points(profile.id).xp+v.stats(prefs.economy).sum()>=Treasury.spellPower[v.spell]) v.spell else 0
    val hit=s.submitted && s.correct==true && !s.done
    val t=remember(s.id,s.cursor,s.submitted) { Animatable(if(hit && prefs.animate) 0f else 1f) }
    val audio=LocalLuminaAudio.current
    LaunchedEffect(hit,s.cursor) { if(hit && prefs.animate) { audio?.event(SoundEvent.BATTLE,2); t.animateTo(1f,tween(1150)) } }
    Row(Modifier.fillMaxWidth().background(Night,RoundedCornerShape(14.dp)).padding(8.dp),verticalAlignment=Alignment.CenterVertically) {
        GuardianArt(Guardian.valueOf(profile.guardian),Modifier.size(74.dp),guardianStage(data,profile))
        Column(Modifier.weight(1f).padding(horizontal=10.dp)) {
            Text("Grande Sfida · $title",style=MaterialTheme.typography.titleMedium,color=Gold)
            Text(if(s.done) "Il passaggio è aperto · $strikes magie" else if(s.correct==false) "Rileggi oppure scopri la soluzione." else Treasury.spells[spell]+" · $strikes/${quizzes.size}",color=Parchment)
            LinearProgressIndicator(progress={ if(s.done) 1f else strikes.toFloat()/quizzes.size },modifier=Modifier.fillMaxWidth(),color=tones[spell%6])
            Canvas(Modifier.fillMaxWidth().height(16.dp)) {
                if(t.value<1f) for(i in 0..15) {
                    val u=t.value-i*.012f
                    val pos=Offset(size.width*u,center.y+sin(u*3.14f*(spell+1))*size.height*.32f)
                    drawCircle(tones[spell%6].copy(alpha=1-i/16f),size.height*.41f,pos)
                }
            }
        }
        Box(Modifier.size(78.dp)) {
            CinematicArt(ArtLibrary.crypt(6+enemy),Modifier.matchParentSize().clip(RoundedCornerShape(12.dp)))
            if(hit || s.done) Magic(Gold,spell,Modifier.matchParentSize())
        }
    }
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

@Composable internal fun KnowledgeTree(concepts:List<Concept>,known:Set<String>,select:(Int)->Unit) {
    val prefs=LocalLuminaPreferences.current
    if(prefs.focus || prefs.highContrast || concepts.isEmpty()) return
    val wave=phase(7800,prefs.effects)
    var scale by remember { mutableFloatStateOf(1f) }
    var move by remember { mutableStateOf(Offset.Zero) }
    fun leaf(i:Int,size:Size):Offset {
        val n=concepts.size
        val a=i*2.39996f
        val radius=sqrt((i+.6f)/n)
        return Offset(size.width*(.5f+.38f*radius*cos(a)),size.height*(.4f+.31f*radius*sin(a)))
    }
    Box(Modifier.fillMaxWidth().height(290.dp).background(Night,RoundedCornerShape(18.dp)).clipToBounds()) {
        Canvas(Modifier.matchParentSize().pointerInput(concepts) {
            detectTransformGestures { _,pan,zoom,_ ->
                scale=(scale*zoom).coerceIn(1f,4f)
                val limit=Offset(size.width*.5f,size.height*.5f)*(scale-1)
                move=Offset((move.x+pan.x).coerceIn(-limit.x,limit.x),(move.y+pan.y).coerceIn(-limit.y,limit.y))
            }
        }.pointerInput(concepts) {
            detectTapGestures { p ->
                val s=Size(size.width.toFloat(),size.height.toFloat())
                val local=(p-s.center-move)/scale+s.center
                val i=concepts.indices.minBy { (leaf(it,s)-local).getDistance() }
                if((leaf(i,s)-local).getDistance()<35.dp.toPx()) select(i)
            }
        }) {
            translate(move.x,move.y) { scale(scale,scale,center) {
                val root=Offset(center.x,size.height*.94f)
                val trunk=Offset(center.x,size.height*.58f)
                drawLine(Brass,root,trunk,14.dp.toPx(),StrokeCap.Round)
                for(i in -4..4) drawLine(Brass,trunk+Offset(0f,size.height*.23f),root+Offset(i*19.dp.toPx(),sin(i*1f)*14),4.dp.toPx(),StrokeCap.Round)
                concepts.indices.forEach { i ->
                    val p=leaf(i,size)
                    drawPath(Path().apply { moveTo(trunk.x,trunk.y);quadraticBezierTo(trunk.x,p.y,p.x,p.y) },Brass,style=Stroke(2.dp.toPx()))
                }
                concepts.forEachIndexed { i,c ->
                    val p=leaf(i,size)+Offset(4*sin(i+6.283f*wave.value),0f)
                    if(c.id in known) {
                        drawCircle(Gold.copy(alpha=.26f),15.dp.toPx(),p)
                        drawCircle(Gold,8.dp.toPx(),p)
                    } else rotate(i*127f+wave.value*14,p) { drawOval(Color(0xff6ed0aa),p-Offset(10.dp.toPx(),5.dp.toPx()),Size(20.dp.toPx(),10.dp.toPx())) }
                }
            } }
        }
    }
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
