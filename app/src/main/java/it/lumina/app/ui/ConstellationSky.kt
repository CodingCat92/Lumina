package it.lumina.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import it.lumina.domain.*
import kotlin.math.*

private val celestialColors=listOf(Color(0xffdbb5ff),Color(0xffffb16d),Color(0xff91edff),Color(0xffb3ef89))
private val deepSky=Color(0xff05121f)
private val pointsOnSky=listOf(
    Offset(.50f,.49f), // 0, power
    Offset(.50f,.104f),Offset(.855f,.455f),Offset(.50f,.845f),Offset(.145f,.455f),
    // 5..12 corresponding to Treasury.slots
    Offset(.237f,.217f),Offset(.763f,.217f),Offset(.322f,.383f),Offset(.678f,.383f),
    Offset(.763f,.727f),Offset(.678f,.595f),Offset(.237f,.727f),Offset(.322f,.595f)
)
private fun DrawScope.star(pos:Offset,tone:Color,r:Float) {
    radiance(pos,tone,r*5f,.5f)
    drawLine(tone,pos-Offset(0f,r*2.7f),pos+Offset(0f,r*2.7f),r*.47f)
    drawLine(tone,pos-Offset(r*2,0f),pos+Offset(r*2,0f),r*.47f)
    drawCircle(Color.White,r,pos)
}

@Composable private fun StarPaths(m:StarPower,selected:Int,modifier:Modifier) {
    val prefs=LocalLuminaPreferences.current
    val enabled=prefs.animate && !prefs.theatre.economyMode
    val cycle=phase(21000,enabled)
    val beams=remember(m,selected) {
        m.slots.flatMap { slot -> elements.indices.filter { (selected==it+1 || selected==slot+5) && m.links(slot,it) }.map { slot to it } }
    }
    Canvas(modifier.clipToBounds()) {
        val c=size.center
        val s=size.minDimension
        fun p(i:Int)=pointsOnSky[i].let { Offset(it.x*size.width,it.y*size.height) }
        val time=cycle.value
        val angle=time*PI.toFloat()*2
        val rx=size.width*.319f
        val ry=size.height*.356f
        val foil=Gold.copy(alpha=.46f)
        fun orbit(x:Float,y:Float,ink:Color) {
            drawOval(ink,c-Offset(x,y),Size(x*2,y*2),style=Stroke(.85.dp.toPx()))
        }
        orbit(rx,ry,foil)
        orbit(rx*.98f,ry*.98f,Gold.copy(alpha=.23f))
        for(i in 0 until 96) {
            val a=PI.toFloat()*i/48
            val v=Offset(rx*cos(a),ry*sin(a))
            drawLine(foil,c+v,c+v*(if(i%6==0) .945f else .982f),.8.dp.toPx())
            if(i%12==0) star(c+v,Gold,s*.003f)
        }
        for(k in listOf(-1,1)) rotate(k*23f+5f*sin(angle),c) {
            orbit(rx*1.18f,ry*.5f,Color(0x447cbfe2))
            if(prefs.effects) for(i in 0 until 24) {
                val a=angle*k+2.4f*i
                val at=c+Offset(rx*1.18f*cos(a),ry*.5f*sin(a))
                val r=s*(.0017f+.00085f*sin(a))
                if(i%5==0) star(at,Parchment,r*1.5f) else drawCircle(Parchment,r,at)
            }
        }
        for(i in 1..12) {
            val end=p(i)
            val tone=if(i<=4) celestialColors[i-1] else Gold
            if(i>4 && i-5 !in m.slots) {
                if(selected==0) star(end,Gold,s*.004f)
                continue
            }
            val delta=end-p(0)
            val normal=Offset(delta.y,-delta.x)
            var cursor=p(0)
            for(j in 1..4) {
                val u=j/4f
                val next=p(0)+delta*u+normal*(if(j==4) 0f else .065f*sin(3.2f*j+i))
                drawLine(tone.copy(alpha=.59f),cursor,next,1.dp.toPx())
                if(j!=4) star(next,tone,s*(.0032f+.0009f*cos(angle*3+i+j)))
                cursor=next
            }
            if(i<=4) radiance(end,tone,s*.14f,if(i==selected) .4f else .18f)
        }
        // Curves join actual gear, including every participating piece in a set.
        for((slot,element) in beams) {
            val start=p(slot+5)
            val end=p(element+1)
            val tone=celestialColors[element]
            val via=(start+end)*.5f+((start+end)*.5f-c)*.42f
            val path=Path().apply { moveTo(start.x,start.y); quadraticTo(via.x,via.y,end.x,end.y) }
            drawPath(path,tone.copy(alpha=.15f),style=Stroke(7.dp.toPx()))
            drawPath(path,tone,style=Stroke(1.7.dp.toPx()))
            for(i in 0..2) {
                val fraction=if(enabled) (time*7+i/3f)%1f else .25f*(i+1)
                val u=if(selected==element+1) 1f-fraction else fraction
                star(start*((1-u)*(1-u))+via*(2*u*(1-u))+end*(u*u),tone,.0055f*s)
            }
        }
    }
}

internal fun StarPower.slotArt(slot:Int):ArtRegion? =
    pieces[slot]?.let { treasureArt(it) } ?: if(slot==5) relic?.let { ArtLibrary.artifact(it.icon) } else null

@Composable internal fun StarChart(
    m:StarPower,guardian:Guardian,stage:Int,selected:Int,modifier:Modifier,select:(Int)->Unit
) {
    BoxWithConstraints(modifier.clipToBounds().background(deepSky).testTag("star-chart")) {
        val chartWidth=maxWidth
        val chartHeight=maxHeight
        val short=minOf(chartWidth,chartHeight)
        val compact=chartWidth<550.dp || chartHeight<455.dp || LocalDensity.current.fontScale>1.17f
        val narrow=chartWidth<440.dp
        val font=if(compact) 12.sp else 15.sp
        val nameStyle=MaterialTheme.typography.labelLarge.copy(
            color=Parchment,fontSize=font,lineHeight=font*1.2f,
            shadow=Shadow(Color.Black,Offset(1f,2f),5f))
        AstralFigure(guardian,stage,Modifier.matchParentSize(),false,0)
        StarPaths(m,selected,Modifier.matchParentSize())
        // Align by the moon's centre. Labels overlay separately to keep the light paths exact.
        @Composable fun anchor(i:Int,dx:Dp=0.dp,dy:Dp=0.dp,content:@Composable ()->Unit){
            val pos=pointsOnSky[i]
            Box(Modifier.align(Alignment.Center).offset(chartWidth*(pos.x-.5f)+dx,chartHeight*(pos.y-.5f)+dy)) { content() }
        }
        fun lit(i:Int):Boolean=when {
            selected<=0 || i==selected || i==0 -> true
            i in 1..4 && selected>=5 -> m.links(selected-5,i-1)
            i>=5 && selected in 1..4 -> m.links(i-5,selected-1)
            else -> false
        }
        for(i in 0..12) {
            val art=when(i){
                0->ArtLibrary.guardian(guardian,stage)
                in 1..4-> spellArt(elements[i-1].art)
                else -> m.slotArt(i-5) ?: continue
            }
            val size=when(i){
                0 -> minOf(short*.197f,140.dp)
                in 1..4 -> (short*.117f).coerceIn(48.dp,94.dp)
                else -> (short*.092f).coerceIn(48.dp,78.dp)
            }
            val label=when(i){
                0->"Potere del Custode · ${m.power}"
                in 1..4->"${elements[i-1].direction} · ${elements[i-1].name} · ${elements[i-1].quality} · ${m.totals[i-1]}"
                else->"${Treasury.slots[i-5]} · ${m.name(i-5)}"
            }
            val ink=celestialColors.getOrNull(i-1) ?: Gold
            val visibility=if(lit(i)) 1f else .55f
            anchor(i) {
                Box(Modifier.size(size).alpha(visibility).clip(CircleShape)
                    .background(deepSky).border(if(selected==i) 3.dp else 1.dp,ink,CircleShape)
                    .testTag("astro-$i").semantics { contentDescription=label }
                    .clickable(role=Role.Button) { select(i) }.padding(3.dp).border(.75.dp,Brass,CircleShape)
                    .padding(1.dp).clip(CircleShape)) {
                    CinematicArt(art,Modifier.matchParentSize(),alignment=if(i==0)
                        androidx.compose.ui.BiasAlignment(0f,when(stage){ 1->.20f; 2->-.38f; else->-.68f }) else Alignment.Center)
                }
            }
            val gearLabel=i in listOf(5,6,9,11) && !compact && i+2 !in (m.slots.map { it+5 })
            if(i<5 || gearLabel) {
                val side=!compact && (i==1 || i==3)
                val dx=if(side) (size/2+88.dp)*(if(i==1) -1 else 1) else 0.dp
                val dy=when {
                    side -> 0.dp
                    i==0 -> size/2+9.dp
                    i==3 -> size/2+17.dp
                    i<=4 -> size/2+(if(compact) 18.dp else 28.dp)
                    else -> size/2+12.dp
                }
                anchor(i,dx,dy) {
                    Column(Modifier.alpha(visibility).clip(MaterialTheme.shapes.small)
                        .background(deepSky.copy(alpha=.76f))
                        .clickable { select(i) }.clearAndSetSemantics {}
                        .padding(horizontal=6.dp,vertical=2.dp),
                        horizontalAlignment=Alignment.CenterHorizontally) {
                        if(i==0) {
                            if(!compact) Text("Potere",style=nameStyle,color=Gold)
                            Text(m.power.toString(),style=nameStyle.copy(fontSize=if(narrow) 17.sp else 21.sp,lineHeight=24.sp),color=Parchment)
                        } else if(i<=4) {
                            val e=elements[i-1]
                            Text("${e.direction.first()} · ${e.name}",style=nameStyle,color=ink)
                            if(!compact) Text(e.quality,style=nameStyle)
                            Text(m.totals[i-1].toString(),style=nameStyle.copy(fontWeight=FontWeight.Bold,
                                fontSize=if(compact) 15.sp else 20.sp,lineHeight=if(compact) 17.sp else 22.sp))
                        } else Text(Treasury.slots[i-5],style=nameStyle,color=Gold)
                    }
                }
            }
        }
    }
}

@Composable internal fun ConstellationFigure(guardian:Guardian,stage:Int,close:()->Unit) {
    var replay by remember { mutableIntStateOf(0) }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val prefs=LocalLuminaPreferences.current
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Column(Modifier.fillMaxSize().background(deepSky).safeDrawingPadding().testTag("constellation-figure")) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically) {
                Text(Treasury.names[guardian.ordinal][stage-1]+" · Forma $stage",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=Gold)
                TextButton(close) { Text("Torna agli astri",color=Parchment) }
            }
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds().pointerInput(stage) {
                detectTransformGestures { _,drag,scale,_ ->
                    zoom=(zoom*scale).coerceIn(1f,3.2f)
                    val edge=Offset(size.width*.5f,size.height*.5f)*(zoom-1f)
                    pan=Offset((pan.x+drag.x).coerceIn(-edge.x,edge.x),(pan.y+drag.y).coerceIn(-edge.y,edge.y))
                }
            }) {
                AstralFigure(guardian,stage,Modifier.matchParentSize().graphicsLayer {
                    scaleX=zoom;scaleY=zoom;translationX=pan.x;translationY=pan.y
                },true,replay)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=12.dp)) {
                if(prefs.animate) TextButton({ zoom=1f;pan=Offset.Zero;replay++ }) { Text("Ridisegna le stelle",color=Gold) }
                TextButton({ zoom=if(zoom==1f) 1.65f else 1f;pan=Offset.Zero }) {
                    Text(if(zoom==1f) "Ingrandisci figura" else "Vista intera",color=Parchment)
                }
            }
        }
    }
}
