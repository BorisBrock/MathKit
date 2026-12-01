package io.github.borisbrock.mathkit.ui.tools

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.CircleSolver
import io.github.borisbrock.mathkit.core.FigureSolution
import io.github.borisbrock.mathkit.core.RectangleSolver
import io.github.borisbrock.mathkit.core.TriangleSolver
import io.github.borisbrock.mathkit.core.circumferenceSymbol
import io.github.borisbrock.mathkit.core.geo
import io.github.borisbrock.mathkit.core.perimeterSymbol
import io.github.borisbrock.mathkit.ui.theme.MathType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** One value of a figure: a side, an angle, the area… */
data class FigureValue(
    val key: String,
    /** Shown in the figure and the list, for example "a" or "α". */
    val symbol: () -> String,
    @StringRes val name: Int,
    val isAngle: Boolean = false,
    /** False for values that are only ever computed. */
    val canEnter: Boolean = true,
)

/** A figure that fills in: which values it has, how many to give, and how to solve it. */
enum class FigureKind(
    val values: List<FigureValue>,
    /** How many values the user gives; entering one more replaces the oldest. */
    val needed: Int,
    /** Values that are fixed, such as the right angle of a right triangle. */
    val fixed: Map<String, Double> = emptyMap(),
) {
    TRIANGLE(triangleValues(), needed = 3),
    RIGHT_TRIANGLE(triangleValues(), needed = 2, fixed = mapOf("gamma" to 90.0)),
    CIRCLE(
        listOf(
            FigureValue("r", { "r" }, R.string.geo_radius),
            FigureValue("d", { "d" }, R.string.geo_diameter),
            FigureValue("circumference", { circumferenceSymbol() }, R.string.geo_circumference),
            FigureValue("area", { "A" }, R.string.geo_area),
        ),
        needed = 1,
    ),
    RECTANGLE(
        listOf(
            FigureValue("a", { "a" }, R.string.geo_side_a),
            FigureValue("b", { "b" }, R.string.geo_side_b),
            FigureValue("d", { "d" }, R.string.geo_diagonal),
            FigureValue("area", { "A" }, R.string.geo_area),
            FigureValue("perimeter", { perimeterSymbol() }, R.string.geo_perimeter),
        ),
        needed = 2,
    ),
    ;

    fun solve(given: Map<String, Double>): FigureSolution = when (this) {
        TRIANGLE, RIGHT_TRIANGLE -> TriangleSolver.solve(given + fixed)
        CIRCLE -> CircleSolver.solve(given)
        RECTANGLE -> RectangleSolver.solve(given)
    }
}

private fun triangleValues() = listOf(
    FigureValue("a", { "a" }, R.string.geo_side_a),
    FigureValue("b", { "b" }, R.string.geo_side_b),
    FigureValue("c", { "c" }, R.string.geo_side_c),
    FigureValue("alpha", { "α" }, R.string.geo_angle_alpha, isAngle = true),
    FigureValue("beta", { "β" }, R.string.geo_angle_beta, isAngle = true),
    FigureValue("gamma", { "γ" }, R.string.geo_angle_gamma, isAngle = true),
    FigureValue("area", { "A" }, R.string.geo_area, canEnter = false),
    FigureValue("perimeter", { perimeterSymbol() }, R.string.geo_perimeter, canEnter = false),
)

/** What the user typed: values in the order they were given. */
private data class FigureInput(val order: List<String> = emptyList(), val texts: Map<String, String> = emptyMap()) {
    fun parsed(): Map<String, Double> = order.mapNotNull { k -> texts[k]?.let(::parseDecimal)?.let { k to it } }.toMap()
}

private val FigureInputSaver = Saver<FigureInput, List<String>>(
    save = { s -> s.order.map { it + "=" + (s.texts[it] ?: "") } },
    restore = { l ->
        val pairs = l.map { it.substringBefore('=') to it.substringAfter('=') }
        FigureInput(pairs.map { it.first }, pairs.toMap())
    },
)

/** Accepts both 2.5 and 2,5. */
private fun parseDecimal(text: String): Double? = text.trim().replace(',', '.').replace('−', '-').toDoubleOrNull()

/**
 * The interactive figure template: tap a side or angle in the drawing (or
 * in the list), type its value, and everything else fills in as soon as
 * enough is known. Entering one more value replaces the oldest one.
 */
@Composable
fun FigureTool(kind: FigureKind, @StringRes title: Int, onBack: () -> Unit) {
    var input by rememberSaveable(stateSaver = FigureInputSaver) { mutableStateOf(FigureInput()) }
    var selected by rememberSaveable { mutableStateOf(kind.values.first().key) }
    val solution = remember(input) { kind.solve(input.parsed()) }
    val values = if (solution.isComplete) solution.values else input.parsed() + kind.fixed

    fun enter(key: String, text: String) {
        val order = input.order - key
        val texts = input.texts + (key to text)
        input = if (text.isBlank()) {
            FigureInput(order, texts - key)
        } else {
            // Keep only the newest values the figure needs; the oldest gives way.
            val kept = (order + key).takeLast(kind.needed)
            FigureInput(kept, texts.filterKeys { it in kept })
        }
    }

    ToolScaffold(stringResource(title), onBack) {
        Figure(kind, values, input.order.toSet() + kind.fixed.keys, solution.isComplete, selected) { key ->
            if (kind.values.first { it.key == key }.canEnter && key !in kind.fixed) selected = key
        }
        val sel = kind.values.first { it.key == selected }
        val text = input.texts[selected] ?: ""
        ToolInput(
            value = text,
            onValueChange = { enter(selected, it) },
            label = stringResource(sel.name) + " (" + sel.symbol() + (if (sel.isAngle) " in °" else "") + ")",
            keyboardType = KeyboardType.Decimal,
            isError = text.isNotBlank() && parseDecimal(text) == null,
        )
        Text(
            stringResource(R.string.geo_hint, kind.needed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        solution.error?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        }
        if (solution.isComplete) {
            ValueList(kind, solution.values, input.order.toSet() + kind.fixed.keys) { key ->
                if (kind.values.first { it.key == key }.canEnter && key !in kind.fixed) selected = key
            }
            solution.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            StepsCard(solution.steps)
        }
        if (input.order.isNotEmpty()) {
            TextButton(onClick = { input = FigureInput() }) { Text(stringResource(R.string.geo_clear)) }
        }
    }
}

@Composable
private fun ValueList(kind: FigureKind, values: Map<String, Double>, given: Set<String>, onPick: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            for (v in kind.values) {
                val value = values[v.key] ?: continue
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(v.key) }.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(v.name), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
                    Text(
                        v.symbol() + " = " + geo(value) + if (v.isAngle) "°" else "",
                        style = MathType.stepMath,
                        color = if (v.key in given) colors.primary else colors.onSurface,
                    )
                }
            }
        }
    }
}

/** Lines and circles to draw, and where each value's label goes. */
private class FigureGeometry(
    val polygons: List<List<Offset>> = emptyList(),
    val lines: List<Pair<Offset, Offset>> = emptyList(),
    val dashed: List<Pair<Offset, Offset>> = emptyList(),
    val circles: List<Pair<Offset, Float>> = emptyList(),
    val rightAngle: List<Offset>? = null,
    val anchors: Map<String, Offset> = emptyMap(),
    /** Vertex names such as A, B and C, which are not tappable. */
    val names: Map<String, Offset> = emptyMap(),
)

@Composable
private fun Figure(
    kind: FigureKind,
    values: Map<String, Double>,
    given: Set<String>,
    complete: Boolean,
    selected: String,
    onPick: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1.4f)) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val g = remember(kind, values, complete, w, h) { geometry(kind, if (complete) values else emptyMap(), w, h, density) }
            val lineColor = colors.onSurface
            val accent = colors.primary
            Canvas(Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round)
                for (poly in g.polygons) {
                    val path = Path().apply {
                        moveTo(poly[0].x, poly[0].y)
                        for (p in poly.drop(1)) lineTo(p.x, p.y)
                        close()
                    }
                    drawPath(path, accent.copy(alpha = 0.08f))
                    drawPath(path, lineColor, style = stroke)
                }
                for ((c, r) in g.circles) {
                    drawCircle(accent.copy(alpha = 0.08f), r, c)
                    drawCircle(lineColor, r, c, style = stroke)
                }
                for ((a, b) in g.lines) drawLine(lineColor, a, b, 2.dp.toPx())
                for ((a, b) in g.dashed) {
                    drawLine(lineColor.copy(alpha = 0.6f), a, b, 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
                }
                g.rightAngle?.let { pts ->
                    val path = Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        lineTo(pts[1].x, pts[1].y)
                        lineTo(pts[2].x, pts[2].y)
                    }
                    drawPath(path, lineColor, style = Stroke(width = 1.5.dp.toPx()))
                }
            }
            for ((name, p) in g.names) {
                Text(name, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant, modifier = Modifier.centerAt(p))
            }
            for (v in kind.values) {
                val p = g.anchors[v.key] ?: continue
                val value = values[v.key]
                val text = v.symbol() + " = " + (value?.let { geo(it) + if (v.isAngle) "°" else "" } ?: "?")
                val isGiven = v.key in given
                val isSelected = v.key == selected
                Surface(
                    onClick = { onPick(v.key) },
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        isGiven -> colors.primaryContainer
                        value != null -> colors.surfaceContainerHighest
                        else -> colors.surfaceContainerHigh
                    },
                    contentColor = if (isGiven) colors.onPrimaryContainer else colors.onSurface,
                    border = if (isSelected) BorderStroke(2.dp, colors.primary) else null,
                    modifier = Modifier.centerAt(p),
                ) {
                    Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
    }
}

/** Places a child so that its centre sits at [p] inside the parent box. */
private fun Modifier.centerAt(p: Offset) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(placeable.width, placeable.height) {
        placeable.place((p.x - placeable.width / 2f).roundToInt(), (p.y - placeable.height / 2f).roundToInt())
    }
}

private fun geometry(kind: FigureKind, v: Map<String, Double>, w: Float, h: Float, density: Density): FigureGeometry {
    val dp = density.density
    return when (kind) {
        FigureKind.TRIANGLE, FigureKind.RIGHT_TRIANGLE -> triangle(kind, v, w, h, dp)
        FigureKind.CIRCLE -> circle(w, h, dp)
        FigureKind.RECTANGLE -> rectangle(v, w, h, dp)
    }
}

private fun triangle(kind: FigureKind, v: Map<String, Double>, w: Float, h: Float, dp: Float): FigureGeometry {
    // The real shape once solved, otherwise a typical one.
    val right = kind == FigureKind.RIGHT_TRIANGLE
    val b = v["b"] ?: if (right) 3.0 else 3.6
    val c = v["c"] ?: 5.0
    val alpha = (v["alpha"] ?: if (right) 53.13 else 48.0) * PI / 180
    val pts = listOf(doubleArrayOf(0.0, 0.0), doubleArrayOf(c, 0.0), doubleArrayOf(b * cos(alpha), b * sin(alpha)))
    val pad = 44 * dp
    val minX = pts.minOf { it[0] }
    val maxX = pts.maxOf { it[0] }
    val maxY = pts.maxOf { it[1] }
    val scale = min((w - 2 * pad) / (maxX - minX), (h - 2 * pad) / maxY).toFloat()
    val offX = (w - (maxX - minX).toFloat() * scale) / 2 - minX.toFloat() * scale
    val offY = (h + maxY.toFloat() * scale) / 2
    val (pa, pb, pc) = pts.map { Offset(offX + it[0].toFloat() * scale, offY - it[1].toFloat() * scale) }
    val centroid = (pa + pb + pc) / 3f

    fun away(p: Offset, distance: Float): Offset {
        val d = p - centroid
        val len = sqrt(d.x * d.x + d.y * d.y).coerceAtLeast(1f)
        return p + d / len * distance
    }

    val gamma = v["gamma"] ?: if (right) 90.0 else null
    val rightMark = if (gamma != null && abs(gamma - 90) < 1e-6) {
        val s = 12 * dp
        val u = (pa - pc).let { it / it.getDistance() } * s
        val t = (pb - pc).let { it / it.getDistance() } * s
        listOf(pc + u, pc + u + t, pc + t)
    } else {
        null
    }
    return FigureGeometry(
        polygons = listOf(listOf(pa, pb, pc)),
        rightAngle = rightMark,
        anchors = mapOf(
            "a" to away((pb + pc) / 2f, 22 * dp),
            "b" to away((pa + pc) / 2f, 22 * dp),
            "c" to away((pa + pb) / 2f, 18 * dp),
            "alpha" to towards(pa, centroid, 36 * dp),
            "beta" to towards(pb, centroid, 36 * dp),
            "gamma" to towards(pc, centroid, 30 * dp),
        ),
        names = mapOf("A" to away(pa, 16 * dp), "B" to away(pb, 16 * dp), "C" to away(pc, 16 * dp)),
    )
}

private fun towards(p: Offset, target: Offset, distance: Float): Offset {
    val d = target - p
    val len = d.getDistance().coerceAtLeast(1f)
    return p + d / len * min(distance, len * 0.6f)
}

private fun circle(w: Float, h: Float, dp: Float): FigureGeometry {
    val center = Offset(w / 2, h / 2)
    val r = min(w, h) / 2 - 40 * dp
    val angle = -PI / 5
    val rim = center + Offset((r * cos(angle)).toFloat(), (r * sin(angle)).toFloat())
    val diag = (-3 * PI / 4)
    return FigureGeometry(
        circles = listOf(center to r),
        lines = listOf(center to rim),
        dashed = listOf(Offset(center.x - r, center.y) to Offset(center.x + r, center.y)),
        anchors = mapOf(
            "r" to (center + rim) / 2f + Offset(-10 * dp, -14 * dp),
            "d" to Offset(center.x - r / 2, center.y + 16 * dp),
            "circumference" to center + Offset(((r + 22 * dp) * cos(diag)).toFloat(), ((r + 22 * dp) * sin(diag)).toFloat()),
            "area" to Offset(center.x, center.y + r / 2),
        ),
    )
}

private fun rectangle(v: Map<String, Double>, w: Float, h: Float, dp: Float): FigureGeometry {
    val ratio = ((v["a"] ?: 1.6) / (v["b"] ?: 1.0)).coerceIn(0.3, 4.0).toFloat()
    val pad = 48 * dp
    val maxW = w - 2 * pad
    val maxH = h - 2 * pad
    val rw: Float
    val rh: Float
    if (maxW / maxH > ratio) {
        rh = maxH; rw = maxH * ratio
    } else {
        rw = maxW; rh = maxW / ratio
    }
    val left = (w - rw) / 2
    val top = (h - rh) / 2
    val bl = Offset(left, top + rh)
    val br = Offset(left + rw, top + rh)
    val tr = Offset(left + rw, top)
    val tl = Offset(left, top)
    return FigureGeometry(
        polygons = listOf(listOf(bl, br, tr, tl)),
        dashed = listOf(bl to tr),
        anchors = mapOf(
            "a" to Offset(left + rw / 2, top + rh + 18 * dp),
            "b" to Offset(left + rw + 26 * dp, top + rh / 2),
            "d" to (bl + tr) / 2f + Offset(-18 * dp, -14 * dp),
            "area" to Offset(left + rw * 0.7f, top + rh * 0.72f),
            "perimeter" to Offset(left + rw / 2, top - 18 * dp),
        ),
    )
}
