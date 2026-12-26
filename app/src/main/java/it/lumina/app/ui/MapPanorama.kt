package it.lumina.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.lumina.app.R
import it.lumina.domain.Guardian
import it.lumina.domain.Preferences
import kotlin.math.*

/** The guardian and the road share a camera. Keep the image's survey coordinates
 * fixed at all tablet aspect ratios, even while the view follows a tight bend. */
@Composable
internal fun PaintedRoad(
    guardian: Guardian, stage: Int, progress: Float, modifier: Modifier = Modifier,
    start: Float = 0f, end: Float = MapRoad.pavilion, moving: Boolean = true,
    showGuardian: Boolean = true, crossing: Boolean = false
) {
    val t = progress.coerceIn(0f,1f)
    val prefs = LocalLuminaPreferences.current
    val walking = moving && prefs.animate
    // At a chapter boundary, walk through the last arch and emerge at the new
    // one. The dissolve hides the location change; never backtrack along the road.
    val d = when {
        !crossing -> start+(end-start)*t
        t < .5f -> start+(MapRoad.end-start).coerceIn(0f,170f)*(2*t)
        else -> end
    }
    val pos = MapRoad.point(d)
    // The last landing is at the foot of the stairs. Shrink into its central
    // arch, then arrive through the door at the top of the next chapter.
    val stairs = when {
        !crossing -> 0f
        t >= .5f -> 34f*(2f-2f*t)
        start == MapRoad.end -> 170f*t
        else -> 0f
    }
    val x=pos.x / MapRoad.WIDTH
    val y=(pos.y-stairs) / MapRoad.HEIGHT
    val lens=if (walking && !prefs.theatre.economyMode) .14f*sin(t*PI.toFloat()) else 0f
    val fade=if (crossing) (abs(t-.5f)*3.2f).coerceIn(0f,1f) else 1f
    BoxWithConstraints(modifier.clipToBounds(),contentAlignment=Alignment.Center) {
        val width=minOf(maxWidth*1.12f, maxHeight*1.73f)
        val height=width*(MapRoad.HEIGHT/MapRoad.WIDTH)
        val featherSides=width<maxWidth
        val featherTop=height<maxHeight
        Box(Modifier.requiredSize(width,height).graphicsLayer {
            scaleX=1f+lens
            scaleY=1f+lens
            translationX=(.5f-x)*size.width*lens
            translationY=(.5f-y)*size.height*lens
            alpha=fade
        }) {
            val vignette=if (!featherSides && !featherTop) Modifier else Modifier.graphicsLayer {
                compositingStrategy=CompositingStrategy.Offscreen
            }.drawWithCache {
                val edge = arrayOf(0f to Color.Transparent,.075f to Color.Black,.925f to Color.Black,1f to Color.Transparent)
                val brush=if (featherSides) Brush.horizontalGradient(*edge) else Brush.verticalGradient(*edge)
                onDrawWithContent {
                    drawContent()
                    drawRect(brush,blendMode=BlendMode.DstIn)
                }
            }
            CinematicArt(ArtRegion(R.drawable.pilgrim_road),Modifier.matchParentSize().then(vignette))
            if (showGuardian) {
                val size=(width*.188f).coerceIn(82.dp,174.dp)
                val scale=MapRoad.perspective(pos.y)*(1f-stairs/230f)
                val breathing=phase(3200,!walking && prefs.animate && !prefs.theatre.economyMode)
                val stride=when {
                    !walking -> breathing.value
                    crossing -> t*3f
                    else -> t*MapRoad.cycles(abs(end-start))
                }
                val facing=if (!walking || stairs > 0) 0f else MapRoad.facing(d)
                TrailGuardian(guardian,stage,stride,facing,walking,
                    Modifier.size(size).graphicsLayer {
                        val contact = .826f // Ground contact of the shadow in the animated atlas.
                        transformOrigin=TransformOrigin(.5f,contact)
                        scaleX=scale
                        scaleY=scale
                        translationX=width.toPx()*x-this.size.width/2
                        translationY=height.toPx()*y-this.size.height*contact
                    })
            }
        }
    }
}

@Composable
internal fun MapPanorama(
    current:MapStop, window:List<MapStop>, ride:Pair<MapStop,MapStop>?,
    guardian:Guardian, stage:Int, progress:Animatable<Float,AnimationVector1D>,
    prefs:Preferences, open:(MapStop)->Unit, modifier:Modifier,
    action:@Composable ()->Unit
) {
    val crossing=ride!=null && ride.first.chapter.id!=ride.second.chapter.id
    val destination by remember(ride) { derivedStateOf { crossing && progress.value>=.5f } }
    val chapter=if (destination && ride!=null) ride.second.chapter else ride?.first?.chapter ?: current.chapter
    BoxWithConstraints(modifier.background(Night).clipToBounds().testTag("map-panorama")) {
        Crossfade(chapter.setting,Modifier.matchParentSize(),animationSpec=tween(if (prefs.animate) 510 else 0),label="Regno") {
            CinematicArt(ArtLibrary.setting(it), Modifier.fillMaxSize())
        }
        // Keep the frame of the selected realm visible at the edges of the painted inset.
        Spacer(Modifier.matchParentSize().background(Night.copy(alpha=.45f)))
        PaintedRoad(guardian,stage,if (ride==null) 0f else progress.value,
            Modifier.matchParentSize(),
            start=ride?.first?.distance ?: current.distance,
            end=ride?.second?.distance ?: current.distance,
            moving=ride!=null,showGuardian=ride!=null || current.available,crossing=crossing)
        Ambient(ArtLibrary.settings.indexOf(chapter.setting),Modifier.matchParentSize())
        Spacer(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to Night.copy(alpha=.85f),.21f to Color.Transparent,
            .80f to Color.Transparent,1f to Night.copy(alpha=.42f))))
        val small=maxWidth<600.dp || maxHeight<340.dp || LocalDensity.current.fontScale>1.18f
        val font=if(small) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
        Column(Modifier.align(Alignment.TopCenter).padding(horizontal=14.dp,vertical=6.dp),
            horizontalAlignment=Alignment.CenterHorizontally) {
            if(!small) Text(chapter.setting,style=MaterialTheme.typography.labelLarge,color=Gold, maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(chapter.title,textAlign=TextAlign.Center,maxLines=1,overflow=TextOverflow.Ellipsis,style=font.copy(shadow=Shadow(Color.Black,blurRadius=8f)),
                color=Color.White)
        }
        if (ride==null) {
            // Fixed architectural anchors for the three landmark doors. For a chapter with
            // more stops, labels switch to the current stop so they never overlap.
            val three=window.size<=3 && current.chapter.units.size<=3
            if (three && !small) {
                window.forEach { stop ->
                    val door=when(stop.distance) { 0f->0; MapRoad.pavilion->1; else->2 }
                    val bias=listOf(BiasAlignment(-.82f,-.21f),BiasAlignment(.88f,.39f),BiasAlignment(-.78f,.98f))[door]
                    MapCartouche(stop,open,Modifier.align(bias).widthIn(max=maxWidth*.42f))
                }
            } else {
                val side=if(MapRoad.point(current.distance).x>MapRoad.WIDTH/2) -.88f else .88f
                val vertical=if (side>0f) -.04f else .25f
                MapCartouche(current,open,Modifier.align(BiasAlignment(side,vertical)).widthIn(max=maxWidth*.45f),small)
            }
        }
        Box(Modifier.align(Alignment.BottomEnd).padding(10.dp)) { action() }
    }
}

@Composable
private fun MapCartouche(stop:MapStop, open:(MapStop)->Unit, modifier:Modifier, compact:Boolean=false) {
    val prefs=LocalLuminaPreferences.current
    val active=stop.available
    val tone=if(prefs.dark) Gold else Color(0xff673a16)
    FramedCard(onClick={open(stop)},enabled=active,modifier=modifier) {
        Row(Modifier.padding(horizontal=11.dp,vertical=8.dp),
            horizontalArrangement=Arrangement.spacedBy(9.dp),verticalAlignment=Alignment.CenterVertically) {
            CinematicArt(stop.symbol,Modifier.size(if(compact) 34.dp else 48.dp)
                .clip(CircleShape).border(1.dp,Brass,CircleShape))
            Column(Modifier.weight(1f,fill=false)) {
                Text("TAPPA ${stop.index+1} · ${stop.state}",style=MaterialTheme.typography.labelMedium,
                    maxLines=if(compact) 2 else 1,overflow=TextOverflow.Ellipsis,color=tone)
                if(!compact) Text(stop.unit.title,style=MaterialTheme.typography.titleMedium,
                    maxLines=2,overflow=TextOverflow.Ellipsis)
            }
        }
    }
}
