package io.github.borisbrock.mathkit.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import io.github.borisbrock.mathkit.core.CalculusTools
import io.github.borisbrock.mathkit.core.CurveAnalysis

@Composable
fun DerivativeTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) = SingleInputTool(
    title = stringResource(R.string.tool_derivative_title),
    inputLabel = stringResource(R.string.tool_function_input),
    placeholder = "x^2 × sin(x)",
    initialInput = initialInput,
    keyboardType = KeyboardType.Ascii,
    compute = CalculusTools::derivative,
    onBack = onBack,
    onUseInCalculator = onUseInCalculator,
)

/** Antiderivative, and the definite integral when both bounds are given. */
@Composable
fun IntegralTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    var f by rememberSaveable { mutableStateOf(initialInput) }
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    val result = remember(f, from, to) { runTool(f) { CalculusTools.integral(it, from, to) } }
    ToolScaffold(stringResource(R.string.tool_integral_title), onBack) {
        ToolInput(f, { f = it }, stringResource(R.string.tool_function_input), placeholder = "x^2 − 1", isError = result?.isFailure == true)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ToolInput(from, { from = it }, stringResource(R.string.tool_integral_from), Modifier.weight(1f), placeholder = "0")
            ToolInput(to, { to = it }, stringResource(R.string.tool_integral_to), Modifier.weight(1f), placeholder = "2")
        }
        ToolOutput(result, onUseInCalculator)
    }
}

@Composable
fun LimitTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    var f by rememberSaveable { mutableStateOf(initialInput) }
    var target by rememberSaveable { mutableStateOf("") }
    val result = remember(f, target) { if (target.isBlank()) null else runTool(f) { CalculusTools.limit(it, target) } }
    ToolScaffold(stringResource(R.string.tool_limit_title), onBack) {
        ToolInput(f, { f = it }, stringResource(R.string.tool_function_input), placeholder = "(x^2 − 4)/(x − 2)", isError = result?.isFailure == true)
        ToolInput(target, { target = it }, stringResource(R.string.tool_limit_target), placeholder = "2  ·  ∞  ·  inf", keyboardType = KeyboardType.Ascii)
        ToolOutput(result, onUseInCalculator)
    }
}

/** Curve discussion: roots, y-intercept, extrema, inflection points, symmetry and end behaviour. */
@Composable
fun CurveAnalysisTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) = SingleInputTool(
    title = stringResource(R.string.tool_curve_title),
    inputLabel = stringResource(R.string.tool_function_input),
    placeholder = "x^3 − 3x",
    initialInput = initialInput,
    keyboardType = KeyboardType.Ascii,
    compute = { CurveAnalysis.discuss(it) },
    onBack = onBack,
    onUseInCalculator = onUseInCalculator,
)
