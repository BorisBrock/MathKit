package io.github.borisbrock.mathkit.ui.tools

import io.github.borisbrock.mathkit.ui.readableWidth
import androidx.compose.foundation.layout.Arrangement
import io.github.borisbrock.mathkit.ui.MathText
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.MathError
import io.github.borisbrock.mathkit.core.Step
import io.github.borisbrock.mathkit.core.ToolResult
import io.github.borisbrock.mathkit.core.ToolTable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import io.github.borisbrock.mathkit.ui.theme.MathType

/**
 * The one template every tool follows (see the project plan):
 * Input, Result, Steps, Actions. Tools only fill in the slots.
 */
@Composable
fun ToolScaffold(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxSize().readableWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

/** A text input for a tool. Tools compute live while typing, so there is no button. */
@Composable
fun ToolInput(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Ascii,
    isError: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = isError,
        textStyle = MathType.stepMath,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, autoCorrectEnabled = false),
    )
}

/** Runs a tool computation, turning math errors into a message. Blank input shows nothing. */
fun runTool(input: String, compute: (String) -> ToolResult): Result<ToolResult>? {
    if (input.isBlank()) return null
    return try {
        Result.success(compute(input))
    } catch (e: MathError) {
        Result.failure(e)
    } catch (e: ArithmeticException) {
        Result.failure(e)
    }
}

/** Shows a computed result: the answers, the actions and the steps, or the error. */
@Composable
fun ToolOutput(result: Result<ToolResult>?, onUseInCalculator: (String) -> Unit) {
    val r = result ?: return
    r.onFailure { e ->
        Text(
            e.message ?: stringResource(R.string.tool_cannot_calculate),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
        )
    }
    r.onSuccess { out ->
        ResultCard(out.answers, out.calculatorText, onUseInCalculator)
        out.table?.let { TableCard(it) }
        if (out.steps.isNotEmpty()) StepsCard(out.steps)
    }
}

/** The answers in large type, with Copy and "Use in calculator" for the main one. */
@Composable
fun ResultCard(answers: List<Pair<String, String>>, calculatorText: String?, onUseInCalculator: ((String) -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboardManager.current
    Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            answers.forEachIndexed { i, (label, value) ->
                if (label.isNotEmpty()) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                }
                MathText(
                    value,
                    style = if (i == 0) MathType.preview else MathType.stepMath,
                    color = if (i == 0) colors.primary else colors.onSurface,
                )
            }
            val main = answers.firstOrNull()?.second
            if (main != null && !main.contains('\n')) {
                Row {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(main)) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_copy))
                    }
                    if (onUseInCalculator != null && calculatorText != null) {
                        TextButton(onClick = { onUseInCalculator(calculatorText) }) {
                            Icon(Icons.Outlined.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_use_in_calculator))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StepsCard(steps: List<Step>) {
    val colors = MaterialTheme.colorScheme
    Column {
        Text(
            stringResource(R.string.tool_steps),
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                steps.forEachIndexed { i, step ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 8.dp), color = colors.outlineVariant)
                    Text(step.explanation, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    if (step.math.isNotEmpty()) MathText(step.math, style = MathType.stepMath, color = colors.onSurface)
                }
            }
        }
    }
}

/** A row of chips to switch a tool between its modes, for example "Proportional" and "Inverse". */
@Composable
fun ModeChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEachIndexed { i, label ->
            FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(label) })
        }
    }
}

/** A short explanation under a tool's mode chips. */
@Composable
fun ToolHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A plan or value table, for example a repayment plan. Wide tables scroll sideways. */
@Composable
fun TableCard(table: ToolTable) {
    val colors = MaterialTheme.colorScheme
    Column {
        Text(
            table.title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 12.dp, horizontal = 8.dp)) {
                TableRow(table.headers, header = true)
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.outlineVariant)
                table.rows.forEach { TableRow(it, header = false) }
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, header: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.padding(vertical = 3.dp)) {
        cells.forEachIndexed { i, cell ->
            Text(
                cell,
                // The first column is a short index (year, k); the others hold numbers.
                modifier = Modifier.width(if (i == 0) 44.dp else 96.dp).padding(horizontal = 4.dp),
                textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (header) FontWeight.Medium else FontWeight.Normal,
                color = if (header) colors.onSurfaceVariant else colors.onSurface,
                maxLines = 1,
            )
        }
    }
}
