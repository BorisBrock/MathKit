package io.github.borisbrock.mathkit.ui.tools

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.Vectors

/**
 * Analytic geometry: one object shows its forms and axis intercepts; two
 * objects show how they lie to each other, with intersection, distance and angle.
 */
@Composable
fun VectorTool(initialInput: String, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    var first by rememberSaveable { mutableStateOf(initialInput) }
    var second by rememberSaveable { mutableStateOf("") }
    val result = remember(first, second) { runForm { Vectors.analyze(first, second) } }
    val error = result?.isFailure == true
    ToolScaffold(stringResource(R.string.tool_vectors_title), onBack) {
        ToolHint(stringResource(R.string.tool_vectors_hint))
        ToolInput(first, { first = it }, stringResource(R.string.tool_vectors_first), placeholder = "(1|2|3) + t(1|0|−1)", keyboardType = KeyboardType.Ascii, isError = error)
        ToolInput(second, { second = it }, stringResource(R.string.tool_vectors_second), placeholder = "2x + y − z = 4", keyboardType = KeyboardType.Ascii, isError = error)
        ToolOutput(result, onUseInCalculator)
    }
}
