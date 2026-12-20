package it.lumina.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag

/** Shared by the chapter heading and its units. Images belong to the viewport, never to rows. */
internal data class MapScene(val key: String, val art: ArtRegion)

@Composable
internal fun BoxScope.MapPanorama(state: LazyListState, reducedMotion: Boolean) {
    // Recompose only when a chapter enters or leaves the viewport, not on each scroll tick.
    val scenes by remember(state) {
        derivedStateOf {
            state.layoutInfo.visibleItemsInfo.mapNotNull { it.contentType as? MapScene }.distinct()
        }
    }
    Box(Modifier.matchParentSize().clipToBounds().background(Night).testTag("map-panorama")) {
        scenes.forEachIndexed { index, scene ->
            key(scene.key) {
                CinematicArt(
                    scene.art,
                    Modifier.matchParentSize().graphicsLayer {
                        val layout = state.layoutInfo
                        val rows = layout.visibleItemsInfo
                        val first = rows.firstOrNull { it.contentType == scene }
                        val height = (layout.viewportEndOffset - layout.viewportStartOffset).coerceAtLeast(1)
                        val position = ((first?.offset ?: 0) - layout.viewportStartOffset).toFloat() / height
                        // A reversible dissolve tied to the incoming chapter's position.
                        alpha = when {
                            index == 0 -> 1f
                            reducedMotion -> if (position < .5f) 1f else 0f
                            else -> ((.9f - position) / .7f).coerceIn(0f, 1f)
                        }
                        if (!reducedMotion && rows.isNotEmpty()) {
                            val top = rows.first()
                            val bottom = rows.last()
                            // Fractional row positions stay continuous even with multi-line titles.
                            val past = top.index + (-top.offset.toFloat() / top.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val left = layout.totalItemsCount - 1 - bottom.index +
                                ((bottom.offset + bottom.size - layout.viewportEndOffset).toFloat() /
                                    bottom.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val progress = if (past + left > 0) past / (past + left) else .5f
                            scaleX = 1.18f
                            scaleY = 1.18f
                            translationY = (.5f - progress) * size.height * .17f
                        } else {
                            scaleX = 1f
                            scaleY = 1f
                            translationY = 0f
                        }
                    }
                )
            }
        }
        val active=scenes.firstOrNull()?.art
        Ambient(it.lumina.domain.SoundRouting.settings.indexOfFirst { ArtLibrary.setting(it)==active },Modifier.matchParentSize())
        Spacer(Modifier.matchParentSize().background(Night.copy(alpha = .4f)))
    }
}
