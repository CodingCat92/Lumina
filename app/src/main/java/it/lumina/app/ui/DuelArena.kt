package it.lumina.app.ui

import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import it.lumina.app.R
import it.lumina.domain.Guardian
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

internal enum class DuelMove(val millis: Int) {
    IDLE(0), STRIKE(1250), ULTIMATE(2350), BOSS(1450), BLOCK(1450), DODGE(1450)
}

// Source of the spell and the eye in each painting, in local UV coordinates.
// The portrait doesn't need to be distorted to make breath or magic track it.
private data class Adversary(val light: Color, val source: Offset, val eye: Offset)
private val adversaries = listOf(
    Adversary(Color(0xffff672c), Offset(.18f,.51f), Offset(.20f,.30f)),
    Adversary(Color(0xffc578ff), Offset(.17f,.49f), Offset(.42f,.26f)),
    Adversary(Color(0xffa6f36b), Offset(.56f,.76f), Offset(.34f,.29f)),
    Adversary(Color(0xffffb747), Offset(.42f,.73f), Offset(.28f,.18f)),
    Adversary(Color(0xff9aafff), Offset(.24f,.84f), Offset(.32f,.23f)),
    Adversary(Color(0xff30e1e9), Offset(.20f,.41f), Offset(.28f,.21f)),
    Adversary(Color(0xff86d4ff), Offset(.43f,.80f), Offset(.25f,.18f)),
    Adversary(Color(0xffffbe65), Offset(.35f,.83f), Offset(.33f,.23f)),
    Adversary(Color(0xffc373ff), Offset(.25f,.65f), Offset(.39f,.23f)),
    Adversary(Color(0xffffda8b), Offset(.44f,.67f), Offset(.31f,.17f)),
    Adversary(Color(0xffff852b), Offset(.20f,.30f), Offset(.22f,.24f)),
    Adversary(Color(0xff7c9dff), Offset(.19f,.44f), Offset(.23f,.31f))
)

private fun bossArt(index: Int) = ArtRegion(R.drawable.boss_atlas,4,3,index.coerceIn(adversaries.indices))

@Composable
internal fun BossPortrait(bossIndex: Int, modifier: Modifier = Modifier, phase: Int = 1, description: String? = null) {
    val index = bossIndex.coerceIn(adversaries.indices)
    Box(modifier.background(Night).clipToBounds()) {
        CinematicArt(bossArt(index),Modifier.matchParentSize(),description)
        Canvas(Modifier.matchParentSize()) {
            val lamp = adversaries[index].light
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .67f to Color.Transparent, 1f to Night.copy(.81f)))
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, .64f to Color.Transparent,
                1f to lamp.copy(.09f * phase.coerceIn(1,3))))
        }
    }
}

/** Fade the art into the realm once, off the UI thread, without modifying the shared bitmap.
 * Keeping the result only while this arena is composed avoids per-frame offscreen layers. */
private fun featheredPortrait(source: Bitmap): ImageBitmap {
    val w = source.width
    val h = source.height
    val image = Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(image)
    canvas.drawBitmap(source,null,android.graphics.Rect(0,0,w,h),null)
    val paint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    val stops = intArrayOf(0,0,-1,-1,0,0)
    fun edge(x: Float, y: Float, start: Float, end: Float) {
        paint.shader = LinearGradient(0f,0f,x,y,stops,floatArrayOf(0f,.024f,start,end,.974f,1f),Shader.TileMode.CLAMP)
        canvas.drawRect(0f,0f,w.toFloat(),h.toFloat(),paint)
    }
    edge(w.toFloat(),0f,.19f,.76f)
    edge(0f,h.toFloat(),.14f,.74f)
    return image.asImageBitmap()
}

@Composable
private fun arenaPortrait(art: ArtRegion): State<ImageBitmap?> {
    val res = LocalContext.current.resources
    return key(art) {
        produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) { featheredPortrait(ArtBitmaps.load(res,art,512)) }
        }
    }
}

@Composable
internal fun DuelArena(
    guardian: Guardian, stage: Int, bossIndex: Int, phase: Int, setting: String,
    move: DuelMove, turn: Int, modifier: Modifier = Modifier,
    reducedMotion: Boolean = false, noFlashes: Boolean = false, speed: Float = 1f,
    onFinished: () -> Unit = {}
) {
    val prefs = LocalLuminaPreferences.current
    val motion = prefs.animate && prefs.theatre.films && !reducedMotion && !prefs.theatre.economyMode
    val form = stage.coerceIn(1,3)
    val index = bossIndex.coerceIn(adversaries.indices)
    val level = phase.coerceIn(1,3)
    val res = LocalContext.current.resources
    val sheet = TrailFrames.sheet(guardian,form)
    val hero by key(sheet) {
        produceState<ImageBitmap?>(null) {
            value = withContext(Dispatchers.IO) { TrailFrames.load(res,sheet) }
        }
    }
    val foe by arenaPortrait(bossArt(index))
    val spirit = if (motion && move == DuelMove.ULTIMATE) arenaPortrait(ArtLibrary.guardian(guardian,form)) else null
    val ambient = phase(18000,motion)
    val sparks = prefs.effects && motion
    val casting = if (motion) move else DuelMove.IDLE
    val progress = remember(move,turn) { Animatable(if (casting == DuelMove.IDLE) 1f else 0f) }
    val finished by rememberUpdatedState(onFinished)
    val ready = !motion || (hero != null && foe != null && (spirit == null || spirit.value != null))
    // Only the caller owns the turn. Changing to IDLE cancels this shot, including its callback.
    LaunchedEffect(move,turn,ready,motion) {
        if (move == DuelMove.IDLE || !ready) return@LaunchedEffect
        if (motion) {
            val rate = if (speed.isFinite()) speed.coerceIn(.25f,4f) else 1f
            progress.animateTo(1f, tween((move.millis/rate).roundToInt(),easing = LinearEasing))
        }
        finished()
    }
    val incantation = prefs.vault.spell
    val arena = remember(guardian,form,index,level,noFlashes,sparks,incantation) {
        ArenaPainting(guardian,form,index,level,noFlashes,sparks,incantation)
    }
    Box(modifier.clipToBounds().background(Night).testTag("duel-arena")) {
        CinematicArt(ArtLibrary.setting(setting),Modifier.matchParentSize())
        Canvas(Modifier.matchParentSize()) {
            if (size.minDimension < 2f) return@Canvas
            with(arena) { paint(hero,foe,spirit?.value,casting,progress.value,ambient.value) }
        }
    }
}

private class ArenaPainting(
    val guardian: Guardian, val stage: Int, val index: Int, val phase: Int,
    val quiet: Boolean, val particles: Boolean, val incantation: Int
) {
    private val boss = adversaries[index]
    private val heroLamp = guardianLightForDuel(guardian)
    private val bossLamp = lerp(boss.light,Color(0xffff6440),if (phase == 3) .38f else 0f)
    private val sky = Brush.verticalGradient(
        0f to Color(0xc4070b17), .4f to Color(0x63071726), .65f to Color(0x880a0e20), 1f to Color(0xf2010410)
    )
    private val edges = Brush.horizontalGradient(
        0f to Color(0xcc020711), .32f to Color.Transparent, .58f to Color.Transparent, 1f to Color(0xcc090514)
    )
    private val winged = guardian == Guardian.DRAKO || guardian == Guardian.NYX
    private val flying = winged || (guardian == Guardian.NAMI && stage == 3)

    fun DrawScope.paint(
        hero: ImageBitmap?, foe: ImageBitmap?, spirit: ImageBitmap?, move: DuelMove, t: Float, idle: Float
    ) {
        val w = size.width
        val h = size.height
        val s = min(h,w*.45f)
        val floor = center.y + s*.346f
        val ultimate = move == DuelMove.ULTIMATE
        val offensive = move == DuelMove.STRIKE || ultimate
        val defending = move == DuelMove.BLOCK || move == DuelMove.DODGE
        val time = idle * TAU
        val charge = t.pulse(.01f,.23f,.36f)
        val release = t.pulse(.24f,.36f,.61f)
        val hit = t.pulse(.58f,.67f,.97f)
        val spell = when {
            ultimate -> heroLamp
            offensive -> spellLightForDuel(incantation)
            else -> bossLamp
        }
        val flinch = if (defending) 0f else hit
        val evade = if (move == DuelMove.DODGE) t.pulse(.32f,.59f,.91f) else 0f

        drawRect(sky)
        drawRect(edges)
        // The combatants keep their positions. Anticipation, contact and recovery take
        // place in that space, so neither the reading surface nor the camera shakes.
        val hx = w*.225f + s*(if (offensive) .052f*release - .021f*charge else -.047f*flinch - .07f*evade)
        val bx = w*.782f + s*(if (offensive) .047f*flinch else .024f*charge - .057f*release)
        val ground = Offset(hx,floor)
        val hover = if (flying) s*(.015f*sin(time*5)+.026f) else 0f
        val lift = hover+s*(.135f*evade + if (offensive) .054f*release else 0f)
        val pivot = ground - Offset(0f,lift)
        val breath = sin(time*4)
        val radius = s*(.57f+.017f*(phase-1)+.007f*breath + if(offensive) -.026f*hit else .039f*release)
        val anchor = Offset(bx,center.y + s*(.045f + .022f*flinch - .008f*breath))
        fun onBoss(uv: Offset) = anchor + (uv-Offset(.5f,.5f))*(2f*radius)

        glow(Offset(w*.41f,floor),w*.6f,Color(0xff9881b7),.20f,.13f)
        if (!quiet) drawRect(Color.Black.copy(.19f*charge + if(ultimate) .19f*t.pulse(.03f,.32f,.92f) else 0f))
        if (particles) motes(time,s,near = false)
        val scale = when (guardian) {
            Guardian.FENN -> .97f
            Guardian.NYX -> 1.07f
            Guardian.DRAKO -> 1.05f
            Guardian.MILO -> .95f
            Guardian.NAMI -> 1.09f
        } * s
        val focusY = when {
            guardian == Guardian.NAMI && stage < 3 -> .18f
            guardian == Guardian.MILO -> .39f
            winged -> .4f
            else -> .34f
        }
        val focus = pivot - Offset(0f,s*focusY)
        glow(focus,s*.56f,heroLamp,.36f)
        if (spirit != null) {
            val reveal = t.pulse(.01f,.23f,.62f)
            portrait(spirit,Offset(hx-.17f*s,center.y+.1f*s),.355f*s,.69f*reveal)
        }
        platform(ground,s*.42f,heroLamp,time,stage)
        glow(ground,.36f*s,Color.Black,if (flying) .53f else .88f,.16f)
        glow(ground,.26f*s,Color.Black,if (flying) .27f else .88f,.063f)
        if (hero != null) {
            val stride = if (offensive) t.duelPart(.22f,.76f) else t.duelPart(.38f,.9f)
            val moving = stride > 0f && stride < 1f
            val frame = TrailFrames.index(
                if(moving) stride else idle*5f,
                if(guardian == Guardian.DRAKO) 1f else .82f, moving
            )
            val tilt = if (offensive) 6f*release-5f*charge else -7f*flinch
            rotate(tilt,pivot) {
                val pos = pivot - Offset(scale*.47f,scale*.842f)
                val src = IntOffset((frame%10)*192,(frame/10)*192)
                val dst = IntOffset(pos.x.roundToInt(),pos.y.roundToInt())
                val area = IntSize(scale.roundToInt(),scale.roundToInt())
                fun actor(tint: ColorFilter? = null, alpha: Float = 1f, x: Int = 0) {
                    drawImage(hero,src,IntSize(192,192),IntOffset(dst.x+x,dst.y),area,
                        alpha = alpha,colorFilter = tint,filterQuality = FilterQuality.Low)
                }
                actor(ColorFilter.tint(heroLamp),.54f,(s*.005f).roundToInt())
                actor()
                if (!quiet && (charge>0f || hit>0f)) {
                    actor(ColorFilter.tint(spell),if(offensive) .19f*charge else .28f*flinch)
                }
            }
        }
        glow(anchor,s*.69f,bossLamp,.37f)
        if (foe != null) portrait(foe,anchor,radius,1f)
        val eye = onBoss(boss.eye)
        glow(eye,s*.065f,boss.light,.22f + if(!quiet && !offensive) .5f*charge else 0f)
        val bossBase = Offset(bx,floor+s*.035f)
        glow(bossBase,s*.59f,bossLamp,.27f,.26f)
        platform(bossBase,s*.47f,bossLamp,-time,phase)
        if (phase > 1) {
            orbit(Offset(bx,center.y),s*.438f,bossLamp,phase,time)
        }
        if (move != DuelMove.IDLE && t > 0f && t < 1f) {
            val mouth = focus + Offset(scale*(if(winged) .22f else .25f),-s*.06f)
            val from = if (offensive) mouth else onBoss(boss.source)
            val target = when {
                offensive -> onBoss(Offset(.32f,.46f))
                move == DuelMove.BLOCK -> Offset(w*.225f + s*.36f,center.y+s*.045f)
                else -> Offset(w*.225f+s*.055f,floor-s*focusY)
            }
            castSpell(guardian,stage,index,phase,move,incantation,from,target,floor,s,t,spell,quiet,particles)
        }
        if (particles) motes(time,s,near = true)
    }

    private fun DrawScope.portrait(image: ImageBitmap, at: Offset, radius: Float, opacity: Float) {
        val height = 2f*radius*image.height/image.width
        drawImage(image,IntOffset.Zero,IntSize(image.width,image.height),
            IntOffset((at.x-radius).roundToInt(),(at.y-height*.5f).roundToInt()),
            IntSize((2f*radius).roundToInt(),height.roundToInt()),alpha = opacity,
            filterQuality = FilterQuality.Low)
    }

    private fun DrawScope.platform(p: Offset, r: Float, light: Color, time: Float, tier: Int) {
        glow(p,r*1.25f,light,.53f,.21f)
        scale(1f,.19f,p) {
            drawCircle(light.copy(.49f),r*.89f,p,style = Stroke(r*.012f))
            repeat(8) { i ->
                drawArc(light.copy(.72f),i*45f+time*57.296f,36f,false,
                    p-Offset(r,r),Size(r*2,r*2),style=Stroke(r*.023f))
            }
        }
        repeat(2*tier-1) { i ->
            val x = (i-tier+1)*.119f
            val at = p+Offset(x*r,r*.191f*sqrt(1f-x*x))
            drawCircle(light,r*.016f,at)
        }
    }

    private fun DrawScope.motes(time: Float, s: Float, near: Boolean) {
        repeat(if (near) 12 else 27) { i ->
            val life = (i*.618034f + time/TAU*(if (near) 3f else 1f))%1f
            val x = ((i*.382f+.07f+sin(time*2+i)*.04f)%1f)*size.width
            val at = Offset(x,size.height*(1f-life))
            val shade = if (x<center.x) heroLamp else bossLamp
            val opacity = sin(PI.toFloat()*life).coerceIn(0f,1f)
            val r = s*(.002f+.0011f*(i%3))
            if (near) glow(at,r*5f,shade,.61f*opacity)
            drawCircle(shade.copy(.83f*opacity),r,at)
            drawLine(shade.copy(.39f*opacity),at,at+Offset(-r,r*4),r*.7f)
        }
    }
}
