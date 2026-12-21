package it.lumina.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.lumina.domain.*
import kotlin.math.*

private val ember=Color(0xFFFF812B)
private const val REVEAL_END=2650f

@Composable internal fun ForgeBanner() {
    val title="La Forgia"
    val line="Una nuova tappa dona due frammenti. Il ripasso programmato ne dona uno. Il potenziamento è garantito."
    val prefs=LocalLuminaPreferences.current
    if(prefs.highContrast || prefs.focus) { SectionTitle(title,line);return }
    BoxWithConstraints(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)) {
        val wide=maxWidth>=580.dp
        val width=if(wide) .45f else 1f
        val height=(maxWidth*.27f).coerceIn(178.dp,308.dp)
        CinematicArt(forgeArt,Modifier.matchParentSize())
        ForgeFire(Modifier.matchParentSize())
        Spacer(Modifier.matchParentSize().background(if(wide)
            Brush.horizontalGradient(0f to Night,.33f to Night.copy(alpha=.78f),.63f to Color.Transparent)
        else Brush.verticalGradient(listOf(Night.copy(alpha=.56f),Night.copy(alpha=.91f)))))
        Column(Modifier.fillMaxWidth(width).heightIn(min=height).padding(20.dp),
            verticalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterVertically)) {
            Text(title,color=Gold,style=MaterialTheme.typography.headlineMedium)
            Text(line,color=Parchment,style=MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Map landmarks from the 3:2 painting through the same centred Crop as CinematicArt. */
private fun DrawScope.forgePoint(x:Float,y:Float):Offset {
    val height=max(size.height,size.width/1.5f)
    return center+Offset((x-.5f)*height*1.5f,(y-.5f)*height)
}

@Composable internal fun ForgeFire(modifier:Modifier) {
    val prefs=LocalLuminaPreferences.current
    if(!prefs.animate || prefs.theatre.economyMode) return
    val pulse=phase(9200)
    val motes=if(prefs.effects) prefs.theatre.quality*12 else 0
    Canvas(modifier.clipToBounds()) {
        val t=pulse.value
        val a=t*2*PI.toFloat()
        val furnace=forgePoint(.20f,.35f)
        val anvil=forgePoint(.50f,.40f)
        val s=size.minDimension
        val heat=.28f+.07f*sin(a*7)+.035f*cos(a*17)+.038f*sin(a*24)
        radiance(furnace,ember,s*.78f,heat)
        radiance(anvil,Gold,s*.38f,heat*.51f)
        radiance(forgePoint(.86f,.56f),Color(0xFFAB91FF),s*.32f,.11f+.045f*sin(2*a))
        repeat(motes) { i ->
            val age=(i*.618034f+t*(2+i%4))%1f
            val life=sin(age*PI.toFloat()).coerceIn(0f,1f)
            val source=if(i%3==0) anvil else furnace
            val drift=Offset(.13f*cos(i*6.66f)+age*.075f+.013f*sin(a*4+i),-age*.52f)
            val pos=source+drift*s
            drawLine(Gold.copy(alpha=life*.88f),pos,pos+Offset(-.004f,.012f)*s,s*.003f,StrokeCap.Round)
            if(i%4==0) radiance(pos,ember,s*.018f,life*.7f)
        }
    }
}

private fun Float.segment(start:Float,end:Float)=((this-start)/(end-start)).coerceIn(0f,1f)

/** The receipt exists only after the Room transaction succeeds. Skipping and rotating
 * act on this presentation and can never repeat the purchase, upgrade or payment. */
@Composable internal fun RewardFilm(item:Treasure,level:Int,e:Economy,done:()->Unit) {
    val prefs=LocalLuminaPreferences.current
    val audio=LocalLuminaAudio.current
    val forged=level>1
    val animate=prefs.animate && prefs.theatre.films && !prefs.theatre.economyMode
    var started by rememberSaveable(item.id,level) { mutableStateOf(false) }
    var skipped by remember(item.id,level) { mutableStateOf(false) }
    var finished by rememberSaveable(item.id,level) { mutableStateOf(!animate) }
    val timeline=remember(item.id,level) { Animatable(if(started || !animate) REVEAL_END else 0f) }
    LaunchedEffect(timeline,animate,skipped) {
        if(started) {
            timeline.snapTo(REVEAL_END)
        } else {
            started=true
            if(animate) timeline.animateTo(450f,tween(450,easing=LinearEasing))
            audio?.event(if(forged) SoundEvent.FORGE else SoundEvent.CHEST,3)
            if(animate) timeline.animateTo(REVEAL_END,tween(2200,easing=LinearEasing))
        }
        finished=true
    }
    Dialog(onDismissRequest=done,properties=DialogProperties(usePlatformDefaultWidth=false)) {
        BoxWithConstraints(Modifier.fillMaxSize().testTag("treasure-receipt").background(Night),contentAlignment=Alignment.Center) {
            val sceneHeight=(maxHeight*.58f).coerceIn(200.dp,520.dp)
            if(!prefs.focus && !prefs.highContrast) {
                val art=if(forged) forgeArt else ArtLibrary.setting("Rovine dimenticate")
                CinematicArt(art,Modifier.matchParentSize())
                Spacer(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Night,Night.copy(alpha=.68f),Night))))
            }
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(14.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text(if(forged) "Artefatto potenziato" else "Tesoro ottenuto",style=MaterialTheme.typography.headlineMedium,color=Gold)
                Box(Modifier.fillMaxWidth().height(sceneHeight),contentAlignment=Alignment.Center) {
                    if(!finished) {
                        val shape=RoundedCornerShape(22.dp)
                        Box(Modifier.aspectRatio(if(forged) 1.5f else 1f).clip(shape).graphicsLayer {
                            alpha=1f-timeline.value.segment(1550f,2420f)
                            val dolly=FastOutSlowInEasing.transform(timeline.value.segment(0f,830f))
                            scaleX=1f+.09f*dolly;scaleY=scaleX
                        }) {
                            if(forged) {
                                CinematicArt(forgeArt,Modifier.matchParentSize())
                                ForgeFire(Modifier.matchParentSize())
                            } else {
                                CinematicArt(chestArt(item.rank),Modifier.matchParentSize())
                                CinematicArt(chestArt(item.rank,true),Modifier.matchParentSize().graphicsLayer {
                                    alpha=FastOutSlowInEasing.transform(timeline.value.segment(710f,1100f))
                                })
                            }
                            ReleaseLight(item.rank,forged,timeline,Modifier.matchParentSize())
                        }
                    }
                    val frame=RoundedCornerShape(24.dp)
                    Box(Modifier.aspectRatio(1f).graphicsLayer {
                        val reveal=FastOutSlowInEasing.transform(timeline.value.segment(1460f,REVEAL_END))
                        alpha=reveal
                    }.clip(frame).border(1.dp,Brass,frame)) {
                        CinematicArt(treasureArt(item),Modifier.matchParentSize(),item.name,fit=true)
                        TreasureLight(item.rank,Modifier.matchParentSize(),item.collection)
                    }
                }
                if(finished) {
                    Text(item.name,style=MaterialTheme.typography.titleLarge,color=Parchment)
                    Text("${Treasury.rarity[item.rank]} · Livello $level · +${item.bonus(e,level)} ${Treasury.stats[item.stat]}",color=Gold)
                }
                Button({ if(finished) done() else skipped=true },colors=ButtonDefaults.buttonColors(containerColor=Gold,contentColor=Night)) {
                    Text(if(finished) "Vai all’inventario" else "Salta")
                }
            }
        }
    }
}

/** Audio cue starts at 450 ms. The two anvil impacts are 480 ms apart, and the
 * chest has three distinct lock ticks before the first note of the motif. */
@Composable private fun ReleaseLight(rank:Int,forged:Boolean,clock:Animatable<Float,AnimationVector1D>,modifier:Modifier) {
    val prefs=LocalLuminaPreferences.current
    val count=if(prefs.effects) prefs.theatre.quality*18 else 0
    val tone=if(forged) ember else tones[rank]
    Canvas(modifier.clipToBounds()) {
        val t=clock.value
        val s=size.minDimension
        val root=if(forged) forgePoint(.50f,.40f) else Offset(size.width*.66f,size.height*.49f)
        if(forged) {
            repeat(2) { strike ->
                val since=t-(450f+480f*strike)
                if(since>=0) {
                    radiance(root,Gold,s*.32f,exp(-since*.008f))
                    burst(since/750f,root,count,ember)
                }
            }
        } else {
            // Light travels along the lower edge of the lid to the lock.
            val contact=t.segment(0f,480f)
            for(side in listOf(-1f,1f)) {
                val point=root+Offset(s*.36f*side*(1-contact),0f)
                radiance(point,tone,.14f*s,.48f*(1f-t.segment(480f,870f)))
            }
            repeat(3) { tick ->
                val since=t-(480f+113f*tick)
                if(since>=0f) radiance(root,Gold,s*.12f,.56f*exp(-since*.014f))
            }
            val energy=t.segment(710f,990f)*(1f-t.segment(1050f,1690f))
            radiance(root,tone,s*.43f,.74f*energy)
            radiance(root,Gold,s*.19f,.6f*energy)
            if(t>=860f) burst((t-860f)/1040f,root,count,tone)
        }
        val lift=t.segment(960f,1730f)
        radiance(root-Offset(0f,s*.24f*lift),Gold,s*(.18f+.32f*lift),.52f*sin(lift*PI.toFloat()))
    }
}

/** Ballistic ember trails. Gravity bends each trajectory, the last point gives
 * the orientation of its luminous streak. */
private fun DrawScope.burst(age:Float,source:Offset,count:Int,tone:Color) {
    if(age !in 0f..1f) return
    val s=size.minDimension
    repeat(count) { i ->
        val angle=i*2.39996f
        val velocity=Offset(cos(angle)*.76f,-.41f-abs(sin(angle))*.68f)*(s*(.53f+.065f*(i%9)))
        val gravity=Offset(0f,s*.86f)
        val p=source+velocity*age+gravity*(age*age)
        val trail=(velocity+gravity*(2*age))*.023f
        drawLine(Gold.copy(alpha=(1-age)*.95f),p-trail,p,.003f*s,StrokeCap.Round)
        if(i%3==0) radiance(p,tone,s*.021f,(1-age)*.74f)
    }
}
