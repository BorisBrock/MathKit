package io.github.borisbrock.mathkit.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import io.github.borisbrock.mathkit.core.NumberFormat
import io.github.borisbrock.mathkit.core.UnitCategory
import io.github.borisbrock.mathkit.core.Units
import io.github.borisbrock.mathkit.core.Value
import io.github.borisbrock.mathkit.ui.theme.MathType

/**
 * Type a value, pick its unit, and see it in every other unit of the
 * category at once. Tapping a row makes it the unit you type in.
 */
@Composable
fun UnitConverterTool(onBack: () -> Unit) {
    var categoryName by rememberSaveable { mutableStateOf(UnitCategory.LENGTH.name) }
    val category = UnitCategory.valueOf(categoryName)
    val units = Units.all.getValue(category)
    var fromId by rememberSaveable { mutableStateOf(units.first { it.factor == Value.of(1) }.id) }
    val from = units.firstOrNull { it.id == fromId } ?: units.first()
    var amount by rememberSaveable { mutableStateOf("1") }
    val value: Result<Value>? = remember(amount) {
        if (amount.isBlank()) null else try {
            Result.success(Units.parseAmount(amount))
        } catch (e: MathError) {
            Result.failure(e)
        }
    }
    val colors = MaterialTheme.colorScheme

    ToolScaffold(stringResource(R.string.tool_units_title), onBack) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (c in UnitCategory.entries) {
                FilterChip(
                    selected = c == category,
                    onClick = {
                        categoryName = c.name
                        fromId = Units.all.getValue(c).first { it.factor == Value.of(1) }.id
                    },
                    label = { Text(c.title) },
                )
            }
        }
        ToolInput(
            amount,
            { amount = it },
            stringResource(R.string.tool_units_value, from.name),
            keyboardType = KeyboardType.Decimal,
            isError = value?.isFailure == true,
        )
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (u in units) {
                FilterChip(selected = u.id == from.id, onClick = { fromId = u.id }, label = { Text(u.symbol) })
            }
        }
        value?.exceptionOrNull()?.let {
            Text(it.message ?: "", style = MaterialTheme.typography.bodyLarge, color = colors.error)
        }
        val v = value?.getOrNull() ?: return@ToolScaffold
        Surface(color = colors.surfaceContainerLow, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 8.dp)) {
                units.forEachIndexed { i, u ->
                    if (i > 0) HorizontalDivider(color = colors.outlineVariant, modifier = Modifier.padding(horizontal = 16.dp))
                    val converted = Units.convert(v, from, u)
                    val isFrom = u.id == from.id
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                // Continue from this unit, keeping the value.
                                fromId = u.id
                                amount = typeable(converted)
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                Units.format(converted) + " " + u.symbol,
                                style = MathType.stepMath,
                                color = if (isFrom) colors.primary else colors.onSurface,
                            )
                            Text(u.name, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** A value as text that can be typed back in: exact fractions stay exact. */
private fun typeable(v: Value): String = when (v) {
    is Value.Exact -> (if (v.r.hasTerminatingDecimal) NumberFormat.decimal(v) else NumberFormat.exact(v)).replace('−', '-')
    is Value.Approx -> NumberFormat.decimal(v).replace('−', '-')
}
