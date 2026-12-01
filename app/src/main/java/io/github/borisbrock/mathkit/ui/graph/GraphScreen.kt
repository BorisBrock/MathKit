package io.github.borisbrock.mathkit.ui.graph

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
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
import androidx.compose.ui.text.style.TextAlign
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
 * The Graph tab: a full-screen canvas, with the function list in a bottom
 * sheet that you pull up when you need it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GraphScreen(
    state: GraphUiState,
    onDraftChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Long) -> Unit,
    onViewportChange: (Viewport) -> Unit,
    onResetView: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetScaffoldState()
    BottomSheetScaffold(
        scaffoldState = sheetState,
        sheetPeekHeight = 96.dp,
        sheetContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        containerColor = MaterialTheme.colorScheme.background,
        sheetContent = { FunctionList(state, onDraftChange, onAdd, onRemove) },
        modifier = modifier,
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            GraphCanvas(state, onViewportChange, Modifier.fillMaxSize())
            Row(
                Modifier.align(Alignment.TopEnd).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Radians",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 8.dp),
                )
                FilledTonalIconButton(onClick = onResetView) {
                    Icon(Icons.Outlined.CenterFocusStrong, contentDescription = "Reset view")
                }
            }
            if (state.entries.isEmpty()) {
                Text(
                    "Type a function below, or tap Graph on a result.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 72.dp, start = 32.dp, end = 32.dp)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f))
                        .padding(8.dp),
                )
            }
        }
    }
}

@Composable
private fun FunctionList(
    state: GraphUiState,
    onDraftChange: (String) -> Unit,
    onAdd: () -> Unit,
    onRemove: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp).imePadding(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            if (state.entries.isEmpty()) "Functions" else "Functions (${state.entries.size})",
            style = MaterialTheme.typography.titleMedium,
        )
        for (entry in state.entries) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).background(curveColor(entry.colorIndex), CircleShape))
                Spacer(Modifier.width(12.dp))
                Text("y = " + entry.function.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = { onRemove(entry.id) }) {
                    Icon(Icons.Outlined.Close, contentDescription = "Remove ${entry.function.text}")
                }
            }
        }
        val error = state.draftError
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = state.draft,
                onValueChange = onDraftChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("y = x^2 − 1") },
                isError = state.draftError != null,
                supportingText = if (error != null) {
                    { Text(error) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done, autoCorrectEnabled = false),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
            )
            IconButton(onClick = onAdd) {
                Icon(Icons.Outlined.Add, contentDescription = "Add function", tint = colors.primary)
            }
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

    Canvas(
        modifier
            .onSizeChanged { size = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val v = currentVp ?: return@detectTransformGestures
                    onViewportChange(transform(v, currentSize, centroid, pan, zoom))
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { p ->
                    val v = currentVp ?: return@detectTapGestures
                    onViewportChange(transform(v, currentSize, p, Offset.Zero, 2f))
                })
            },
    ) {
        val v = vp ?: return@Canvas
        clipRect {
            drawGrid(v, textMeasurer, colors.outlineVariant, colors.onSurfaceVariant)
            curves.forEachIndexed { i, segments -> drawCurve(v, segments, curveColors[i]) }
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
