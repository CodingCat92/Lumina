package it.lumina.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp

internal val PaperShape = RoundedCornerShape(6.dp, 3.dp, 7.dp, 4.dp)

/**
 * The fibre sample repeats in mirrored tiles. Ink lines and edge shading use physical
 * insets so stretching a sheet for a long explanation never stretches the ornament.
 * side = -1 or +1 for facing pages, 0 for an individual leaf.
 */
@Composable
internal fun Modifier.manuscript(side: Int = 0, illuminated: Boolean = false): Modifier {
    val p = LocalLuminaPreferences.current
    if (p.highContrast || p.focus) return background(MaterialTheme.colorScheme.surface)
    val ground = if (p.dark) Color(0xff30211a) else Color(0xfff9e9c9)
    val ink = if (p.dark) Color(0xffdcae67) else Color(0xff80501e)
    val shade = if (p.dark) Color(0xff0c0705) else Color(0xff683708)
    return background(ground).bookGrain().drawWithCache {
        val spread = minOf(29.dp.toPx(), size.minDimension / 4f)
        val dark = shade.copy(alpha = if (p.dark) .56f else .32f)
        val fade = shade.copy(alpha = 0f)
        val edge = Brush.horizontalGradient(listOf(dark,fade), endX = spread)
        val foot = Brush.verticalGradient(listOf(dark,fade), endY = spread * .72f)
        val gutter = Brush.horizontalGradient(
            0f to shade.copy(alpha=.62f), .22f to shade.copy(alpha=.21f),
            .67f to Gold.copy(alpha=.13f), 1f to fade, endX = spread*1.35f
        )
        val hair = .8.dp.toPx()
        val margin = (if (illuminated) 12.dp else 6.dp).toPx()
        val tip = (if (illuminated) 3.dp else 1.65.dp).toPx()
        // The large marginal corner drawing is limited to the book with 30dp margins.
        val corner = Path().apply {
            moveTo(-tip,0f); lineTo(0f,-tip); lineTo(tip,0f); lineTo(0f,tip); close()
            if (illuminated) {
                val u = 1.dp.toPx()
                moveTo(0f,36*u)
                cubicTo(4*u,13*u,11*u,5*u,36*u,0f)
                cubicTo(15*u,7*u,6*u,14*u,0f,36*u)
                moveTo(8*u,8*u); quadraticTo(14*u,2*u,22*u,5*u)
                quadraticTo(16*u,8*u,8*u,8*u)
                moveTo(8*u,8*u); quadraticTo(2*u,14*u,5*u,22*u)
                quadraticTo(8*u,16*u,8*u,8*u)
            }
        }
        onDrawBehind {
            if (size.minDimension > 4f*margin) {
                for (mx in listOf(1f,-1f)) {
                    scale(mx,1f,center) {
                        drawRect(if (side*mx>0) gutter else edge)
                        for (my in listOf(1f,-1f)) scale(1f,my,center) {
                            if (mx > 0) drawRect(foot)
                            drawContext.canvas.save()
                            drawContext.canvas.translate(margin,margin)
                            drawPath(corner,ink)
                            if (illuminated) drawCircle(ink,tip*.6f,Offset(0f,43.dp.toPx()))
                            drawContext.canvas.restore()
                        }
                    }
                }
                drawRect(ink.copy(alpha=.48f),Offset(margin,margin),
                    Size(size.width-2*margin,size.height-2*margin),style=Stroke(hair))
                if (illuminated) {
                    for (y in listOf(margin+tip,size.height-margin-tip)) {
                        drawLine(ink.copy(alpha=.46f),Offset(margin,y),Offset(size.width-margin,y),hair)
                    }
                }
            }
        }
    }
}

/** Retain Material's dialog sizing, dismissal behaviour, buttons and semantics. */
@Composable
internal fun ManuscriptDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest=onDismissRequest, confirmButton=confirmButton, dismissButton=dismissButton,
        title=title, text=text, shape=PaperShape, containerColor=Color.Transparent,
        modifier=Modifier.clip(PaperShape).manuscript()
    )
}
