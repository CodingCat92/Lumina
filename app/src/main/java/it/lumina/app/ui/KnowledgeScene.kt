package it.lumina.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import it.lumina.app.R
import kotlin.math.*

internal const val GEMS_PER_PAGE=4
private const val MAX_ZOOM=3.8f
private val origin=Offset(.5f,.5f)
private data class Lens(val focus:Offset=origin,val scale:Float=1f)

/** World coordinates and camera focus are normalized to the whole painting. The
 * overlay is projected through the same lens but keeps text and touch targets at 1:1. */
private class Grove(val view:Size) {
    val width=max(view.width,view.height*1.5f)
    val height=width/1.5f
    private val center=Offset(view.width*.5f,view.height*.5f)
    private fun world(p:Offset)=Offset(p.x/width,p.y/height)
    fun project(p:Offset,c:Lens,depth:Float=1f):Offset {
        val delta=p-origin-(c.focus-origin)*depth
        return center+Offset(width*delta.x,height*delta.y)*c.scale
    }
    fun lens(position:Offset,zoom:Float):Lens {
        val margin=world(center)/zoom
        val x=margin.x.coerceAtMost(.5f)
        val y=margin.y.coerceAtMost(.5f)
        return Lens(Offset(position.x.coerceIn(x,1f-x),position.y.coerceIn(y,1f-y)),zoom)
    }
    fun pinch(c:Lens,at:Offset,pan:Offset,zoom:Float):Lens {
        val scale=(c.scale*zoom).coerceIn(1f,MAX_ZOOM)
        return lens(c.focus+world(at-center)*(1f/c.scale-1f/scale)-world(pan)/scale,scale)
    }
    fun anchor(c:Lens,i:Int):Offset {
        val p=when(i%GEMS_PER_PAGE) {
            0 -> Offset(.26f,.29f)
            1 -> Offset(.73f,.23f)
            2 -> Offset(.34f,.60f)
            else -> Offset(.72f,.55f)
        }
        return c.focus+world(Offset(view.width*(p.x-.5f),view.height*(p.y-.5f)))/c.scale
    }
    // A branch takes up the previous marker's part of the world as we fly in.
    fun frame(path:List<Branch>):Lens {
        var c=Lens()
        path.zipWithNext().forEachIndexed { depth,(parent,child) ->
            val focus=anchor(c,parent.children.indexOf(child))
            c=lens(focus,1.42f+.34f*depth)
        }
        return c
    }
}

@Composable internal fun KnowledgeScene(
    index:KnowledgeIndex,selected:Branch,page:Int,refresh:Int,modifier:Modifier,
    setPage:(Int)->Unit,select:(Branch)->Unit,overview:()->Unit
) {
    val prefs=LocalLuminaPreferences.current
    val moving=prefs.animate && !prefs.theatre.economyMode
    val shape=RoundedCornerShape(18.dp)
    BoxWithConstraints(modifier.clip(shape).background(Night).border(1.dp,Brass,shape).testTag("tree-scene"),
        contentAlignment=Alignment.Center) {
        val density=LocalDensity.current
        val world=remember(constraints) { Grove(Size(constraints.maxWidth.toFloat(),constraints.maxHeight.toFloat())) }
        val destination=remember(world,index,selected) { world.frame(index.lineage(selected)) }
        val camera=remember(world) { mutableStateOf(destination) }
        val travel=remember { mutableFloatStateOf(1f) }
        var manual by remember { mutableIntStateOf(0) }
        LaunchedEffect(world,selected.key,refresh,moving) {
            val start=camera.value
            val epoch=manual
            if(!moving) {
                camera.value=destination
                travel.floatValue=1f
            } else animate(0f,1f,animationSpec=tween(1120,easing=FastOutSlowInEasing)) { progress,_ ->
                travel.floatValue=progress
                if(epoch==manual) {
                    val t=min(1f,progress*1.25f)
                    camera.value=world.lens(start.focus+(destination.focus-start.focus)*t,
                        start.scale+(destination.scale-start.scale)*t)
                }
            }
        }

        val pages=max(1,(selected.children.size+GEMS_PER_PAGE-1)/GEMS_PER_PAGE)
        val current=page.coerceIn(0,pages-1)
        val children=selected.children.drop(current*GEMS_PER_PAGE).take(GEMS_PER_PAGE)
        val motion=phase(26000,prefs.effects)
        val res=LocalContext.current.resources
        val foliage by produceState<List<ImageBitmap>>(emptyList(),res) {
            value=withContext(Dispatchers.IO) {
                (0..3).map { ArtBitmaps.load(res,ArtRegion(R.drawable.sprigs,2,2,it),120).asImageBitmap() }
            }
        }
        val wideLabels=maxWidth>=448.dp && maxHeight>=320.dp && density.fontScale<1.38f
        val backdropSize=with(density) { Modifier.requiredSize(world.width.toDp(),world.height.toDp()) }
        CinematicArt(ArtRegion(R.drawable.tree_world),backdropSize.graphicsLayer {
            val c=camera.value
            scaleX=c.scale; scaleY=c.scale
            translationX=(.5f-c.focus.x)*size.width*c.scale
            translationY=(.5f-c.focus.y)*size.height*c.scale
        })
        Canvas(Modifier.matchParentSize().pointerInput(world,destination) {
            detectTransformGestures { at,pan,zoom,_ ->
                manual++
                camera.value=world.pinch(camera.value,at,pan,zoom)
            }
        }) {
            val c=camera.value
            if(foliage.isNotEmpty()) {
                children.forEachIndexed { i,node ->
                    val centerPoint=world.project(world.anchor(destination,i),c)
                    val pin=centerPoint-Offset(0f,if(wideLabels) 16.dp.toPx() else 0f)
                    growTwig(pin,node.bloom,i,travel.floatValue,foliage,c.scale/destination.scale)
                }
                if(children.isEmpty() && selected.kind!=BranchKind.ROOT) {
                    growTwig(world.project(destination.focus,c),selected.bloom,1,travel.floatValue,foliage,1.45f)
                }
            }
            if(moving) currentOfLight(world,c,travel.floatValue)
            if(prefs.effects) glade(world,c,motion.value,prefs.theatre.quality)
        }

        // Maps remain legible on a narrow tablet or with very large text. Every
        // location is also reachable through the complete, scrollable chapter index.
        val maxLabel=minOf(160.dp,maxWidth*.33f)
        children.forEachIndexed { i,child ->
            val anchor=world.anchor(destination,i)
            key(child.key) {
                val slot=Modifier.graphicsLayer {
                    val projected=world.project(anchor,camera.value)
                    translationX=projected.x-world.view.width/2
                    translationY=projected.y-world.view.height/2
                    val p=((travel.floatValue-.47f-.055f*i)*3f).coerceIn(0f,1f)
                    alpha=p
                    scaleX=.56f+.44f*p
                    scaleY=scaleX
                }
                Column(slot.testTag("tree-node-$i").semantics(mergeDescendants=true) {
                    contentDescription="${child.kind.label} · ${child.title} · ${child.bloom.title}"
                }.clickable(role=Role.Button) { select(child) },horizontalAlignment=Alignment.CenterHorizontally) {
                    val gem=if(wideLabels) 55.dp else 48.dp
                    BranchGem(child.bloom,Modifier.size(gem).drawBehind {
                        val duration=motion.value*PI.toFloat()*2
                        val radius=size.width*(.90f+.13f*sin(duration*3+i))
                        val hue=if(child.award) Color(0xff90ebff) else Gold
                        drawCircle(Brush.radialGradient(listOf(hue.copy(alpha=.74f),Color.Transparent),center,radius),radius)
                    })
                    if(wideLabels) Text(child.title,color=Parchment,style=MaterialTheme.typography.labelLarge,
                        modifier=Modifier.padding(top=3.dp).widthIn(max=maxLabel)
                            .background(Night.copy(alpha=.94f),RoundedCornerShape(9.dp))
                            .border(1.dp,Brass.copy(alpha=.82f),RoundedCornerShape(9.dp))
                            .padding(horizontal=10.dp,vertical=5.dp),maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
        if(children.isEmpty() && selected.kind!=BranchKind.ROOT) {
            BranchGem(selected.bloom,Modifier.size(88.dp).graphicsLayer {
                val projected=world.project(destination.focus,camera.value)
                translationX=projected.x-world.view.width/2
                translationY=projected.y-world.view.height/2
                alpha=travel.floatValue
                scaleX=.68f+alpha*.32f
                scaleY=scaleX
            })
        }
        val controls=Modifier.align(Alignment.BottomCenter).fillMaxWidth()
        Box(controls.height(92.dp).background(Brush.verticalGradient(listOf(Color.Transparent,Night.copy(alpha=.92f)))))
        Row(controls.horizontalScroll(rememberScrollState()).padding(8.dp),
            horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically) {
            fun zoom(step:Float) {
                manual++
                val c=camera.value
                camera.value=world.lens(c.focus,(c.scale+step).coerceIn(1f,MAX_ZOOM))
            }
            val smaller by remember(camera) { derivedStateOf { camera.value.scale>1f } }
            val larger by remember(camera) { derivedStateOf { camera.value.scale<MAX_ZOOM } }
            LensControl("−","Allontana",smaller) { zoom(-.40f) }
            LensControl("+","Avvicina",larger) { zoom(.40f) }
            OutlinedButton(onClick=overview,colors=ButtonDefaults.outlinedButtonColors(
                containerColor=Night.copy(alpha=.84f),contentColor=Parchment),border=BorderStroke(1.dp,Brass)) {
                Text("Vista completa")
            }
            if(pages>1) {
                LensControl("‹","Gruppo precedente",current>0) { setPage(current-1) }
                Text("${current+1} / $pages",color=Parchment)
                LensControl("›","Gruppo successivo",current+1<pages) { setPage(current+1) }
            }
        }
    }
}

@Composable private fun LensControl(glyph:String,label:String,active:Boolean,click:()->Unit) {
    IconButton(onClick=click,enabled=active,modifier=Modifier.size(48.dp)
        .background(Night.copy(alpha=.82f),CircleShape).border(1.dp,Brass,CircleShape)
        .semantics { contentDescription=label }) {
        Text(glyph,style=MaterialTheme.typography.headlineMedium,color=if(active) Gold else Parchment.copy(alpha=.55f))
    }
}

/** A travelling glint along the real winding roots and trunk, fading at rest. */
private fun DrawScope.currentOfLight(world:Grove,c:Lens,t:Float) {
    if(t<=0f || t>=1f) return
    val a=world.project(Offset(.46f,.81f),c)
    val b=world.project(Offset(.54f,.42f),c)
    val end=world.project(c.focus,c)
    val path=Path().apply {
        moveTo(a.x,a.y)
        cubicTo(a.x-size.width*.09f,a.y-heightPart(.12f),b.x+size.width*.04f,b.y+heightPart(.16f),b.x,b.y)
        quadraticBezierTo(end.x,b.y,end.x,end.y)
    }
    val measure=PathMeasure().apply { setPath(path,false) }
    val stream=Path()
    measure.getSegment(max(0f,t-.48f)*measure.length,t*measure.length,stream,true)
    val opacity=sin(t*PI.toFloat()).coerceIn(0f,1f)
    for(i in 1..5) drawPath(stream,Gold.copy(alpha=opacity*.35f/i),style=Stroke(i*2.dp.toPx(),cap=StrokeCap.Round))
    val head=measure.getPosition(t*measure.length)
    if(head.isSpecified) glint(head,32.dp.toPx(),Gold,opacity)
}

private fun DrawScope.heightPart(fraction:Float)=size.height*fraction

private fun DrawScope.glint(point:Offset,r:Float,tone:Color,intensity:Float) {
    val light=tone.copy(alpha=intensity.coerceIn(0f,1f))
    drawCircle(Brush.radialGradient(listOf(light,Color.Transparent),point,r),r,point,blendMode=BlendMode.Plus)
    drawCircle(Color.White.copy(alpha=light.alpha),r*.10f,point)
}

/** Sunlight, crystal reflections and three planes of drifting pollen have
 * different parallax distances. The artwork itself is never bent or morphed. */
private fun DrawScope.glade(world:Grove,c:Lens,t:Float,quality:Int) {
    val angle=t*PI.toFloat()*2
    val sun=world.project(Offset(.027f,.098f),c,.86f)
    glint(sun,size.width*.26f,Color(0xFFFFDA91),.22f+.08f*cos(angle*4))
    glint(world.project(Offset(.405f,.552f),c),36.dp.toPx(),Gold,.41f+.30f*sin(angle*5))
    glint(world.project(Offset(.66f,.66f),c),27.dp.toPx(),Color(0xffb6efff),.41f+.30f*cos(angle*7))
    repeat(quality*15) { i ->
        val plane=i%3
        val y=(i*.3820f+t*(1+plane))%1f
        val x=(i*.7549f+.5f)%1f+.027f*sin(2*angle+i)
        val p=world.project(Offset(x,y),c,.83f+.21f*plane)
        if(p.x in 0f..size.width && p.y in 0f..size.height) {
            val intensity=(.56f+.34f*cos(i+angle*7))*sin(y*PI.toFloat())
            glint(p,(3+3*plane).dp.toPx(),if(i%6==0) Color(0xFF92E6FF) else Gold,intensity)
        }
    }
}

/** A small live shoot for each explored branch. Its leaf, blossom or fruit follows
 * the learner's evidence. The stem is drawn progressively in world space. */
private fun DrawScope.growTwig(
    pin:Offset, bloom:Bloom, index:Int, progress:Float, foliage:List<ImageBitmap>, zoom:Float
) {
    val stage=when(bloom) {
        Bloom.SPROUT -> 0
        Bloom.LEAF -> 1
        Bloom.FLOWER -> 2
        Bloom.FRUIT -> 3
        else -> return
    }
    val growth=((progress-.30f-.04f*index)*2f).coerceIn(0f,1f)
    if(growth==0f) return
    val side=if(index%2==0) -1f else 1f
    val span=min(76.dp.toPx(),size.minDimension*.18f)*zoom.coerceIn(.75f,1.6f)
    val tip=pin+Offset(span*side*(.42f+.10f*stage),-span*.16f)
    val stem=Path().apply {
        moveTo(pin.x,pin.y)
        cubicTo(pin.x+span*.43f*side,pin.y+span*.44f,tip.x-side*span*.08f,tip.y+span*.09f,tip.x,tip.y)
    }
    val visible=if(growth==1f) stem else Path().also { segment ->
        val measure=PathMeasure().apply { setPath(stem,false) }
        measure.getSegment(0f,measure.length*growth,segment,true)
    }
    drawPath(visible,Color(0xFF482816),style=Stroke(5.dp.toPx(),cap=StrokeCap.Round))
    drawPath(visible,Brush.linearGradient(listOf(Brass,Gold,Color(0xffafac63)),pin,tip),
        style=Stroke(2.dp.toPx(),cap=StrokeCap.Round))
    val reveal=((progress-.68f-index*.04f)*5f).coerceIn(0f,1f)
    if(reveal<=0f) return
    val d=(span*(.75f+stage*.08f)).roundToInt().coerceAtLeast(1)
    val baseFraction=when(stage) { 0,2 -> .32f; else -> .25f }
    scale(side,1f,tip) {
        drawImage(foliage[stage],dstOffset=IntOffset((tip.x-d*baseFraction).roundToInt(),(tip.y-d*.91f).roundToInt()),
            dstSize=IntSize(d,d),alpha=reveal)
    }
    if(stage>=2) glint(tip-Offset(0f,d*.4f),d*.68f,Gold,.23f*reveal)
}
