package it.lumina.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import it.lumina.domain.Activity
import it.lumina.domain.Matching
import it.lumina.domain.SoundEvent

private data class Tile(val left: Boolean, val index: Int)

/** Either column may start a link. Vertical swipes still scroll the lesson and a
 * tap selection survives scrolling to another row with large text. */
@Composable
internal fun MatchingBoard(
    activity: Activity, response: List<String>, onChange: (List<String>) -> Unit, readOnly: Boolean,
    onPair: (Boolean) -> Unit, showPairFeedback: Boolean
) {
    val options = activity.options
    if (options.size < 2 || options.any { it.text.isBlank() || it.match.isBlank() }) {
        Text("Completa le coppie nell’editor per provare l’abbinamento.")
        return
    }
    val board = remember(activity.id, options) { Matching(options, activity.id.hashCode()) }
    val links = remember(board, response) { board.links(response) }
    val reverse = remember(links) { links.entries.associate { it.value to it.key } }
    val bounds = remember(board) { mutableStateMapOf<Tile, Rect>() }
    var selectedTile by remember(board) { mutableStateOf<Tile?>(null) }
    var drag by remember(board) { mutableStateOf<Offset?>(null) }
    var latest by remember(board) { mutableStateOf<Pair<Int, Int>?>(null) }
    val sound = LocalLuminaAudio.current
    val animate = LocalLuminaPreferences.current.animate
    val progress = remember(board) { Animatable(1f) }
    LaunchedEffect(latest, animate) {
        if (animate && latest != null) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(360))
        } else progress.snapTo(1f)
    }
    LaunchedEffect(readOnly) {
        if (readOnly) { selectedTile = null; drag = null }
    }

    val colors = MaterialTheme.colorScheme
    fun correct(term: Int, partner: Int) = options[term].match == options[partner].match
    fun color(term: Int, partner: Int) = when {
        !showPairFeedback -> colors.primary
        correct(term, partner) -> colors.secondary
        else -> colors.error
    }
    fun connect(start: Tile, end: Tile) {
        if (readOnly || start.left == end.left) return
        val term = if (start.left) start.index else end.index
        val partner = if (start.left) end.index else start.index
        selectedTile = null
        if (links[term] == partner) {
            latest = null
            onChange(board.connect(links, term, null))
        } else {
            latest = term to partner
            onChange(board.connect(links, term, partner))
            if (showPairFeedback) onPair(correct(term, partner))
        }
        sound?.event(SoundEvent.SELECT)
    }
    val currentConnect by rememberUpdatedState(::connect)
    val hit = drag?.let { point -> bounds.entries.firstOrNull { it.value.contains(point) }?.key }
    if (!readOnly) Text("Tocca due tessere di colonne diverse o trascina dall’una all’altra. Ripeti il collegamento per scioglierlo.",
        style = MaterialTheme.typography.bodyMedium)

    Box(Modifier.fillMaxWidth().testTag("matching-board")) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (row in board.left.indices) {
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (left in listOf(true, false)) {
                        val index = if (left) board.left[row] else board.right[row]
                        val tile = Tile(left, index)
                        val term = if (left) index else reverse[index]
                        val partner = term?.let { links[it] }
                        val linked = term != null && partner != null
                        val active = tile == selectedTile || (hit == tile && selectedTile?.left != left)
                        val tint = when {
                            active -> colors.primary
                            term != null && partner != null -> color(term, partner)
                            else -> colors.outline
                        }
                        val label = if (left) options[index].text else options[index].match
                        val paired = if (term != null && partner != null) {
                            if (left) options[partner].match else options[term].text
                        } else null
                        val status = when {
                            paired == null -> if (active) "Selezionata" else "Da collegare"
                            !showPairFeedback -> "Collegata a $paired"
                            correct(requireNotNull(term), requireNotNull(partner)) -> "Coppia corretta con $paired"
                            else -> "Ricontrolla il collegamento con $paired"
                        }
                        val shape = MaterialTheme.shapes.medium
                        Box(
                            Modifier.fillMaxHeight().heightIn(min = 60.dp).weight(1f)
                                .testTag(if (left) "match-left-$row" else "match-right-$row")
                                .onGloballyPositioned { coordinates ->
                                    val parent = coordinates.parentLayoutCoordinates ?: return@onGloballyPositioned
                                    val origin = parent.positionInParent() + coordinates.positionInParent()
                                    bounds[tile] = Rect(origin, coordinates.size.toSize())
                                }
                                .clip(shape).background(colors.surface)
                                .background(tint.copy(alpha = if (active) .18f else if (linked) .09f else .025f))
                                .border(if (active) 3.dp else if (linked) 2.dp else 1.dp, tint, shape)
                                .semantics { selected = active; stateDescription = status }
                                .pointerInput(board, readOnly, tile) {
                                    if (!readOnly) detectHorizontalDragGestures(
                                        onDragStart = { selectedTile = tile },
                                        onDragCancel = { selectedTile = null; drag = null },
                                        onDragEnd = {
                                            val release = drag
                                            val destination = bounds.entries.firstOrNull {
                                                it.key.left != tile.left && release != null && it.value.contains(release)
                                            }?.key
                                            drag = null
                                            selectedTile = null
                                            if (destination != null) currentConnect(tile, destination)
                                        }
                                    ) { change, _ ->
                                        change.consume()
                                        bounds[tile]?.let { drag = it.topLeft + change.position }
                                    }
                                }
                                .clickable(enabled = !readOnly, role = Role.Button) {
                                    val first = selectedTile
                                    if (first != null && first.left != left) connect(first, tile)
                                    else selectedTile = tile.takeUnless { first == tile }
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp), contentAlignment = Alignment.Center
                        ) {
                            Text(label, textAlign = TextAlign.Center, color = colors.onSurface,
                                style = if (left) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                        }
                        if (left) Spacer(Modifier.fillMaxWidth(.19f))
                    }
                }
            }
        }
        Canvas(Modifier.matchParentSize()) {
            for ((term, partner) in links) {
                val from = bounds[Tile(true, term)]?.centerRight ?: continue
                val to = bounds[Tile(false, partner)]?.centerLeft ?: continue
                val t = if (latest == (term to partner)) progress.value else 1f
                drawConnection(from, to, color(term, partner), t,
                    if (showPairFeedback) correct(term, partner) else null)
            }
            val start = selectedTile
            val point = drag
            if (start != null && point != null) bounds[start]?.let {
                drawConnection(if (start.left) it.centerRight else it.centerLeft, point, colors.primary, 1f, null)
            }
        }
    }
    val summary = if (showPairFeedback) {
        val right = links.count { (term, partner) -> correct(term, partner) }
        "Coppie corrette · $right/${options.size}" + if (links.size > right) " · Da rivedere ${links.size - right}" else ""
    } else "Coppie collegate · ${links.size}/${options.size}"
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(summary, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.labelLarge)
        if (!readOnly && links.isNotEmpty()) TextButton(onClick = {
            selectedTile = null
            latest = null
            onChange(emptyList())
        }) { Text("Ricomincia") }
    }
}

private fun DrawScope.drawConnection(from: Offset, to: Offset, color: Color, fraction: Float, correct: Boolean?) {
    val middle = (from.x + to.x) / 2f
    val curve = Path().apply {
        moveTo(from.x, from.y)
        cubicTo(middle, from.y, middle, to.y, to.x, to.y)
    }
    val measure = PathMeasure().apply { setPath(curve, false) }
    val length = measure.length * fraction
    val visible = if (fraction >= 1f) curve else Path().also { measure.getSegment(0f, length, it) }
    drawPath(visible, color.copy(alpha = .16f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
    drawPath(visible, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(color, 4.dp.toPx(), to)
    if (fraction in .001f.. .999f) drawCircle(Gold, 4.dp.toPx(), measure.getPosition(length))
    val r = 9.dp.toPx()
    val badge = from + Offset(r * .85f, 0f)
    if (correct == null) drawCircle(color, r * .5f, from)
    else {
        drawCircle(color, r, badge)
        val ink = if (color.luminance() > .4f) Color.Black else Color.White
        fun mark(a: Offset, b: Offset) = drawLine(ink, badge + a * r, badge + b * r, 2.dp.toPx(), StrokeCap.Round)
        if (correct) {
            mark(Offset(-.48f, .05f), Offset(-.14f, .38f))
            mark(Offset(-.14f, .38f), Offset(.52f, -.4f))
        } else {
            mark(Offset(-.38f, -.38f), Offset(.38f, .38f))
            mark(Offset(-.38f, .38f), Offset(.38f, -.38f))
        }
    }
}
