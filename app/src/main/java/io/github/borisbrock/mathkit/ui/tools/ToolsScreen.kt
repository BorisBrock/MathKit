package io.github.borisbrock.mathkit.ui.tools

import io.github.borisbrock.mathkit.ui.readableWidth
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.R
import io.github.borisbrock.mathkit.core.ToolId
import io.github.borisbrock.mathkit.core.ToolSearch

/** A tool to open, optionally with input from elsewhere (for example from a lens chip). */
data class ToolRequest(val id: ToolId, val input: String = "", val serial: Long = 0)

/**
 * The Tools tab: a search field over every tool, grouped by topic.
 * Picking a tool opens it in place; back returns to the list.
 */
@Composable
fun ToolsScreen(
    open: ToolRequest?,
    onOpen: (ToolRequest?) -> Unit,
    onUseInCalculator: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (open != null) BackHandler { onOpen(null) }
    // A tool slides in a little from the side and fades; going back reverses it.
    AnimatedContent(
        targetState = open,
        transitionSpec = {
            val forward = targetState != null
            val dx = { full: Int -> if (forward) full / 8 else -full / 8 }
            (slideInHorizontally(tween(220)) { dx(it) } + fadeIn(tween(220))) togetherWith fadeOut(tween(120))
        },
        // The modifier carries the Scaffold padding: without it the tool's top bar sits under the status bar.
        modifier = modifier,
        label = "tool",
    ) { request ->
        if (request != null) {
            key(request) {
                ToolContent(request, onBack = { onOpen(null) }, onUseInCalculator = onUseInCalculator)
            }
        } else {
            ToolsHub(onPick = { onOpen(ToolRequest(it)) })
        }
    }
}

@Composable
private fun ToolContent(request: ToolRequest, onBack: () -> Unit, onUseInCalculator: (String) -> Unit) {
    when (request.id) {
        ToolId.EQUATION_SOLVER -> EquationTool(request.input, onBack, onUseInCalculator)
        ToolId.QUADRATIC -> QuadraticTool(onBack)
        ToolId.EXPAND -> ExpandTool(request.input, onBack, onUseInCalculator)
        ToolId.FACTOR -> FactorTool(request.input, onBack, onUseInCalculator)
        ToolId.TRIANGLE -> FigureTool(FigureKind.TRIANGLE, R.string.tool_triangle_title, onBack)
        ToolId.RIGHT_TRIANGLE -> FigureTool(FigureKind.RIGHT_TRIANGLE, R.string.tool_right_triangle_title, onBack)
        ToolId.CIRCLE -> FigureTool(FigureKind.CIRCLE, R.string.tool_circle_title, onBack)
        ToolId.RECTANGLE -> FigureTool(FigureKind.RECTANGLE, R.string.tool_rectangle_title, onBack)
        ToolId.DERIVATIVE -> DerivativeTool(request.input, onBack, onUseInCalculator)
        ToolId.INTEGRAL -> IntegralTool(request.input, onBack, onUseInCalculator)
        ToolId.LIMIT -> LimitTool(request.input, onBack, onUseInCalculator)
        ToolId.UNIT_CONVERTER -> UnitConverterTool(onBack)
        ToolId.CURVE_ANALYSIS -> CurveAnalysisTool(request.input, onBack, onUseInCalculator)
        ToolId.GCD_LCM -> GcdLcmTool(request.input, onBack, onUseInCalculator)
        ToolId.PRIME_FACTORS -> PrimeFactorsTool(request.input, onBack, onUseInCalculator)
        ToolId.PERCENT -> PercentTool(onBack, onUseInCalculator)
        ToolId.RULE_OF_THREE -> RuleOfThreeTool(onBack, onUseInCalculator)
        ToolId.INTEREST -> InterestTool(onBack, onUseInCalculator)
        ToolId.VECTORS -> VectorTool(request.input, onBack, onUseInCalculator)
        ToolId.BINOMIAL -> BinomialTool(onBack, onUseInCalculator)
    }
}

@Composable
private fun ToolsHub(onPick: (ToolId) -> Unit, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val entries = remember(locale) { ToolCatalog.searchEntries(context) }
    val found = remember(query, entries) { ToolSearch.search(entries, query).map(ToolCatalog::info) }

    Column(modifier.fillMaxSize().readableWidth()) {
        // A filled, rounded search bar: quieter than an outlined field and easy to spot.
        TextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            placeholder = { Text(stringResource(R.string.tools_search)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.tools_search_clear))
                    }
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        )
        if (found.isEmpty()) {
            Text(
                stringResource(R.string.tools_no_match, query.trim()),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(20.dp),
            )
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (query.isBlank()) {
                // Grouped by topic while browsing...
                for (category in ToolCategory.entries) {
                    val inCategory = found.filter { it.category == category }
                    if (inCategory.isEmpty()) continue
                    item(key = "header-$category") {
                        Text(
                            stringResource(category.title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                        )
                    }
                    items(inCategory, key = { it.id }) { ToolRow(it, onPick) }
                }
            } else {
                // ...and ranked by relevance while searching.
                items(found, key = { it.id }) { ToolRow(it, onPick) }
            }
        }
    }
}

@Composable
private fun ToolRow(tool: ToolInfo, onPick: (ToolId) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable { onPick(tool.id) }.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).background(colors.primaryContainer.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tool.category.icon, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(tool.title), style = MaterialTheme.typography.bodyLarge, color = colors.onSurface)
            Text(stringResource(tool.subtitle), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}
