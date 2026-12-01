package io.github.borisbrock.mathkit.ui.calculate

import io.github.borisbrock.mathkit.ui.labelRes
import io.github.borisbrock.mathkit.ui.MathText
import io.github.borisbrock.mathkit.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.delay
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
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import io.github.borisbrock.mathkit.core.Variables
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
import io.github.borisbrock.mathkit.core.ToolId
import io.github.borisbrock.mathkit.ui.tools.ToolCatalog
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
    onStore: (String) -> Unit,
    onOpenTool: (ToolId) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= 600.dp) {
            // Landscape and tablets: display on the left, keypad on the right.
            Row(Modifier.fillMaxSize()) {
                Display(state, onToggleAngle, onToggleResultForm, onLens, onStore, onOpenTool, onOpenSettings, Modifier.weight(1f).fillMaxSize())
                Keypad(onKey, Modifier.weight(1f).fillMaxSize().padding(vertical = 8.dp))
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Display(state, onToggleAngle, onToggleResultForm, onLens, onStore, onOpenTool, onOpenSettings, Modifier.weight(0.42f).widthIn(max = 720.dp).fillMaxWidth())
                // On tablets in portrait, keys stay a comfortable size instead of stretching across the screen.
                Keypad(onKey, Modifier.weight(0.58f).widthIn(max = 560.dp).fillMaxWidth())
            }
        }
    }
}

@Composable
private fun Display(
    state: CalculatorUiState,
    onToggleAngle: () -> Unit,
    onToggleResultForm: () -> Unit,
    onLens: (LensId) -> Unit,
    onStore: (String) -> Unit,
    onOpenTool: (ToolId) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onToggleAngle) {
                Text(
                    stringResource(if (state.angleUnit == AngleUnit.DEGREES) R.string.angle_degrees else R.string.angle_radians),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.settings_title), tint = colors.onSurfaceVariant)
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
                state.result != null -> ResultArea(state.result, state.variables.map { it.name }, onToggleResultForm, onLens, onStore, onOpenTool)
                state.preview != null -> MathText(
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
private fun ResultArea(
    card: ResultCard,
    usedNames: List<String>,
    onToggleResultForm: () -> Unit,
    onLens: (LensId) -> Unit,
    onStore: (String) -> Unit,
    onOpenTool: (ToolId) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val analysis = card.analysis
    val clipboard = LocalClipboardManager.current
    var storing by remember { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.End) {
        Text(stringResource(analysis.kind.labelRes), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        val answer = if (card.showAlternate) analysis.alternateAnswer ?: analysis.answer else analysis.answer
        MathText(
            answer,
            style = MathType.result,
            color = colors.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.clickable(enabled = analysis.alternateAnswer != null, onClick = onToggleResultForm),
        )
        // Actions row: copy the answer, or store its value in a variable.
        Row {
            TextButton(onClick = { clipboard.setText(AnnotatedString(answer.removePrefix("≈ "))) }) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_copy))
            }
            if (analysis.value != null) {
                TextButton(onClick = { storing = true }) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_store))
                }
            }
        }
        if (storing) {
            StoreDialog(
                usedNames = usedNames,
                onPick = { name ->
                    onStore(name)
                    storing = false
                },
                onDismiss = { storing = false },
            )
        }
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
                        label = { Text(stringResource(lens.labelRes)) },
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = card.lensContent != null,
            enter = fadeIn(tween(200)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(150)),
        ) {
            card.lensContent?.let { LensPanel(it, card.openLens?.relatedTool(analysis.kind), onOpenTool) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LensPanel(content: LensContent, relatedTool: ToolId?, onOpenTool: (ToolId) -> Unit) {
    val colors = MaterialTheme.colorScheme
    // The panel opens below the result, which is often below the visible area above the keypad.
    // Scroll it into view once it has expanded, or tapping a lens looks like it did nothing.
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(content) {
        delay(200)
        requester.bringIntoView()
    }
    Surface(
        color = colors.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp).bringIntoViewRequester(requester),
    ) {
        Column(Modifier.padding(16.dp)) {
            when (content) {
                is LensContent.Steps -> content.steps.forEachIndexed { i, step ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                    Text(step.explanation, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    MathText(step.math, style = MathType.stepMath, color = colors.onSurface)
                }
                is LensContent.Facts -> content.rows.forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                        if (label.isNotEmpty()) {
                            Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.width(120.dp))
                        }
                        MathText(value, style = MathType.stepMath, color = colors.onSurface, modifier = Modifier.weight(1f))
                    }
                }
            }
            if (relatedTool != null) {
                // Lenses give the short answer; the tool has the full version with steps.
                TextButton(onClick = { onOpenTool(relatedTool) }, modifier = Modifier.align(Alignment.End)) {
                    Text(stringResource(R.string.lens_open_tool, stringResource(ToolCatalog.info(relatedTool).title)))
                }
            }
        }
    }
}

/** Picks the letter to store a result in. Letters that already hold a value are highlighted. */
@Composable
private fun StoreDialog(usedNames: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.store_title)) },
        text = {
            Column {
                Variables.storable.chunked(6).forEach { row ->
                    Row(Modifier.fillMaxWidth()) {
                        for (name in row) {
                            val used = name in usedNames
                            TextButton(onClick = { onPick(name) }, modifier = Modifier.weight(1f)) {
                                Text(
                                    name,
                                    style = MathType.keySmall,
                                    color = if (used) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    stringResource(R.string.store_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
