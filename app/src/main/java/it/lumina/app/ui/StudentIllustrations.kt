package it.lumina.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import it.lumina.domain.*
import kotlin.math.*

@Composable
internal fun showStudentArt(): Boolean {
    val p = LocalLuminaPreferences.current
    return !p.highContrast && !p.focus
}

/** A single illustrated frontispiece. Text stays in a shaded region as the layout narrows. */
@Composable
internal fun JourneyPortrait(
    title: String, subtitle: String, caption: String, setting: String?,
    guardian: Guardian, stage: Int, companion: Boolean = false, aura: Boolean = false
) {
    if (!showStudentArt()) {
        SectionTitle(title, "$caption\n$subtitle")
        return
    }
    val shape = RoundedCornerShape(18.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().clip(shape).border(1.dp, Brass, shape)) {
        val compact = maxWidth < 430.dp * LocalDensity.current.fontScale
        val minimum = if (companion) 310.dp else 216.dp
        val width = if (companion) 150.dp else 96.dp
        Landscape(Modifier.matchParentSize(), setting)
        Ambient(ArtLibrary.settings.indexOf(setting.orEmpty()).takeIf { it >= 0 } ?: 8, Modifier.matchParentSize())
        Spacer(Modifier.matchParentSize().background(Brush.horizontalGradient(
            0f to Night.copy(alpha = .96f), .55f to Night.copy(alpha = .78f),
            1f to Night.copy(alpha = if (compact) .71f else .12f)
        )))
        Row(Modifier.fillMaxWidth().heightIn(min = minimum).padding(if (compact) 18.dp else 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (compact && companion) GuardianArt(guardian, Modifier.width(102.dp).height(204.dp), stage)
                Text(caption, color = Gold, style = MaterialTheme.typography.labelLarge)
                Text(title, color = Color.White, style = MaterialTheme.typography.headlineLarge)
                HorizontalDivider(Modifier.width(68.dp), 2.dp, Brass)
                Text(subtitle, color = Parchment, style = MaterialTheme.typography.bodyLarge)
            }
            if (!compact) {
                Box(contentAlignment = Alignment.Center) {
                    GuardianArt(guardian, Modifier.width(width).height(width * 2), stage)
                    if (aura) Magic(Gold, stage, Modifier.matchParentSize())
                }
            }
        }
    }
}

/** Real mission progress travels around a medal. Text remains available next to it. */
@Composable
internal fun MissionMedal(objective: MissionObjective, fraction: Float, rewarded: Boolean) {
    if (!showStudentArt()) return
    val seal = when (objective) {
        MissionObjective.ACTIVITIES -> 1
        MissionObjective.CORRECT -> 2
        MissionObjective.GRADED -> 0
        MissionObjective.UNITS -> 5
        MissionObjective.REFLECTIONS -> 6
        MissionObjective.REVIEWS -> 4
    }
    Box(Modifier.size(88.dp).background(Night, CircleShape), contentAlignment = Alignment.Center) {
        CinematicArt(badgeArt(if (rewarded) 9 else seal), Modifier.size(66.dp).clip(CircleShape))
        val rim = if (rewarded) Gold else Color(0xFF85D8B1)
        Canvas(Modifier.size(78.dp)) {
            drawCircle(Brass.copy(alpha = .37f), style = Stroke(2.dp.toPx()))
            drawArc(rim, -90f, fraction.coerceIn(0f, 1f) * 360f, false, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Stitched binding and central crease are decorative, entirely outside the text margins. */
@Composable
internal fun BoundPage(modifier: Modifier = Modifier, bookmark: Color = Brass, content: @Composable ColumnScope.() -> Unit) {
    val illustrated = showStudentArt()
    val p = LocalLuminaPreferences.current
    val edge = if (p.dark) Color(0xff29190d) else Color(0xffc7a364)
    Surface(modifier.fillMaxWidth(), shape = PaperShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (illustrated) 4.dp else 0.dp) {
        Box(Modifier.manuscript()) {
            if (illustrated) Canvas(Modifier.matchParentSize()) {
                val spine = 15.dp.toPx()
                drawRect(Brush.horizontalGradient(listOf(edge, Color.Transparent, edge.copy(alpha = .54f), Color.Transparent), endX = spine * 2.4f))
                drawLine(bookmark, Offset(spine, 0f), Offset(spine, size.height), 2.dp.toPx())
                val step = 18.dp.toPx()
                for (n in 0 until (size.height / step).toInt()) {
                    val y = (n + .5f) * step
                    drawLine(bookmark, Offset(spine * .35f, y), Offset(spine * .85f, y), 1.4.dp.toPx(), cap = StrokeCap.Round)
                }
                val edgeX = size.width - 22.dp.toPx()
                val b = 8.dp.toPx()
                drawPath(Path().apply {
                    moveTo(edgeX - b, 0f); lineTo(edgeX + b, 0f); lineTo(edgeX + b, b * 3.8f)
                    lineTo(edgeX, b * 3f); lineTo(edgeX - b, b * 3.8f); close()
                }, bookmark)
            }
            Column(Modifier.fillMaxWidth().padding(start = if (illustrated) 36.dp else 18.dp,
                end = if (illustrated) 38.dp else 18.dp, top = 20.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
internal fun MeritSeal(index: Int, obtained: Boolean, large: Boolean = false) {
    val dimension = if (large) 184.dp else 126.dp
    val ring = if (obtained) Gold else Color(0xFFA3A9A3)
    Box(Modifier.size(dimension).background(Night, CircleShape), contentAlignment = Alignment.Center) {
        CinematicArt(badgeArt(index), Modifier.fillMaxSize(.88f).clip(CircleShape))
        if (!obtained) Spacer(Modifier.fillMaxSize(.88f).background(Night.copy(alpha = .48f), CircleShape))
        Canvas(Modifier.matchParentSize()) {
            val r = size.minDimension / 2
            drawCircle(ring, r * .98f, style = Stroke(1.dp.toPx()))
            drawCircle(ring.copy(alpha = .66f), r * .88f, style = Stroke(1.dp.toPx()))
            repeat(32) { n ->
                val angle = (PI * n / 16).toFloat()
                drawCircle(ring, if (n % 4 == 0) 2.dp.toPx() else .72.dp.toPx(),
                    center + Offset(cos(angle), sin(angle)) * (r * .93f))
            }
        }
    }
}

/** Legend and bars use the same order as the four compass points, clockwise from north. */
@Composable
internal fun GuardianCompass(stats: List<Pair<String, Int>>, bonus: List<Int>) {
    val colors = listOf(Color(0xFFCEA7FF), Color(0xFFFFB871), Color(0xFF76CBFF), Color(0xFF7BD5AC))
    val illustrated = showStudentArt()
    val bars: @Composable () -> Unit = {
        stats.forEachIndexed { index, (name, value) ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (illustrated) {
                        Spacer(Modifier.size(14.dp).background(colors[index], CircleShape).border(1.dp, Night, CircleShape))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(name, style = MaterialTheme.typography.titleMedium)
                }
                Text("$value + ${bonus[index]} = ${value + bonus[index]} punti", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress = { (value % 100) / 100f }, modifier = Modifier.fillMaxWidth(),
                    color = if (illustrated) lerp(colors[index], Night, if (LocalLuminaPreferences.current.dark) .04f else .45f)
                        else MaterialTheme.colorScheme.primary)
            }
        }
    }
    if (!illustrated) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) { bars() }
        return
    }
    val radar: @Composable () -> Unit = {
        Canvas(Modifier.size(236.dp).background(Brush.radialGradient(listOf(Color(0xFF354D5B), Night)), CircleShape)
            .semantics { contentDescription = stats.joinToString { "${it.first}, ${it.second % 100} su 100 verso il prossimo traguardo" } }) {
            val radius = size.minDimension * .385f
            val axes = listOf(Offset(0f,-1f), Offset(1f,0f), Offset(0f,1f), Offset(-1f,0f))
            fun polygon(r: (Int) -> Float) = Path().apply {
                axes.forEachIndexed { i, dir ->
                    val pt = center + dir * (radius * r(i))
                    if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                }
                close()
            }
            drawCircle(Brass, radius * 1.25f, style = Stroke(1.dp.toPx()))
            repeat(4) { i ->
                drawPath(polygon { (i + 1) / 4f }, Gold.copy(alpha = .39f), style = Stroke(1.dp.toPx()))
                drawLine(Gold.copy(alpha = .45f), center, center + axes[i] * radius, 1.dp.toPx())
                drawCircle(colors[i], 6.dp.toPx(), center + axes[i] * (radius * 1.12f))
            }
            val outline = polygon { (stats[it].second % 100) / 100f }
            drawPath(outline, Brush.horizontalGradient(listOf(colors[3], colors[2])), alpha = .5f)
            drawPath(outline, Parchment, style = Stroke(2.dp.toPx()))
            drawCircle(Gold, 3.dp.toPx())
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth > 550.dp * LocalDensity.current.fontScale) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                radar()
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { bars() }
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                radar()
                bars()
            }
        }
    }
}
