package io.github.borisbrock.mathkit.ui.notebook

import io.github.borisbrock.mathkit.ui.readableWidth
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.ui.MathText
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.core.NumberFormat
import io.github.borisbrock.mathkit.data.HistoryEntry
import io.github.borisbrock.mathkit.data.StoredVariable
import io.github.borisbrock.mathkit.ui.theme.MathType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class Section { HISTORY, VARIABLES }

/** Notebook tab: every calculation, grouped by day, and the stored variables. */
@Composable
fun NotebookScreen(
    history: List<HistoryEntry>,
    variables: List<StoredVariable>,
    onReuse: (HistoryEntry) -> Unit,
    onClearHistory: () -> Unit,
    onInsertVariable: (String) -> Unit,
    onDeleteVariable: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var section by rememberSaveable { mutableStateOf(Section.HISTORY) }
    Column(modifier.fillMaxSize().readableWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (s in Section.entries) {
                val label = when {
                    s == Section.HISTORY -> stringResource(R.string.notebook_history)
                    variables.isEmpty() -> stringResource(R.string.notebook_variables)
                    else -> stringResource(R.string.notebook_variables_count, variables.size)
                }
                FilterChip(selected = section == s, onClick = { section = s }, label = { Text(label) })
            }
            Spacer(Modifier.weight(1f))
            if (section == Section.HISTORY && history.isNotEmpty()) {
                TextButton(onClick = onClearHistory) { Text(stringResource(R.string.notebook_clear)) }
            }
        }
        when (section) {
            Section.HISTORY -> HistoryList(history, onReuse)
            Section.VARIABLES -> VariableList(variables, onInsertVariable, onDeleteVariable)
        }
    }
}

@Composable
private fun EmptyText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(20.dp),
    )
}

@Composable
private fun HistoryList(history: List<HistoryEntry>, onReuse: (HistoryEntry) -> Unit) {
    if (history.isEmpty()) {
        EmptyText(stringResource(R.string.notebook_history_empty))
        return
    }
    val colors = MaterialTheme.colorScheme
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val groups = history.groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
    LazyColumn(Modifier.fillMaxSize()) {
        for ((day, entries) in groups) {
            item(key = "day-$day") {
                Text(
                    dayLabel(day, today, stringResource(R.string.notebook_today), stringResource(R.string.notebook_yesterday)),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.primary,
                    modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            items(entries, key = { it.id }) { entry ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onReuse(entry) }
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(entry.input, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.End)
                    MathText(entry.answer, style = MathType.stepMath, color = colors.onSurface, textAlign = TextAlign.End)
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }
    }
}

private fun dayLabel(day: LocalDate, today: LocalDate, todayText: String, yesterdayText: String): String = when (day) {
    today -> todayText
    today.minusDays(1) -> yesterdayText
    else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
}

@Composable
private fun VariableList(
    variables: List<StoredVariable>,
    onInsert: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (variables.isEmpty()) {
        EmptyText(stringResource(R.string.notebook_variables_empty))
        return
    }
    val colors = MaterialTheme.colorScheme
    LazyColumn(Modifier.fillMaxSize()) {
        items(variables, key = { it.name }) { v ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onInsert(v.name) }
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(v.name, style = MathType.stepMath, color = colors.primary)
                Text(" = " + NumberFormat.exact(v.value), style = MathType.stepMath, modifier = Modifier.weight(1f))
                IconButton(onClick = { onDelete(v.name) }) {
                    Icon(Icons.Outlined.Delete, contentDescription = stringResource(R.string.notebook_delete_variable, v.name))
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
        item {
            Text(
                stringResource(R.string.notebook_variables_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
        }
    }
}
