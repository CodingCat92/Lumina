package it.lumina.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import it.lumina.app.R
import it.lumina.domain.Guardian
import kotlin.math.*

/** A single vertex projects to the same point on every strand, even as the sky rotates. */
@Composable internal fun AstralFigure(
    guardian:Guardian,stage:Int,modifier:Modifier,show:Boolean,replay:Int
) {
    val atlas=remember(guardian,stage) { AstralAtlas.create(guardian,stage) }
    val vertices=remember(atlas) { (atlas.lines.flatten()+atlas.jewels).distinct() }
    val lines=remember(atlas) { atlas.lines.flatMap { it.zipWithNext() } }
    val bounds=remember(atlas) {
        androidx.compose.ui.geometry.Rect(vertices.minOf { it.x }.toFloat(),vertices.minOf { it.y }.toFloat(),
            vertices.maxOf { it.x }.toFloat(),vertices.maxOf { it.y }.toFloat())
    }
    val prefs=LocalLuminaPreferences.current
    val enabled=prefs.animate && !prefs.theatre.economyMode
    val draw=remember(atlas,enabled,show,replay) { Animatable(if(show && enabled) 0f else 1f) }
    LaunchedEffect(draw) { if(draw.value<1f) draw.animateTo(1f,tween(2300,easing=LinearEasing)) }
    val cycle=phase(26000,enabled)
    val hue=when(guardian) {
        Guardian.FENN -> Color(0xffffbd70)
        Guardian.DRAKO -> Color(0xff97caff)
        Guardian.NYX -> Color(0xffdcb4ff)
        Guardian.MILO -> Color(0xffa4efbd)
        Guardian.NAMI -> Color(0xff8ceffe)
    }
    Box(modifier.clipToBounds()) {
        CinematicArt(ArtRegion(R.drawable.observatory), Modifier.matchParentSize())
        val description=if(show) Modifier.testTag("astral-figure").semantics {
            contentDescription=atlas.description
        } else Modifier
        Canvas(Modifier.matchParentSize().then(description)) {
            drawRect(Color(0xff03101f).copy(alpha=if(show) .44f else .51f))
            val t=cycle.value*PI.toFloat()*2
            val radius=size.minDimension
            val scale=min(size.width/bounds.width,size.height/bounds.height)*.83f
            val yaw=.14f*sin(t)
            val pitch=.07f*cos(2*t)
            val centre=size.center+Offset(.016f*radius*sin(t),.012f*radius*cos(2*t))
            val stars=vertices.associateWith { p ->
                val x=(p.x-bounds.center.x)*scale
                val y=(p.y-bounds.center.y)*scale
                val z=radius*.075f*cos(p.x*.009f+p.y*.006f)
                val depth=z*cos(yaw)-x*sin(yaw)
                centre+Offset(x*cos(yaw)+z*sin(yaw),y*cos(pitch)-depth*sin(pitch))*
                    (1f+(depth*cos(pitch)+y*sin(pitch))/(radius.coerceAtLeast(1f)*3.5f))
            }
            if(prefs.effects) repeat(84) { i ->
                val a=i*2.39f
                val z=(i%7+1)*.142f
                val p=size.center+Offset(size.width*(.54f*cos(a)+z*.04f*sin(t)),
                    size.height*(.54f*sin(a*7)+z*.04f*cos(t)))
                drawCircle(hue.copy(alpha=.45f+.35f*sin(t*4+i)),(.45f+z).dp.toPx(),p)
            }
            val reveal=draw.value*lines.size
            val opacity=if(show) 1f else .26f
            val width=(radius*.0018f).coerceAtLeast(1f)
            if(show) radiance(centre,hue,radius*.48f,.10f)
            for((i,edge) in lines.withIndex()) {
                if(i>reveal) break
                val a=stars.getValue(edge.first)
                val b=a+(stars.getValue(edge.second)-a)*(reveal-i).coerceAtMost(1f)
                drawLine(hue.copy(alpha=.16f*opacity),a,b,width*5,StrokeCap.Round)
                drawLine(hue.copy(alpha=.95f*opacity),a,b,width*1.35f,StrokeCap.Round)
                if(i+1>reveal) radiance(b,Gold,width*25,.87f)
            }
            vertices.forEachIndexed { i,p ->
                val pos=stars.getValue(p)
                val gem=p in atlas.jewels
                val r=width*(if(gem) 3.5f else 1.42f)*(1f+.21f*sin(4*t+i))
                if(gem || show && i%4==0) {
                    radiance(pos,hue,r*7,.65f*opacity)
                    drawLine(hue.copy(alpha=opacity),pos-Offset(0f,r*4),pos+Offset(0f,r*4),width)
                    drawLine(hue.copy(alpha=opacity),pos-Offset(r*3,0f),pos+Offset(r*3,0f),width)
                }
                drawCircle(Color.White.copy(alpha=opacity),r,pos)
            }
        }
    }
}
