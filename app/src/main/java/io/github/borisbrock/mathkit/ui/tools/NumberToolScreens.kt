package io.github.borisbrock.mathkit.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.NumberTools
import io.github.borisbrock.mathkit.core.ToolResult

/** A tool with one text input whose result is computed live. Most simple tools look like this. */
@Composable
fun SingleInputTool(
    title: String,
    inputLabel: String,
    placeholder: String,
    initialInput: String,
    keyboardType: KeyboardType,
    compute: (String) -> ToolResult,
    onBack: () -> Unit,
    onUseInCalculator: (String) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf(initialInput) }
    val result = remember(input) { runTool(input, compute) }
    ToolScaffold(title, onBack) {
        ToolInput(input, { input = it }, inputLabel, placeholder = placeholder, keyboardType = keyboardType, isError = result?.isFailure == true)
        ToolOutput(result, onUseInCalculator)
    }
}

@Composable
fun GcdLcmTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) = SingleInputTool(
    title = stringResource(R.string.tool_gcd_title),
    inputLabel = stringResource(R.string.tool_gcd_input),
    placeholder = "12, 18",
    initialInput = initialInput,
    keyboardType = KeyboardType.Number,
    compute = NumberTools::gcdLcm,
    onBack = onBack,
    onUseInCalculator = onUseInCalculator,
)

@Composable
fun PrimeFactorsTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) = SingleInputTool(
    title = stringResource(R.string.tool_primes_title),
    inputLabel = stringResource(R.string.tool_primes_input),
    placeholder = "360",
    initialInput = initialInput,
    keyboardType = KeyboardType.Number,
    compute = NumberTools::primeFactors,
    onBack = onBack,
    onUseInCalculator = onUseInCalculator,
)
