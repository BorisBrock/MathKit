package io.github.borisbrock.mathkit.ui.tools

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.Binomial
import io.github.borisbrock.mathkit.core.BinomialQuery
import io.github.borisbrock.mathkit.core.BinomialResult
import io.github.borisbrock.mathkit.core.MathError

/** B(n; p): pick the question with a chip, see the probability, a bar chart, the table and the steps. */
@Composable
fun BinomialTool(onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    var n by rememberSaveable { mutableStateOf("") }
    var p by rememberSaveable { mutableStateOf("") }
    var queryIndex by rememberSaveable { mutableIntStateOf(1) }
    var k by rememberSaveable { mutableStateOf("") }
    var k2 by rememberSaveable { mutableStateOf("") }
    val query = BinomialQuery.entries[queryIndex]
    val result: Result<BinomialResult>? = remember(n, p, query, k, k2) {
        try {
            Binomial.compute(n, p, query, k, k2)?.let { Result.success(it) }
        } catch (e: MathError) {
            Result.failure(e)
        }
    }
    val error = result?.isFailure == true
    ToolScaffold(stringResource(R.string.tool_binomial_title), onBack) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolInput(n, { n = it }, stringResource(R.string.tool_binomial_n), Modifier.weight(1f), placeholder = "10", keyboardType = KeyboardType.Number, isError = error)
            ToolInput(p, { p = it }, stringResource(R.string.tool_binomial_p), Modifier.weight(1f), placeholder = "0,3", keyboardType = KeyboardType.Decimal, isError = error)
        }
        ModeChips(
            BinomialQuery.entries.map { if (it.needsTwo) it.symbol else "X ${it.symbol} k" },
            queryIndex,
        ) { queryIndex = it }
        if (query.needsTwo) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolInput(k, { k = it }, stringResource(R.string.tool_binomial_a), Modifier.weight(1f), placeholder = "2", keyboardType = KeyboardType.Number, isError = error)
                ToolInput(k2, { k2 = it }, stringResource(R.string.tool_binomial_b), Modifier.weight(1f), placeholder = "4", keyboardType = KeyboardType.Number, isError = error)
            }
        } else {
            ToolInput(k, { k = it }, stringResource(R.string.tool_binomial_k), placeholder = "3", keyboardType = KeyboardType.Number, isError = error)
        }
        result?.onFailure {
            Text(it.message ?: stringResource(R.string.tool_cannot_calculate), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
        }
        result?.onSuccess { r ->
            ResultCard(r.tool.answers, r.tool.calculatorText, onUseInCalculator)
            Histogram(r)
            r.tool.table?.let { TableCard(it) }
            StepsCard(r.tool.steps)
        }
    }
}

/** Bars for P(X = k); the bars that make up the answer are highlighted. */
@Composable
private fun Histogram(r: BinomialResult) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val range = r.visible
    val count = range.last - range.first + 1
    val max = range.maxOf { r.pmf[it] }.coerceAtLeast(1e-12)
    Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(160.dp).padding(16.dp)) {
            val labelHeight = 16.dp.toPx()
            val chartHeight = size.height - labelHeight
            val slot = size.width / count
            val gap = if (slot > 6.dp.toPx()) slot * 0.15f else 0f
            for (i in 0 until count) {
                val k = range.first + i
                val h = (r.pmf[k] / max * chartHeight).toFloat()
                drawRect(
                    color = if (k in r.selected) colors.primary else colors.outlineVariant,
                    topLeft = Offset(i * slot + gap / 2, chartHeight - h),
                    size = Size(slot - gap, h),
                )
            }
            // A handful of k labels, evenly spread.
            val step = maxOf(1, (count + 5) / 6)
            for (i in 0 until count step step) {
                val text = (range.first + i).toString()
                val layout = measurer.measure(text, labelStyle)
                val x = (i * slot + slot / 2 - layout.size.width / 2).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, chartHeight + 2.dp.toPx()))
            }
        }
    }
}
