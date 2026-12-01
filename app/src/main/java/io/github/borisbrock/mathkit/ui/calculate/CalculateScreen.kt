package io.github.borisbrock.mathkit.ui.calculate

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.core.AngleUnit
import io.github.borisbrock.mathkit.core.LensContent
import io.github.borisbrock.mathkit.core.LensId
import io.github.borisbrock.mathkit.ui.theme.MathType

/**
 * The home tab: one smart input above a keypad. The display takes about 40%
 * of the height, the keypad about 60%, as described in the project plan.
 */
@Composable
fun CalculateScreen(
    state: CalculatorUiState,
    onKey: (KeyAction) -> Unit,
    onToggleAngle: () -> Unit,
    onToggleResultForm: () -> Unit,
    onLens: (LensId) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        Display(state, onToggleAngle, onToggleResultForm, onLens, Modifier.weight(0.42f).fillMaxWidth())
        Keypad(onKey, Modifier.weight(0.58f).fillMaxWidth())
    }
}

@Composable
private fun Display(
    state: CalculatorUiState,
    onToggleAngle: () -> Unit,
    onToggleResultForm: () -> Unit,
    onLens: (LensId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggleAngle) {
                Text(
                    if (state.angleUnit == AngleUnit.DEGREES) "DEG" else "RAD",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        val scroll = rememberScrollState()
        // Keep the newest content (input end, result) in view.
        LaunchedEffect(state.input, state.result?.openLens, state.result == null) {
            if (state.result?.openLens == null) scroll.scrollTo(scroll.maxValue)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        // Content sits at the bottom of the display, right above the keypad, and scrolls when long.
        Column(
            Modifier.fillMaxWidth().verticalScroll(scroll).heightIn(min = maxHeight),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Bottom,
        ) {
            Spacer(Modifier.height(8.dp))
            InputLine(state)
            Spacer(Modifier.height(8.dp))
            when {
                state.error != null -> Text(
                    state.error,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.error,
                    textAlign = TextAlign.End,
                )
                state.result != null -> ResultArea(state.result, onToggleResultForm, onLens)
                state.preview != null -> Text(
                    state.preview,
                    style = MathType.preview,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
            Spacer(Modifier.height(12.dp))
        }
        }
    }
}

@Composable
private fun InputLine(state: CalculatorUiState) {
    val colors = MaterialTheme.colorScheme
    val showCursor = state.result == null
    val cursor = state.cursor.coerceIn(0, state.input.length)
    val text = buildAnnotatedString {
        append(state.input.substring(0, cursor))
        if (showCursor) withStyle(SpanStyle(color = colors.primary)) { append("│") }
        append(state.input.substring(cursor))
    }
    Text(
        text,
        style = MathType.input,
        color = if (state.result != null) colors.onSurfaceVariant else colors.onSurface,
        textAlign = TextAlign.End,
    )
}

@Composable
private fun ResultArea(card: ResultCard, onToggleResultForm: () -> Unit, onLens: (LensId) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val analysis = card.analysis
    Column(horizontalAlignment = Alignment.End) {
        Text(analysis.kind.label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        val answer = if (card.showAlternate) analysis.alternateAnswer ?: analysis.answer else analysis.answer
        Text(
            answer,
            style = MathType.result,
            color = colors.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.clickable(enabled = analysis.alternateAnswer != null, onClick = onToggleResultForm),
        )
        if (analysis.lenses.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (lens in analysis.lenses) {
                    FilterChip(
                        selected = card.openLens == lens,
                        onClick = { onLens(lens) },
                        label = { Text(lens.label) },
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = card.lensContent != null,
            enter = fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
        ) {
            card.lensContent?.let { LensPanel(it) }
        }
    }
}

@Composable
private fun LensPanel(content: LensContent) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            when (content) {
                is LensContent.Steps -> content.steps.forEachIndexed { i, step ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                    Text(step.explanation, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    Text(step.math, style = MathType.stepMath, color = colors.onSurface)
                }
                is LensContent.Facts -> content.rows.forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                        if (label.isNotEmpty()) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.width(120.dp))
                        }
                        Text(value, style = MathType.stepMath, color = colors.onSurface, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
