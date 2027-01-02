package it.lumina.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import it.lumina.domain.Guardian
import kotlin.math.*

private val ultimateNames = mapOf(
    Guardian.FENN to listOf("Cometa di fuoco", "Tre code ardenti", "Sole delle nove code"),
    Guardian.DRAKO to listOf("Lancia di ametista", "Ventaglio di cristalli", "Corona di Vaelthar"),
    Guardian.NYX to listOf("Falce di luna", "Costellazione d’argento", "Pioggia di stelle"),
    Guardian.MILO to listOf("Germoglio incantato", "Abbraccio dei rovi", "Foresta d’oro"),
    Guardian.NAMI to listOf("Onda di sorgente", "Correnti gemelle", "Vortice delle maree")
)

internal fun ultimateName(guardian: Guardian, stage: Int) = ultimateNames.getValue(guardian)[stage.coerceIn(1,3)-1]

internal fun guardianLightForDuel(guardian: Guardian) = when (guardian) {
    Guardian.FENN -> Color(0xffff9039)
    Guardian.DRAKO -> Color(0xffcc88ff)
    Guardian.NYX -> Color(0xff94bcff)
    Guardian.MILO -> Color(0xff93e975)
    Guardian.NAMI -> Color(0xff5feff8)
}

internal const val TAU = 6.2831855f
internal fun Float.duelPart(a: Float, b: Float) = ((this-a)/(b-a)).coerceIn(0f,1f)
private fun Float.smooth() = this*this*(3f-2f*this)
internal fun Float.pulse(a: Float, peak: Float, b: Float) =
    duelPart(a,peak).smooth()*(1f-duelPart(peak,b).smooth())

private fun unit(angle: Float) = Offset(cos(angle),sin(angle))

// Reuse a single shader per light on the UI thread, changing the local transform.
// Neither particle count nor frame rate grows the cache.
private val lamps = object : android.util.LruCache<Color, Brush>(40) {
    override fun create(key: Color) = Brush.radialGradient(
        0f to key, .24f to key.copy(.72f), .55f to key.copy(.23f), 1f to key.copy(0f),
        center=Offset.Zero, radius=100f
    )
}

internal fun DrawScope.glow(
    at: Offset, radius: Float, lamp: Color, strength: Float, ratio: Float = 1f
) {
    if (radius <= 0f || strength <= 0f) return
    withTransform({
        translate(at.x,at.y)
        scale(radius*.01f,radius*.01f*ratio,Offset.Zero)
    }) {
        drawCircle(lamps.get(lamp),100f,Offset.Zero,alpha=strength.coerceAtMost(1f))
    }
}

private fun DrawScope.shard(p: Offset, length: Float, angle: Float, ink: Color, a: Float) {
    val along = unit(angle)*length
    val across = Offset(-along.y,along.x)*.26f
    val tip = p + along
    val foot = p - along*.53f
    val left = p - across
    val right = p + across
    val path = Path().apply {
        moveTo(tip.x,tip.y)
        lineTo(left.x,left.y)
        lineTo(foot.x,foot.y)
        lineTo(right.x,right.y)
        close()
    }
    drawPath(path,Brush.linearGradient(listOf(Color.White,ink,Color(0xff322475)),left,right),alpha=a)
    drawLine(Color.White.copy(.91f*a),tip,foot,length*.057f)
}

/** The two higher phases carry a rotating broken seal, then a second ring of crystal teeth. */
internal fun DrawScope.orbit(p: Offset, r: Float, lamp: Color, tier: Int, time: Float, a: Float = 1f) {
    val segments = 3 + tier
    repeat(segments) { i ->
        val angle = i*TAU/segments + time
        val at = p + unit(angle)*r
        drawArc(lamp.copy(.64f*a),angle*57.296f+6f,360f/segments-13f,false,
            p-Offset(r,r),Size(r*2,r*2),style=Stroke(r*.009f))
        shard(at,r*.062f,angle,lamp,a)
        if (tier == 3) {
            val inner = p + unit(angle-2f*time)*r*.91f
            shard(inner,r*.114f,angle-2f*time,lamp,.8f*a)
            glow(inner,r*.14f,lamp,.55f*a)
        }
    }
}

private fun DrawScope.star(at: Offset, r: Float, ink: Color, a: Float) {
    glow(at,r*1.8f,ink,a)
    drawLine(ink.copy(a),at-Offset(r,0f),at+Offset(r,0f),r*.13f)
    drawLine(Color.White.copy(a),at-Offset(0f,r),at+Offset(0f,r),r*.11f)
    drawCircle(Color.White.copy(a),r*.22f,at)
}

private enum class SpellElement { FIRE, CRYSTAL, MOON, LEAF, TIDE, STORM, ECLIPSE }

// In the same order as Treasury.spells. The equipped spell drives ordinary strikes.
// Ultimates instead use the active form and element of the guardian.
private val incantations = listOf(
    SpellElement.STORM to Color(0xffffce72), SpellElement.FIRE to Color(0xffff7e36),
    SpellElement.CRYSTAL to Color(0xffcb97ff), SpellElement.ECLIPSE to Color(0xffa4efff),
    SpellElement.LEAF to Color(0xff95ef7d), SpellElement.TIDE to Color(0xff5feff8),
    SpellElement.MOON to Color(0xffffe798), SpellElement.STORM to Color(0xffacb9ff),
    SpellElement.CRYSTAL to Color(0xffffae53), SpellElement.TIDE to Color(0xffef92ff)
)
private fun incantationFor(id: Int) = incantations.getOrNull(id) ?: incantations.first()
internal fun spellLightForDuel(id: Int) = incantationFor(id).second

private fun elementFor(guardian: Guardian) = when (guardian) {
    Guardian.FENN -> SpellElement.FIRE
    Guardian.DRAKO -> SpellElement.CRYSTAL
    Guardian.NYX -> SpellElement.MOON
    Guardian.MILO -> SpellElement.LEAF
    Guardian.NAMI -> SpellElement.TIDE
}

private fun elementFor(index: Int) = when(index) {
    0,10 -> SpellElement.FIRE
    2 -> SpellElement.LEAF
    3,6 -> SpellElement.CRYSTAL
    4,11 -> SpellElement.STORM
    5 -> SpellElement.TIDE
    7,9 -> SpellElement.MOON
    else -> SpellElement.ECLIPSE
}

/** One timeline for charge, flight, contact and fallout. Track both ends of a moving
 * stroke so that the tail catches up with the head at impact, even on a missed frame. */
internal fun DrawScope.castSpell(
    guardian: Guardian, stage: Int, index: Int, phase: Int, move: DuelMove, incantation: Int,
    from: Offset, target: Offset, floor: Float, s: Float, t: Float,
    lamp: Color, quiet: Boolean, particles: Boolean
) {
    val ultimate = move == DuelMove.ULTIMATE
    val offensive = move == DuelMove.STRIKE || ultimate
    val tier = if(ultimate) stage else if(offensive) 0 else phase
    val element = when {
        ultimate -> elementFor(guardian)
        offensive -> incantationFor(incantation).first
        else -> elementFor(index)
    }
    val charge = t.pulse(.015f,.25f,.39f)
    val opacity = if(quiet) .58f else 1f
    if (charge > 0f) {
        val r = s*(.096f+.024f*tier)
        glow(from,r*2.35f,lamp,.75f*charge*opacity)
        if (!quiet) star(from,r*.66f,lamp,charge)
        if (ultimate || tier > 1) orbit(from,r*(1.28f-.5f*charge),lamp,tier,TAU*t,charge*opacity)
        if (particles) repeat(15) { i ->
            val u = t.duelPart(.01f,.31f)
            val direction = unit(2.4f*i+u*1.4f)
            val distance = r*(1f-u)*(.8f+i%4*.25f)
            drawLine(lamp.copy(charge*.72f),from+direction*distance,from+direction*(distance+r*.17f),s*.004f)
        }
    }
    val head = t.duelPart(.255f,.607f)
    val tail = t.duelPart(if (ultimate) .46f else .39f,.724f)
    val power = t.pulse(.23f,.405f,.765f)*opacity
    if (head > tail && power > 0f) {
        val count = when {
            tier == 0 -> 1
            element == SpellElement.FIRE && ultimate -> when(tier) { 3 -> 9; 2 -> 3; else -> 1 }
            element == SpellElement.CRYSTAL -> 2*tier-1
            else -> tier
        }
        repeat(count) { i ->
            val spread = i-(count-1)*.5f
            val offset = spread/max(1f,(count-1)*.5f)
            val width = s*(if (ultimate) .023f else .016f)*(if (count > 3) .58f else 1f)
            fun sample(u: Float): Offset {
                val arch = sin(u*TAU*.5f)
                val wave = sin(TAU*(u*1.65f-t)+2.4f*i)
                val dy = when(element) {
                    SpellElement.FIRE -> offset*.26f + .043f*wave
                    SpellElement.TIDE -> .12f*sin(TAU*(u-t)+i*TAU/count)
                    SpellElement.STORM -> .16f*offset + .053f*sin(67f*u+2f*i) + .038f*sin(39f*u)
                    SpellElement.MOON -> -.15f+.17f*offset
                    SpellElement.CRYSTAL -> .23f*offset
                    SpellElement.LEAF -> .18f+.13f*offset+.053f*wave
                    SpellElement.ECLIPSE -> .13f*wave+.08f*offset
                }
                return from+(target-from)*u+Offset(0f,s*arch*dy)
            }
            val path = Path()
            val n = if (element == SpellElement.STORM) 35 else 19
            for (j in 0..n) {
                val pos = sample(tail+(head-tail)*j/n)
                if (j == 0) path.moveTo(pos.x,pos.y) else path.lineTo(pos.x,pos.y)
            }
            val ink = if (element == SpellElement.LEAF && tier == 3) Gold else lamp
            drawPath(path,ink.copy(.18f*power),style=Stroke(width*3.4f,cap=StrokeCap.Round))
            drawPath(path,ink.copy(.87f*power),style=Stroke(width,cap=StrokeCap.Round))
            drawPath(path,Color.White.copy(.86f*power),style=Stroke(width*.27f,cap=StrokeCap.Round))
            val p = sample(head)
            val r = s*(.045f+tier*.009f)
            glow(p,r*2.2f,ink,power)
            if (i == 0 && !quiet) glow(Offset(p.x,floor),r*3.3f,ink,.68f*power,.17f)
            when(element) {
                SpellElement.CRYSTAL -> shard(p,r*1.56f,if(offensive) 0f else TAU*.5f,ink,power)
                SpellElement.MOON -> {
                    val start = if (offensive) -70f else 110f
                    drawArc(ink.copy(power),start,140f,false,p-Offset(r,r),Size(2*r,2*r),
                        style=Stroke(r*.31f,cap=StrokeCap.Round))
                    for (j in 1..4) star(sample(tail+(head-tail)*j*.2f),r*.42f,ink,power)
                }
                SpellElement.LEAF -> repeat(8) { j ->
                    val leaf = sample(tail+(head-tail)*j*.125f)
                    rotate(if (j%2 == 0) -44f else 48f,leaf) {
                        drawOval(ink.copy(.95f*power),leaf-Offset(0f,r*.17f),Size(r*.85f,r*.34f))
                    }
                }
                SpellElement.ECLIPSE -> {
                    drawCircle(Color(0xff120624).copy(power),r,p)
                    drawCircle(ink.copy(power),r,p,style=Stroke(r*.14f))
                }
                SpellElement.TIDE -> {
                    drawCircle(ink.copy(power),r,p,style=Stroke(r*.085f))
                    drawCircle(Color.White.copy(power),.16f*r,p-Offset(.39f*r,.37f*r))
                }
                else -> star(p,r,ink,power)
            }
        }
    }
    if (move == DuelMove.BLOCK) {
        val shield = t.pulse(.23f,.51f,.88f)*opacity
        val r = s*.34f
        val p = target-Offset(r*.2f,0f)
        scale(.32f,1f,p) {
            drawCircle(Color(0xff48cde3).copy(.41f*shield),r,p)
            drawCircle(Color(0xffbcfbff).copy(shield),r,p,style=Stroke(s*.013f))
            orbit(p,.81f*r,Color(0xff8ff8ff),2,t*TAU,shield)
        }
    }
    if (t <= .565f || move == DuelMove.DODGE) return
    val at = if(move == DuelMove.BLOCK) target else target + Offset(if(offensive) .025f*s else -.025f*s,0f)
    val u = t.duelPart(.58f,1f)
    val hit = t.pulse(.565f,.656f,.99f)*opacity
    val r = s*(.2f+.054f*tier)
    if (!quiet) {
        glow(at,r*1.17f,lamp,hit*.67f)
        glow(Offset(at.x,floor),r*1.33f,lamp,hit*.72f,.2f)
    }
    drawCircle(lamp.copy(.85f*hit),r*(1.1f-(1f-u)*(1f-u)),at,style=Stroke(.009f*s))
    if (ultimate || (!offensive && phase >= 2 && move != DuelMove.BLOCK)) {
        aftermath(element,at,floor,r,tier,u,hit,lamp)
    }
    if (particles) repeat(10+tier*5) { i ->
        val velocity = unit(i*2.39996f)*r*(.58f+.15f*(i%7))
        val dot = at + velocity*u + Offset(0f,.59f*r*u*u)
        drawLine(lamp.copy(hit),dot,dot-velocity*.096f,s*(.0028f+.0013f*(i%3)),StrokeCap.Round)
    }
}

/** Different silhouettes remain legible on a small tablet even with particles switched off. */
private fun DrawScope.aftermath(
    element: SpellElement, at: Offset, floor: Float, r: Float, tier: Int, u: Float, a: Float, ink: Color
) {
    val rise = u.duelPart(0f,.46f).smooth()
    when (element) {
        SpellElement.CRYSTAL -> repeat(tier*2+1) { i ->
            val f = (i-tier)/tier.toFloat()
            val foot = Offset(at.x+f*r*.57f,floor)
            val height = r*(1f-.52f*abs(f))*rise
            val angle = -TAU*.25f+f*.42f
            if (height>.01f) shard(foot+unit(angle)*height*.52f,height,angle,ink,a)
        }
        SpellElement.MOON -> {
            var last: Offset? = null
            repeat(tier*3+1) { i ->
                val p = at + unit(i*2.4f)*r*(.38f+.25f*(i%3))
                val q = if (tier == 3) p + Offset(.39f*r,-1.23f*r)*(1f-rise) else p
                if (tier == 2) last?.let { drawLine(ink.copy(.8f*a),it,q,r*.014f) }
                if (tier == 3) drawLine(ink.copy(.66f*a),q,q+Offset(.1f*r,-.32f*r),r*.025f)
                star(q,r*.172f,ink,a)
                last = q
            }
        }
        SpellElement.LEAF -> repeat(tier*2+1) { i ->
            val root = Offset(at.x+(i-tier)*r*.21f,floor)
            val stem = r*(.92f+cos(i*4.3f)*.39f)*rise
            var point = root
            for (j in 1..8) {
                val tip = root + Offset(sin(j*.65f+i*2f)*r*.12f,-stem*j/8f)
                drawLine(ink.copy(a),point,tip,r*.024f,StrokeCap.Round)
                rotate(if(j%2 == 0) -34f else -136f,tip) {
                    drawOval((if(tier==3) Gold else ink).copy(a),tip,Size(r*.168f,r*.06f))
                }
                point = tip
            }
            if (tier == 3) star(point,r*.16f,Gold,a)
        }
        SpellElement.TIDE -> repeat(tier*2) { i ->
            val radius = r*(.54f+.08f*i)*rise
            val p = at + Offset(0f,(i-tier+.5f)*r*.37f)
            val box = p - Offset(radius,radius*.27f)
            drawArc(ink.copy(a),u*540f+90*i,266f,false,box,Size(2f*radius,.54f*radius),
                style=Stroke(r*.064f,cap=StrokeCap.Round))
        }
        SpellElement.FIRE -> {
            val rays = when(tier) { 1 -> 5; 2 -> 7; else -> 9 }
            repeat(rays) { i ->
                val radius = r*(.47f+.12f*(i%5))*rise
                val p = at + unit(i*TAU/rays+u)*radius*.48f
                drawArc(ink.copy(.87f*a),360f*i/rays+u*57f,93f,false,
                    p-Offset(radius,radius)*.5f,Size(radius,radius),style=Stroke(.076f*r,cap=StrokeCap.Round))
            }
        }
        SpellElement.ECLIPSE, SpellElement.STORM -> orbit(at,r*(.42f+.57f*rise),ink,tier,TAU*u,a)
    }
}
