package io.github.borisbrock.mathkit.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import io.github.borisbrock.mathkit.core.MathDisplay
import io.github.borisbrock.mathkit.core.MathDraw
import io.github.borisbrock.mathkit.core.MathLayout

/**
 * Shows a formula the way it is written by hand: stacked fractions, raised
 * exponents and roots with a radical sign. Text without any of these is
 * shown as normal text. Screen readers get the plain text.
 */
@Composable
fun MathText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
) {
    if (!MathDisplay.needsLayout(text)) {
        Text(text, style = style, color = color, textAlign = textAlign, modifier = modifier)
        return
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    // Line height would add space above the baseline; the layout spaces lines itself.
    val glyphStyle = style.copy(lineHeight = TextUnit.Unspecified)
    val node = remember(text) { MathDisplay.parse(text) }
    val alignment = if (textAlign == TextAlign.End || textAlign == TextAlign.Right) Alignment.TopEnd else Alignment.TopStart
    BoxWithConstraints(modifier, contentAlignment = alignment) {
        val maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY
        val fontPx = with(density) { glyphStyle.fontSize.toPx() }
        val box = remember(node, fontPx, maxWidth, glyphStyle) {
            MathLayout(fontPx) { t, px ->
                measurer.measure(t, glyphStyle.copy(fontSize = with(density) { px.toSp() })).size.width.toFloat()
            }.layout(node, maxWidth)
        }
        val canvasSize = with(density) { androidx.compose.ui.unit.DpSize(box.width.toDp(), (box.height + fontPx * 0.1f).toDp()) }
        Canvas(Modifier.size(canvasSize).semantics { contentDescription = text }) {
            val top = box.ascent
            for (item in box.items) {
                when (item) {
                    is MathDraw.Glyphs -> {
                        if (item.text.isBlank()) continue
                        val result = measurer.measure(item.text, glyphStyle.copy(fontSize = item.size.toSp()))
                        drawText(result, color = color, topLeft = Offset(item.x, top + item.baseline - result.firstBaseline))
                    }
                    is MathDraw.Stroke -> {
                        val path = Path()
                        val p = item.points
                        path.moveTo(p[0], top + p[1])
                        for (k in 2 until p.size step 2) path.lineTo(p[k], top + p[k + 1])
                        drawPath(path, color, style = Stroke(width = item.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }
    }
}
