package it.lumina.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import it.lumina.app.R
import it.lumina.domain.Treasure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.*

// Each sheet has one column for each object in the same row of the artist's 4 x 3 layout.
// Keep inventory IDs and serialized inventories independent of visual layout.
internal val collectionSheets = intArrayOf(
    R.drawable.treasury_0, R.drawable.treasury_1, R.drawable.treasury_2, R.drawable.treasury_3,
    R.drawable.treasury_4, R.drawable.treasury_5, R.drawable.treasury_6, R.drawable.treasury_7,
    R.drawable.treasury_8, R.drawable.treasury_9
)
internal fun treasureArt(item: Treasure) = ArtRegion(collectionSheets[item.collection], 4, 3, item.shape)
internal fun chestArt(rank: Int, open: Boolean = false) =
    if (open) ArtRegion(R.drawable.open_vault, 3, 2, rank) else ArtLibrary.crypt(rank)
internal val forgeArt = ArtRegion(R.drawable.forge_world)
internal fun badgeArt(index: Int) = ArtRegion(R.drawable.medallions, 4, 3, index)
internal fun spellArt(index: Int) = ArtRegion(R.drawable.incantations, 4, 3, index)

/** Decorative light is local to the stone. No background rectangle is drawn behind it. */
@Composable internal fun LuminaSeal(modifier: Modifier = Modifier) {
    val p = LocalLuminaPreferences.current
    val lit = p.effects
    val time = phase(7200, lit)
    Box(modifier.testTag("lumina-seal"), contentAlignment = Alignment.Center) {
        if (lit) Canvas(Modifier.matchParentSize()) {
            val r = size.minDimension * .66f
            val opacity = .26f + .11f * cos(2 * PI.toFloat() * time.value)
            drawCircle(Brush.radialGradient(listOf(Color(0xffcb77ff).copy(alpha=opacity), Color.Transparent), center, r), r)
        }
        CinematicArt(ArtLibrary.emblem, Modifier.matchParentSize(), fit = true, placeholder = Color.Transparent)
        if (lit) Canvas(Modifier.matchParentSize()) {
            val t = (time.value * 4f).coerceIn(0f,1f)
            if(t>.001f && t<.999f) {
                val point = Offset(size.width * (.3f + .2f*t), size.height * (.60f - .43f*t))
                val r = size.minDimension * .11f * sin(t*PI.toFloat())
                drawCircle(Brush.radialGradient(listOf(Color.White,Color.Transparent),point,r),r,point)
            }
        }
    }
}

/** Decode the four material samples once per theme, share them across all visible cards. */
private val LocalGrains = staticCompositionLocalOf { emptyList<ImageBitmap>() }
@Composable internal fun PaintedSurfaces(enabled: Boolean, content: @Composable () -> Unit) {
    val res = LocalContext.current.resources
    val sheets by produceState<List<ImageBitmap>>(emptyList(), res, enabled) {
        value = if(!enabled) emptyList() else withContext(Dispatchers.IO) {
            (0..3).map { ArtBitmaps.load(res,ArtRegion(R.drawable.materials,2,2,it),192).asImageBitmap() }
        }
    }
    CompositionLocalProvider(LocalGrains provides if(enabled) sheets else emptyList(),content=content)
}

@Composable internal fun Modifier.bookGrain(action: Boolean = false): Modifier {
    val prefs = LocalLuminaPreferences.current
    val which = if (action) (if(prefs.dark) 3 else 2) else (if(prefs.dark) 1 else 0)
    val grain = LocalGrains.current.getOrNull(which) ?: return this
    return drawWithCache {
        val surface = ShaderBrush(ImageShader(grain, TileMode.Mirror, TileMode.Mirror))
        val light = Brush.horizontalGradient(listOf(Color.Transparent,Gold.copy(alpha=.68f),Color.Transparent))
        onDrawBehind {
            drawRect(surface,alpha=if(action) .38f else if(prefs.dark) .33f else .31f)
            drawLine(light,Offset.Zero,Offset(size.width,0f),2.dp.toPx())
        }
    }
}
