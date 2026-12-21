package it.lumina.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import it.lumina.domain.Chapter
import it.lumina.domain.Preferences
import kotlin.math.sin

private val Preferences.paintScenes get() = !focus && !highContrast && theatre.quality > 0

/** The picture stays still behind the reader. The veil never covers text or controls. */
@Composable internal fun ActivityRealm(setting:String) {
    if (!LocalLuminaPreferences.current.paintScenes) return
    val paper = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize()) {
        Landscape(Modifier.matchParentSize(),setting)
        Spacer(Modifier.matchParentSize().background(Brush.verticalGradient(
            0f to paper.copy(alpha=.97f), .22f to paper.copy(alpha=.81f),
            .67f to paper.copy(alpha=.71f), 1f to paper.copy(alpha=.98f)
        )))
    }
}

/** Fade the edges of a painting into its surroundings without clipping the subject to a badge. */
private fun Modifier.vignette() = graphicsLayer {
    compositingStrategy=CompositingStrategy.Offscreen
}.drawWithCache {
    val feather = Brush.horizontalGradient(
        0f to Color.Transparent, .19f to Color.Black, .81f to Color.Black, 1f to Color.Transparent
    )
    onDrawWithContent {
        drawContent()
        drawRect(feather,blendMode=BlendMode.DstIn)
    }
}

@Composable internal fun ChapterScene(
    chapter:Chapter, label:String, title:String, supporting:String?=null, portrait:ArtRegion?=null
) {
    val prefs=LocalLuminaPreferences.current
    if(!prefs.paintScenes) {
        if(portrait==null) Text(label,style=MaterialTheme.typography.labelLarge,color=MaterialTheme.colorScheme.primary)
        else Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(title,Modifier.semantics { heading() },style=MaterialTheme.typography.headlineMedium)
            supporting?.let { Text(it) }
        }
        return
    }
    val complete=portrait!=null
    BoxWithConstraints(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Night)) {
        val wide=maxWidth>=580.dp
        CinematicArt(ArtLibrary.setting(chapter.setting),Modifier.matchParentSize())
        if(complete && prefs.effects) Ambient(ArtLibrary.settings.indexOf(chapter.setting),Modifier.matchParentSize())
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Night.copy(alpha=.96f), .61f to Night.copy(alpha=.84f), 1f to Night.copy(alpha=.21f)
        )))
        if(portrait!=null && wide) CinematicArt(
            portrait,Modifier.align(Alignment.CenterEnd).padding(end=28.dp).size(102.dp,204.dp).vignette()
        )
        Column(Modifier.fillMaxWidth(if(wide) .65f else 1f).heightIn(min=if(complete && wide) 204.dp else 92.dp)
            .background(if(wide) Color.Transparent else Night.copy(alpha=.64f)).padding(horizontal=22.dp,vertical=14.dp),
            verticalArrangement=Arrangement.spacedBy(6.dp,Alignment.CenterVertically)) {
            Text(label,style=MaterialTheme.typography.labelLarge,color=Gold)
            Text(title,Modifier.semantics { heading() },color=Parchment,
                style=if(complete) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge)
            supporting?.let { Text(it,color=Parchment,style=MaterialTheme.typography.bodyLarge) }
        }
    }
}

/** Separate feedback from the question. TalkBack can announce the result without moving input focus. */
@Composable internal fun ActivityNotice(title:String,body:String,illustration:ArtRegion,note:String="") {
    val prefs=LocalLuminaPreferences.current
    LuminaCard(Modifier.fillMaxWidth().semantics { liveRegion=LiveRegionMode.Polite }) {
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            if(prefs.paintScenes) CinematicArt(illustration,Modifier.size(68.dp).clip(MaterialTheme.shapes.medium))
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Text(title,style=MaterialTheme.typography.titleMedium,color=MaterialTheme.colorScheme.primary)
                Text(body,style=MaterialTheme.typography.bodyLarge)
                if(note.isNotBlank()) Text(note,style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable internal fun ChallengeScene(
    chapter:Chapter, label:String?, title:String, message:String, fraction:Float,
    enemy:Int, spell:Int, cast:Boolean, finished:Boolean, guardian:ArtRegion
) {
    val prefs=LocalLuminaPreferences.current
    val motion=cast && prefs.effects && prefs.theatre.films
    val flight=remember(motion,spell) { Animatable(if(motion) 0f else 1f) }
    LaunchedEffect(motion,spell) {
        if(motion) flight.animateTo(1f,tween(1350,easing=LinearEasing))
    }
    BoxWithConstraints(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(Night)) {
        val wide=maxWidth>=540.dp && prefs.paintScenes
        val showGuardian=wide && maxWidth>=720.dp
        if(prefs.paintScenes) {
            CinematicArt(ArtLibrary.setting(chapter.setting),Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to Night.copy(alpha=.92f), .7f to Night.copy(alpha=.86f), 1f to Night.copy(alpha=if(wide) .26f else .83f)
            )))
            if(showGuardian) CinematicArt(guardian,Modifier.align(Alignment.CenterStart).padding(start=16.dp).size(72.dp,144.dp).vignette())
            if(wide) CinematicArt(ArtLibrary.crypt(6+enemy),Modifier.align(Alignment.CenterEnd)
                .padding(end=8.dp).size(144.dp).vignette())
        }
        Column(Modifier.fillMaxWidth().heightIn(min=if(wide) 144.dp else 80.dp)
            .padding(start=if(showGuardian) 112.dp else 18.dp,end=if(wide) 160.dp else 18.dp,top=14.dp,bottom=14.dp),
            verticalArrangement=Arrangement.spacedBy(7.dp,Alignment.CenterVertically)) {
            label?.let { Text(it,color=Parchment,style=MaterialTheme.typography.labelLarge) }
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                if(prefs.paintScenes) CinematicArt(spellArt(spell),Modifier.size(if(wide) 72.dp else 44.dp)
                    .graphicsLayer {
                        val peak=sin(flight.value.coerceAtMost(.4f)*7.853982f)
                        scaleX=1f+.085f*peak
                        scaleY=scaleX
                    }.clip(MaterialTheme.shapes.medium))
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(title,color=Gold,style=MaterialTheme.typography.titleMedium)
                    Text(message,color=Parchment,style=MaterialTheme.typography.bodyLarge)
                    LinearProgressIndicator(progress={ fraction },modifier=Modifier.fillMaxWidth(),
                        color=if(finished) Gold else tones[spell%6],trackColor=Color.White.copy(alpha=.25f))
                }
            }
        }
        if(motion) SpellTrail(spell,Modifier.matchParentSize()) { flight.value }
    }
}

/** A single short sweep of reflected light, below the text. No looping flashes during the quiz. */
@Composable private fun SpellTrail(spell:Int,modifier:Modifier,progress:()->Float) {
    val tone=tones[spell%6]
    val radius=with(androidx.compose.ui.platform.LocalDensity.current) { 18.dp.toPx() }
    val glow=remember(radius,tone) { Brush.radialGradient(
        listOf(Parchment.copy(alpha=.58f),tone.copy(alpha=.23f),Color.Transparent),Offset.Zero,radius
    ) }
    Canvas(modifier) {
        val t=progress()
        if(t>=1f) return@Canvas
        val origin=Offset(30.dp.toPx(),size.height-10.dp.toPx())
        val length=(size.width-110.dp.toPx()).coerceAtLeast(0f)
        val r=radius
        for(i in 0..28) {
            val u=t*1.25f-i*.009f
            if(u !in 0f..1f) continue
            val wave=sin(u*3.14159f*(spell%3+1))*r*.21f
            val at=origin+Offset(length*u,wave-r*(1.9f*u*u*u))
            val opacity=(1f-i/29f)*sin(3.14159f*u)
            translate(at.x,at.y) { drawCircle(glow,r,Offset.Zero,alpha=opacity) }
        }
    }
}
