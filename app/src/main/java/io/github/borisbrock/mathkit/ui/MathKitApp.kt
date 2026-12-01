package io.github.borisbrock.mathkit.ui

import io.github.borisbrock.mathkit.R
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.borisbrock.mathkit.ui.calculate.CalculateScreen
import io.github.borisbrock.mathkit.ui.calculate.CalculatorViewModel
import io.github.borisbrock.mathkit.ui.graph.GraphScreen
import io.github.borisbrock.mathkit.ui.graph.GraphViewModel
import io.github.borisbrock.mathkit.ui.notebook.NotebookScreen
import io.github.borisbrock.mathkit.ui.placeholder.ComingSoonScreen

/** The four destinations. Four tabs, never more (see the project plan). */
enum class Tab(@StringRes val label: Int, val icon: ImageVector) {
    CALCULATE(R.string.tab_calculate, Icons.Outlined.Calculate),
    GRAPH(R.string.tab_graph, Icons.AutoMirrored.Outlined.ShowChart),
    TOOLS(R.string.tab_tools, Icons.Outlined.Apps),
    NOTEBOOK(R.string.tab_notebook, Icons.Outlined.History),
}

@Composable
fun MathKitApp(
    viewModel: CalculatorViewModel = viewModel(),
    graphViewModel: GraphViewModel = viewModel(),
) {
    var tab by rememberSaveable { mutableStateOf(Tab.CALCULATE) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val graphState by graphViewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                for (t in Tab.entries) {
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(stringResource(t.label)) },
                    )
                }
            }
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (tab) {
            Tab.CALCULATE -> CalculateScreen(
                state = state,
                onKey = viewModel::onKey,
                onToggleAngle = viewModel::toggleAngleUnit,
                onToggleResultForm = viewModel::toggleResultForm,
                onStore = viewModel::storeResult,
                onLens = { lens ->
                    if (lens.opensGraph) {
                        // "Graph" sends the result to the Graph tab.
                        graphViewModel.addAll(viewModel.graphFunctions())
                        tab = Tab.GRAPH
                    } else {
                        viewModel.onLens(lens)
                    }
                },
                modifier = modifier,
            )
            Tab.GRAPH -> GraphScreen(
                state = graphState,
                onDraftChange = graphViewModel::onDraftChange,
                onAdd = { graphViewModel.addDraft(viewModel.knownValues) },
                onRemove = graphViewModel::remove,
                onViewportChange = graphViewModel::setViewport,
                onResetView = graphViewModel::resetView,
                modifier = modifier,
            )
            Tab.TOOLS -> ComingSoonScreen(
                Tab.TOOLS.icon, stringResource(R.string.tab_tools),
                stringResource(R.string.tools_coming_soon),
                modifier,
            )
            Tab.NOTEBOOK -> NotebookScreen(
                history = state.history,
                variables = state.variables,
                onReuse = {
                    viewModel.reuse(it)
                    tab = Tab.CALCULATE
                },
                onClearHistory = viewModel::clearHistory,
                onInsertVariable = {
                    viewModel.insertText(it)
                    tab = Tab.CALCULATE
                },
                onDeleteVariable = viewModel::deleteVariable,
                modifier = modifier,
            )
        }
    }
}
