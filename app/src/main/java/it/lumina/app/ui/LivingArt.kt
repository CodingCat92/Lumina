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

internal val tones=listOf(Color(0xffc7dce5),Color(0xff68ec92),Color(0xff4bcbff),Color(0xffcf87ff),Gold,Color(0xffff6451))
internal val Preferences.animate get()=!focus && !reducedMotion && !highContrast && theatre.quality>0
internal val Preferences.effects get()=animate && theatre.particles && !theatre.economyMode

@Composable internal fun phase(ms:Int,running:Boolean=true):State<Float> {
    if(!running) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label="Atmosfera").animateFloat(
        0f,1f,infiniteRepeatable(tween(ms,easing=LinearEasing)),label="Ciclo")
}
@Composable internal fun Ambient(setting:Int,modifier:Modifier=Modifier) {
    val prefs=LocalLuminaPreferences.current
    if(!prefs.effects) return
    val sky=prefs.theatre.sky
    val weather=prefs.theatre.weather
    val n=prefs.theatre.quality*12
    val hour=java.time.LocalTime.now().hour
    val moment=if(sky==0) when(hour) { in 6..8->1; in 9..16->2; in 17..19->3; else->4 } else sky
    val t=phase(21000)
    Canvas(modifier.clipToBounds()) {
        val sec=t.value
        val tone=when(moment) { 1->Color(0x33ffbe66); 3->Color(0x43f56821);4->Color(0x500c174b);else->Color.Transparent }
        drawRect(Brush.verticalGradient(listOf(tone,Color.Transparent)))
        val color=when(setting) { 4->Color(0xffff8942);3,5,6->Color(0xff9cdeff);8->Color(0xffccb9ff);9->Color(0xffffc4ab);else->Gold }
        val rising=setting in listOf(1,4,5,8)
        for(i in 0 until n) {
            val a=i*13.47f+sec*6.283f
            val frac=(i*.618034f+sec*(1+i%3))%1f
            val x=size.width*((i*.38196f+.03f*sin(a)+1f)%1f)
            val y=(if(rising && weather==0) 1-frac else frac)*size.height
            val p=Offset(x,y)
            val c=color.copy(alpha=(.36f+sin(a)*.28f)*sin(frac*3.14159f))
            val r=(1+i%3).dp.toPx()
            when {
                weather==1 || weather==2 -> {
                    val pos=Offset(x,(frac*12%1)*size.height)
                    drawLine(Color.White.copy(alpha=.26f),pos,pos+Offset(-4f,21f),1.6f)
                    if(weather==2 && i==0) drawRect(Color(0xff8094da).copy(alpha=.13f*max(0f,sin(a*3))))
                }
                weather==3 -> drawCircle(Color.White.copy(alpha=c.alpha),r,p)
                weather in 4..5 && i<6 -> {
                    val o=Offset(x,size.height*(.21f+.13f*sin(a)))
                    drawCircle(Brush.radialGradient(listOf((if(weather==4) Color.White else Emerald).copy(alpha=.12f),Color.Transparent),o,size.width*.38f),size.width*.38f,o)
                }
                weather in 4..5 -> Unit
                setting==5 -> drawCircle(c,r*2,p,style=Stroke(1.3f))
                setting==0 || setting==9 -> rotate(a*37,p) { drawOval(c,p,Size(r*3,r)) }
                setting==7 -> drawLine(c,p,p+Offset(14f,0f),1.3f)
                else -> { drawCircle(c,r,p); drawCircle(c.copy(alpha=c.alpha*.17f),r*3,p) }
            }
        }
    }
}

@Composable internal fun Magic(color:Color,style:Int,modifier:Modifier=Modifier) {
    if(!LocalLuminaPreferences.current.effects) return
    val t=phase(4100+style*140)
    Canvas(modifier.clipToBounds()) {
        val k=t.value
        val r=size.minDimension*.39f
        val count=12+style*3
        rotate(k*360) {
            drawCircle(color.copy(alpha=.36f),r,style=Stroke(1.5.dp.toPx()))
            for(i in 0 until count) {
                val a=6.283185f*i/count
                val q=(k+i*.618f)%1
                val unit=Offset(cos(a),sin(a))
                val x=center+unit*(r*(.78f+.45f*q))
                val c=color.copy(alpha=sin(PI.toFloat()*q).coerceIn(0f,1f))
                drawLine(c,center+unit*(r*.94f),center+unit*(r*1.05f),1.5.dp.toPx())
                when(style) {
                    0 -> { drawCircle(c,4.dp.toPx(),x);drawCircle(c.copy(alpha=.22f),9.dp.toPx(),x) }
                    1 -> rotate(a*57.3f,x) { drawOval(c,x,Size(16.dp.toPx(),4.dp.toPx())) }
                    2 -> jewel(c,x,6.dp.toPx())
                    3 -> drawLine(c,center+unit*r*.66f,x,2.dp.toPx())
                    4 -> {
                        val branch=center+unit*r*.73f
                        drawLine(c,branch,x,2.dp.toPx())
                        drawLine(c,branch,center+Offset(cos(a+.13f),sin(a+.13f))*r,1.4.dp.toPx())
                    }
                    5 -> drawCircle(c,3.dp.toPx(),center+unit*(r*q))
                    6 -> drawArc(c,i*360f/count,7f,false,center-Offset(r,r)*q,Size(r*2*q,r*2*q),style=Stroke(2.dp.toPx()))
                    7 -> drawLine(c,x,x-Offset(12.dp.toPx(),15.dp.toPx()),2.dp.toPx())
                    8 -> rotate(i*360f/count,x) { drawRect(c,x,Size(5.dp.toPx(),5.dp.toPx()),style=Stroke(1.dp.toPx())) }
                    else -> drawLine(tones[i%6].copy(alpha=c.alpha),center+unit*r*.42f,x,2.dp.toPx())
                }
                if(i%3==0) drawLine(c.copy(alpha=.27f),x,center+Offset(cos(a+2),sin(a+2))*r,1.8f)
            }
        }
    }
}

private fun DrawScope.polygon(fill:Brush,pts:List<Offset>) {
    val path=Path()
    pts.forEachIndexed { i,p -> if(i==0) path.moveTo(p.x,p.y) else path.lineTo(p.x,p.y) }
    path.close(); drawPath(path,fill)
}
private fun DrawScope.jewel(c:Color,at:Offset,r:Float) {
    val u=at-Offset(0f,r);val d=at+Offset(0f,r)
    val l=at-Offset(.74f*r,0f);val v=at+Offset(.74f*r,0f)
    polygon(Brush.linearGradient(listOf(Color.White,c,Night),u,d),listOf(u,v,d,l))
    polygon(Brush.linearGradient(listOf(c,Color.Black),u,d),listOf(u,v,d,at))
    drawLine(Color.White.copy(alpha=.7f),u,l,1.6f)
}
