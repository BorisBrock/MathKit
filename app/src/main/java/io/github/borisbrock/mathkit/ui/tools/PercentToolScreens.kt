package io.github.borisbrock.mathkit.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.MathError
import io.github.borisbrock.mathkit.core.InterestTools
import io.github.borisbrock.mathkit.core.PercentTools
import io.github.borisbrock.mathkit.core.ToolResult
import io.github.borisbrock.mathkit.ui.theme.MathType

/** Runs a form tool that returns null while fields are still missing. */
fun runForm(compute: () -> ToolResult?): Result<ToolResult>? = try {
    compute()?.let { Result.success(it) }
} catch (e: MathError) {
    Result.failure(e)
} catch (e: ArithmeticException) {
    Result.failure(e)
}

/** Base value, part and rate: fill two fields and the third is worked out. */
@Composable
fun PercentTool(onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var f1 by rememberSaveable { mutableStateOf("") }
    var f2 by rememberSaveable { mutableStateOf("") }
    var f3 by rememberSaveable { mutableStateOf("") }
    val result = remember(mode, f1, f2, f3) {
        runForm { if (mode == 0) PercentTools.percent(f1, f2, f3) else PercentTools.change(f1, f2, f3) }
    }
    val error = result?.isFailure == true
    ToolScaffold(stringResource(R.string.tool_percent_title), onBack) {
        ModeChips(
            listOf(stringResource(R.string.tool_percent_mode_basic), stringResource(R.string.tool_percent_mode_change)),
            mode,
        ) {
            // The fields mean different things in each mode, so start fresh.
            if (it != mode) { mode = it; f1 = ""; f2 = ""; f3 = "" }
        }
        ToolHint(stringResource(R.string.tool_percent_hint))
        if (mode == 0) {
            ToolInput(f1, { f1 = it }, stringResource(R.string.tool_percent_base), placeholder = "80", keyboardType = KeyboardType.Decimal, isError = error)
            ToolInput(f3, { f3 = it }, stringResource(R.string.tool_percent_rate), placeholder = "15", keyboardType = KeyboardType.Decimal, isError = error)
            ToolInput(f2, { f2 = it }, stringResource(R.string.tool_percent_part), placeholder = "12", keyboardType = KeyboardType.Decimal, isError = error)
        } else {
            ToolInput(f1, { f1 = it }, stringResource(R.string.tool_percent_original), placeholder = "100", keyboardType = KeyboardType.Decimal, isError = error)
            ToolInput(f2, { f2 = it }, stringResource(R.string.tool_percent_change), placeholder = "19  ·  −20", keyboardType = KeyboardType.Decimal, isError = error)
            ToolInput(f3, { f3 = it }, stringResource(R.string.tool_percent_new), placeholder = "119", keyboardType = KeyboardType.Decimal, isError = error)
        }
        ToolOutput(result, onUseInCalculator)
    }
}

/** Dreisatz: a → b, so a₂ → ? for proportional and inversely proportional amounts. */
@Composable
fun RuleOfThreeTool(onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    var inverse by rememberSaveable { mutableStateOf(false) }
    var a1 by rememberSaveable { mutableStateOf("") }
    var b1 by rememberSaveable { mutableStateOf("") }
    var a2 by rememberSaveable { mutableStateOf("") }
    val result = remember(inverse, a1, b1, a2) { runForm { PercentTools.ruleOfThree(a1, b1, a2, inverse) } }
    val error = result?.isFailure == true
    ToolScaffold(stringResource(R.string.tool_rule3_title), onBack) {
        ModeChips(
            listOf(stringResource(R.string.tool_rule3_proportional), stringResource(R.string.tool_rule3_inverse)),
            if (inverse) 1 else 0,
        ) { inverse = it == 1 }
        ToolHint(stringResource(if (inverse) R.string.tool_rule3_hint_inverse else R.string.tool_rule3_hint_proportional))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolInput(a1, { a1 = it }, stringResource(R.string.tool_rule3_amount), Modifier.weight(1f), placeholder = if (inverse) "4" else "3", keyboardType = KeyboardType.Decimal, isError = error)
            Text("→", style = MathType.stepMath, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ToolInput(b1, { b1 = it }, stringResource(R.string.tool_rule3_value), Modifier.weight(1f), placeholder = if (inverse) "6" else "4,5", keyboardType = KeyboardType.Decimal, isError = error)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            ToolInput(a2, { a2 = it }, stringResource(R.string.tool_rule3_new_amount), Modifier.weight(1f), placeholder = if (inverse) "3" else "5", keyboardType = KeyboardType.Decimal, isError = error)
            Text("→", style = MathType.stepMath, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("?", style = MathType.stepMath, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        }
        ToolOutput(result, onUseInCalculator)
    }
}

/** Simple interest, compound interest, savings plan and annuity loan, one mode chip each. */
@Composable
fun InterestTool(onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var f1 by rememberSaveable { mutableStateOf("") }
    var f2 by rememberSaveable { mutableStateOf("") }
    var f3 by rememberSaveable { mutableStateOf("") }
    var f4 by rememberSaveable { mutableStateOf("") }
    val result = remember(mode, f1, f2, f3, f4) {
        runForm {
            when (mode) {
                0 -> InterestTools.simple(f1, f2, f3, f4)
                1 -> InterestTools.compound(f1, f2, f3, f4)
                2 -> InterestTools.savings(f1, f2, f3, f4)
                else -> InterestTools.loan(f1, f2, f3, f4)
            }
        }
    }
    val error = result?.isFailure == true
    @Composable
    fun field(value: String, onChange: (String) -> Unit, label: Int, placeholder: String) =
        ToolInput(value, onChange, stringResource(label), placeholder = placeholder, keyboardType = KeyboardType.Decimal, isError = error)

    ToolScaffold(stringResource(R.string.tool_interest_title), onBack) {
        ModeChips(
            listOf(
                stringResource(R.string.tool_interest_mode_simple),
                stringResource(R.string.tool_interest_mode_compound),
                stringResource(R.string.tool_interest_mode_savings),
                stringResource(R.string.tool_interest_mode_loan),
            ),
            mode,
        ) {
            if (it != mode) { mode = it; f1 = ""; f2 = ""; f3 = ""; f4 = "" }
        }
        when (mode) {
            0 -> {
                ToolHint(stringResource(R.string.tool_interest_hint_simple))
                field(f1, { f1 = it }, R.string.tool_interest_capital, "2000")
                field(f2, { f2 = it }, R.string.tool_interest_rate, "3")
                field(f3, { f3 = it }, R.string.tool_interest_interest, "60")
                field(f4, { f4 = it }, R.string.tool_interest_days, "360")
            }
            1 -> {
                ToolHint(stringResource(R.string.tool_interest_hint_compound))
                field(f1, { f1 = it }, R.string.tool_interest_start, "1000")
                field(f2, { f2 = it }, R.string.tool_interest_rate, "5")
                field(f3, { f3 = it }, R.string.tool_interest_years, "10")
                field(f4, { f4 = it }, R.string.tool_interest_end, "")
            }
            2 -> {
                ToolHint(stringResource(R.string.tool_interest_hint_savings))
                field(f1, { f1 = it }, R.string.tool_interest_start_optional, "0")
                field(f2, { f2 = it }, R.string.tool_interest_deposit, "1200")
                field(f3, { f3 = it }, R.string.tool_interest_rate, "3")
                field(f4, { f4 = it }, R.string.tool_interest_years, "10")
            }
            else -> {
                ToolHint(stringResource(R.string.tool_interest_hint_loan))
                field(f1, { f1 = it }, R.string.tool_interest_amount, "10000")
                field(f2, { f2 = it }, R.string.tool_interest_rate, "5")
                field(f3, { f3 = it }, R.string.tool_interest_years, "5")
                field(f4, { f4 = it }, R.string.tool_interest_annuity, "")
            }
        }
        ToolOutput(result, onUseInCalculator)
    }
}
