package io.github.borisbrock.mathkit.ui.graph

import io.github.borisbrock.mathkit.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalDensity
import io.github.borisbrock.mathkit.core.CurveAnalysis
import io.github.borisbrock.mathkit.core.CurvePoint
import io.github.borisbrock.mathkit.core.MathError
import io.github.borisbrock.mathkit.core.PointKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.borisbrock.mathkit.core.Plotter
import io.github.borisbrock.mathkit.core.Ticks
import io.github.borisbrock.mathkit.core.Viewport
import kotlin.math.abs

/** Okabe–Ito colours: distinguishable with the common forms of colour blindness. */
private val CurveColorsLight = listOf(
    Color(0xFF0072B2), Color(0xFFD55E00), Color(0xFF009E73), Color(0xFFCC79A7), Color(0xFFE69F00), Color(0xFF56B4E9),
)
private val CurveColorsDark = listOf(
    Color(0xFF56B4E9), Color(0xFFE69F00), Color(0xFF2EC4A0), Color(0xFFE08FC0), Color(0xFFF0E442), Color(0xFF9DC9F0),
)

@Composable
fun curveColor(index: Int): Color {
    val palette = if (isSystemInDarkTheme()) CurveColorsDark else CurveColorsLight
    return palette[index % palette.size]
}

/**
 * The Graph tab: an always-visible function input at the top, the plotted
 * functions as removable chips below it, and the canvas filling the rest.
 */
@Composable
fun GraphScreen(
    state: GraphUiState,
    onDraftChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Long) -> Unit,
    onEdit: (Long) -> Unit,
    onViewportChange: (Viewport) -> Unit,
    onResetView: () -> Unit,
    onToggleAnalysis: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        FunctionInput(state, onDraftChange, onAdd)
        if (state.entries.isNotEmpty()) FunctionChips(state, onEdit, onRemove)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            GraphCanvas(state, onViewportChange, Modifier.fillMaxSize())
            Row(
                Modifier.align(Alignment.TopEnd).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconToggleButton(checked = state.analyze, onCheckedChange = { onToggleAnalysis() }) {
                    Icon(Icons.Outlined.Insights, contentDescription = stringResource(R.string.graph_analyze))
                }
                FilledTonalIconButton(onClick = onResetView) {
                    Icon(Icons.Outlined.CenterFocusStrong, contentDescription = stringResource(R.string.graph_reset_view))
                }
            }
        }
    }
}

@Composable
private fun FunctionInput(state: GraphUiState, onDraftChange: (String) -> Unit, onAdd: () -> Unit) {
    val error = state.draftError
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = state.draft,
            onValueChange = onDraftChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            label = { Text(stringResource(if (state.editingId != null) R.string.graph_edit_label else R.string.graph_add_label)) },
            placeholder = { Text("y = x^2 − 1") },
            isError = error != null,
            supportingText = if (error != null) {
                { Text(error.text()) }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done, autoCorrectEnabled = false),
            keyboardActions = KeyboardActions(onDone = { onAdd() }),
        )
        FilledTonalIconButton(onClick = onAdd, modifier = Modifier.padding(start = 8.dp)) {
            if (state.editingId != null) {
                Icon(Icons.Outlined.Check, contentDescription = stringResource(R.string.graph_save))
            } else {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.graph_add))
            }
        }
    }
}

@Composable
private fun FunctionChips(state: GraphUiState, onEdit: (Long) -> Unit, onRemove: (Long) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (entry in state.entries) {
            // Tapping a function edits it; only the × removes it.
            InputChip(
                selected = state.editingId == entry.id,
                onClick = { onEdit(entry.id) },
                label = { Text("y = " + entry.function.text) },
                leadingIcon = { Box(Modifier.size(10.dp).background(curveColor(entry.colorIndex), CircleShape)) },
                trailingIcon = {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).clickable(onClickLabel = stringResource(R.string.graph_remove)) { onRemove(entry.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.graph_remove), modifier = Modifier.size(18.dp))
                    }
                },
            )
        }
    }
}

private const val MIN_WIDTH = 1e-6
private const val MAX_WIDTH = 1e7

@Composable
private fun GraphCanvas(state: GraphUiState, onViewportChange: (Viewport) -> Unit, modifier: Modifier = Modifier) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    val vp = if (size.width == 0) null else state.viewport ?: Viewport.standard(size.width.toFloat(), size.height.toFloat())
    val currentVp by rememberUpdatedState(vp)
    val currentSize by rememberUpdatedState(size)
    val textMeasurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val curveColors = state.entries.map { curveColor(it.colorIndex) }

    // Sampling only reruns when the functions, the window or the size change.
    val curves = remember(state.entries, vp, size) {
        if (vp == null) emptyList()
        else state.entries.map { e -> Plotter.sample(e.function::invoke, vp, size.width / 2) }
    }

    // Special points are found in the background, a moment after panning stops.
    val points by produceState(emptyList<GraphPoint>(), state.entries, vp, state.analyze) {
        value = if (!state.analyze || vp == null) emptyList() else {
            delay(150)
            withContext(Dispatchers.Default) { analyse(state.entries, vp) }
        }
    }
    var picked by remember { mutableStateOf<GraphPoint?>(null) }
    // A selection disappears with its point, for example after panning it out of view.
    val selected = picked?.takeIf { it in points }
    val currentPoints by rememberUpdatedState(points)
    val density = LocalDensity.current

    Box(modifier) {
    Canvas(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val v = currentVp ?: return@detectTransformGestures
                    onViewportChange(transform(v, currentSize, centroid, pan, zoom))
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = { p ->
                        val v = currentVp ?: return@detectTapGestures
                        onViewportChange(transform(v, currentSize, p, Offset.Zero, 2f))
                    },
                    onTap = { p ->
                        // Tapping near a marked point selects it; anywhere else clears the selection.
                        val v = currentVp ?: return@detectTapGestures
                        val w = currentSize.width.toFloat()
                        val h = currentSize.height.toFloat()
                        val reach = with(density) { 28.dp.toPx() }
                        picked = currentPoints
                            .map { it to (screen(v, w, h, it.point.x, it.point.y) - p).getDistance() }
                            .filter { it.second <= reach }
                            .minByOrNull { it.second }?.first
                    },
                )
            },
    ) {
        val v = vp ?: return@Canvas
        clipRect {
            drawGrid(v, textMeasurer, colors.outlineVariant, colors.onSurfaceVariant)
            curves.forEachIndexed { i, segments -> drawCurve(v, segments, curveColors[i]) }
            for (gp in points) {
                val c = screen(v, size.width.toFloat(), size.height.toFloat(), gp.point.x, gp.point.y)
                val color = gp.colorIndex?.let { curveColors.getOrNull(state.entries.indexOfFirst { e -> e.colorIndex == it }) } ?: colors.onSurface
                val isSelected = gp == selected
                drawCircle(colors.surface, (if (isSelected) 8 else 6).dp.toPx(), c)
                drawCircle(color, (if (isSelected) 8 else 6).dp.toPx(), c, style = Stroke(width = 2.5.dp.toPx()))
                if (isSelected) drawCircle(color, 3.dp.toPx(), c)
            }
        }
    }
    if (state.analyze && points.isNotEmpty()) {
        PointChips(points, selected, { picked = if (selected == it) null else it }, curveColors, state, Modifier.align(Alignment.BottomStart))
    }
    }
}

/** A special point with the colour of its curve (null for intersections of two curves). */
data class GraphPoint(val point: CurvePoint, val colorIndex: Int?)

private const val MAX_POINTS = 40

private fun analyse(entries: List<GraphEntry>, vp: Viewport): List<GraphPoint> {
    val out = mutableListOf<GraphPoint>()
    for (e in entries) {
        try {
            CurveAnalysis.points(e.function, vp.xMin, vp.xMax).forEach { out += GraphPoint(it, e.colorIndex) }
        } catch (ex: MathError) {
            // A function that cannot be analysed simply gets no markers.
        }
    }
    for (i in entries.indices) for (j in i + 1 until entries.size) {
        try {
            CurveAnalysis.intersections(entries[i].function, entries[j].function, vp.xMin, vp.xMax)
                .forEach { out += GraphPoint(it, null) }
        } catch (ex: MathError) {
            // As above.
        }
    }
    return out.filter { it.point.y in vp.yMin..vp.yMax }.take(MAX_POINTS)
}

private fun screen(v: Viewport, w: Float, h: Float, x: Double, y: Double) =
    Offset(((x - v.xMin) / v.width * w).toFloat(), ((v.yMax - y) / v.height * h).toFloat())

@Composable
private fun pointKindName(k: PointKind): String = stringResource(
    when (k) {
        PointKind.ROOT -> R.string.point_root
        PointKind.Y_INTERCEPT -> R.string.point_y_intercept
        PointKind.MAXIMUM -> R.string.point_maximum
        PointKind.MINIMUM -> R.string.point_minimum
        PointKind.INFLECTION -> R.string.point_inflection
        PointKind.INTERSECTION -> R.string.point_intersection
    }
)

/** The found points as chips along the bottom; the selected one is highlighted on the graph. */
@Composable
private fun PointChips(
    points: List<GraphPoint>,
    selected: GraphPoint?,
    onSelect: (GraphPoint) -> Unit,
    curveColors: List<Color>,
    state: GraphUiState,
    modifier: Modifier = Modifier,
) {
    val sorted = points.sortedWith(compareBy({ it.point.kind.ordinal }, { it.point.x }))
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (gp in sorted) {
            val color = gp.colorIndex?.let { curveColors.getOrNull(state.entries.indexOfFirst { e -> e.colorIndex == it }) }
                ?: MaterialTheme.colorScheme.onSurface
            val p = gp.point
            val text = pointKindName(p.kind) + "  " + if (p.kind == PointKind.ROOT) "x = ${p.xText}" else p.coordinates
            FilterChip(
                selected = gp == selected,
                onClick = { onSelect(gp) },
                label = { Text(text) },
                leadingIcon = { Box(Modifier.size(10.dp).background(color, CircleShape)) },
                colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            )
        }
    }
}

/** Pans by [pan] pixels and zooms by [zoom] around [centroid], keeping the point under the fingers fixed. */
private fun transform(v: Viewport, size: IntSize, centroid: Offset, pan: Offset, zoom: Float): Viewport {
    val w = size.width.toDouble()
    val h = size.height.toDouble()
    val newWidth = (v.width / zoom).coerceIn(MIN_WIDTH, MAX_WIDTH)
    val scale = newWidth / v.width
    val newHeight = v.height * scale
    val fx = centroid.x / w
    val fy = centroid.y / h
    val cx = v.xMin + fx * v.width
    val cy = v.yMax - fy * v.height
    val dx = -pan.x / w * newWidth
    val dy = pan.y / h * newHeight
    val xMin = cx - fx * newWidth + dx
    val yMax = cy + fy * newHeight + dy
    return Viewport(xMin, xMin + newWidth, yMax - newHeight, yMax)
}

private fun DrawScope.toX(v: Viewport, x: Double) = ((x - v.xMin) / v.width * size.width).toFloat()
private fun DrawScope.toY(v: Viewport, y: Double): Float {
    // Clamp far-away points so huge values do not overflow when drawn.
    val py = (v.yMax - y) / v.height * size.height
    return py.coerceIn(-10.0 * size.height, 11.0 * size.height).toFloat()
}

private fun DrawScope.drawGrid(v: Viewport, textMeasurer: TextMeasurer, gridColor: Color, axisColor: Color) {
    val target = (size.width / 90.dp.toPx()).toInt().coerceAtLeast(2)
    val xStep = Ticks.step(v.width, target)
    val yStep = Ticks.step(v.height, (target * size.height / size.width).toInt().coerceAtLeast(2))
    val gridStroke = 1.dp.toPx()
    val labelStyle = TextStyle(color = axisColor, fontSize = 11.sp)

    val xs = Ticks.values(v.xMin, v.xMax, xStep)
    val ys = Ticks.values(v.yMin, v.yMax, yStep)
    for (x in xs) drawLine(gridColor, Offset(toX(v, x), 0f), Offset(toX(v, x), size.height), gridStroke)
    for (y in ys) drawLine(gridColor, Offset(0f, toY(v, y)), Offset(size.width, toY(v, y)), gridStroke)

    // Axes, or the nearest edge when the origin is off screen (labels stay readable).
    val axisStroke = 1.5.dp.toPx()
    val pad = 4.dp.toPx()
    val x0 = toX(v, 0.0)
    val y0 = toY(v, 0.0)
    if (x0 in 0f..size.width) drawLine(axisColor, Offset(x0, 0f), Offset(x0, size.height), axisStroke)
    if (y0 in 0f..size.height) drawLine(axisColor, Offset(0f, y0), Offset(size.width, y0), axisStroke)

    val labelY = y0.coerceIn(pad, size.height - 24.dp.toPx())
    for (x in xs) {
        if (abs(x) < xStep / 2) continue
        val layout = textMeasurer.measure(Ticks.label(x, xStep), labelStyle)
        drawText(layout, topLeft = Offset(toX(v, x) - layout.size.width / 2f, labelY + pad))
    }
    val labelX = x0.coerceIn(pad, size.width - 48.dp.toPx())
    for (y in ys) {
        if (abs(y) < yStep / 2) continue
        val layout = textMeasurer.measure(Ticks.label(y, yStep), labelStyle)
        drawText(layout, topLeft = Offset(labelX + pad, toY(v, y) - layout.size.height / 2f))
    }
}

private fun DrawScope.drawCurve(v: Viewport, segments: List<DoubleArray>, color: Color) {
    val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (seg in segments) {
        val path = Path()
        path.moveTo(toX(v, seg[0]), toY(v, seg[1]))
        var i = 2
        while (i < seg.size) {
            path.lineTo(toX(v, seg[i]), toY(v, seg[i + 1]))
            i += 2
        }
        drawPath(path, color, style = stroke)
    }
}

@Composable
private fun DraftError.text(): String = when (this) {
    is DraftError.Message -> text
    DraftError.TooMany -> stringResource(R.string.graph_too_many, GraphViewModel.MAX_FUNCTIONS)
}
