package io.github.borisbrock.mathkit.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.Algebra
import io.github.borisbrock.mathkit.core.AlgebraTools
import io.github.borisbrock.mathkit.ui.theme.MathType

@Composable
fun EquationTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) = SingleInputTool(
    title = stringResource(R.string.tool_equation_title),
    inputLabel = stringResource(R.string.tool_equation_input),
    placeholder = "x^2 − 5x + 6 = 0",
    initialInput = initialInput,
    keyboardType = KeyboardType.Ascii,
    compute = AlgebraTools::solveEquation,
    onBack = onBack,
    onUseInCalculator = onUseInCalculator,
)

@Composable
fun ExpandTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) = SingleInputTool(
    title = stringResource(R.string.tool_expand_title),
    inputLabel = stringResource(R.string.tool_expression_input),
    placeholder = "(x + 2)(x − 3)",
    initialInput = initialInput,
    keyboardType = KeyboardType.Ascii,
    compute = AlgebraTools::expand,
    onBack = onBack,
    onUseInCalculator = onUseInCalculator,
)

@Composable
fun FactorTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) = SingleInputTool(
    title = stringResource(R.string.tool_factor_title),
    inputLabel = stringResource(R.string.tool_expression_input),
    placeholder = "x^2 − x − 6",
    initialInput = initialInput,
    keyboardType = KeyboardType.Ascii,
    compute = AlgebraTools::factor,
    onBack = onBack,
    onUseInCalculator = onUseInCalculator,
)

/** a·x² + b·x + c = 0 with one small field per coefficient. */
@Composable
fun QuadraticTool(onBack: () -> Unit) {
    var a by rememberSaveable { mutableStateOf("1") }
    var b by rememberSaveable { mutableStateOf("") }
    var c by rememberSaveable { mutableStateOf("") }
    val result = remember(a, b, c) {
        if (b.isBlank() && c.isBlank()) null else runTool("$a|$b|$c") { Algebra.quadraticTool(a, b, c) }
    }
    ToolScaffold(stringResource(R.string.tool_quadratic_title), onBack) {
        Text("a·x² + b·x + c = 0", style = MathType.stepMath, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val error = result?.isFailure == true
            ToolInput(a, { a = it }, "a", Modifier.weight(1f), keyboardType = KeyboardType.Ascii, isError = error)
            ToolInput(b, { b = it }, "b", Modifier.weight(1f), placeholder = "0", keyboardType = KeyboardType.Ascii, isError = error)
            ToolInput(c, { c = it }, "c", Modifier.weight(1f), placeholder = "0", keyboardType = KeyboardType.Ascii, isError = error)
        }
        ToolOutput(result, onUseInCalculator = {})
    }
}
