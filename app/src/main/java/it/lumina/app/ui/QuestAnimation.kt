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
        unit?.id!=s.unitId || quizzes.isEmpty() || (!s.done && ids.getOrNull(s.cursor) !in quizzes)) {
        if(label!=null) ChapterScene(chapter,label,chapter.title)
        return
    }
    val strikes=data.attempts.filter { it.sessionId==s.id && it.correct==true }.map { it.activityId }.distinct().count { it in quizzes }
    val enemy=(chapter.id.hashCode() and Int.MAX_VALUE)%3
    val title=listOf("Golem del muschio","Serpente delle maree","Fenice di rame")[enemy]
    val v=prefs.vault
    val spell=if(v.valid() && prefs.economy.valid() && v.spell in Treasury.spellPower.indices &&
        data.points(profile.id).xp+v.stats(prefs.economy).sum()>=Treasury.spellPower[v.spell]) v.spell else 0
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
        // Pages live in a vertical scroller. A long reading must not allocate a single
        // translucent GPU texture as tall as the whole page during a feedback transition.
        compositingStrategy=CompositingStrategy.ModulateAlpha
        alpha=.65f+show.value*.35f
        transformOrigin=TransformOrigin(0f,.5f);rotationY=(1-show.value)*-26
        cameraDistance=16*density
    }) { content() }
}

internal data class Journey(val from:String,val to:String,val who:Guardian,val stage:Int)
