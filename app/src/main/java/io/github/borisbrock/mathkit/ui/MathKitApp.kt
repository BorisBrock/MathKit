package io.github.borisbrock.mathkit.ui

import io.github.borisbrock.mathkit.R
import androidx.compose.ui.res.stringResource
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.data.SettingsStore
import io.github.borisbrock.mathkit.ui.onboarding.IntroScreen
import io.github.borisbrock.mathkit.ui.settings.SettingsScreen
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
import io.github.borisbrock.mathkit.ui.tools.ToolRequest
import io.github.borisbrock.mathkit.ui.tools.ToolsScreen
import io.github.borisbrock.mathkit.core.ToolId
import androidx.compose.runtime.saveable.Saver

/** The four destinations. Four tabs, never more (see the project plan). */
enum class Tab(@StringRes val label: Int, val icon: ImageVector) {
    CALCULATE(R.string.tab_calculate, Icons.Outlined.Calculate),
    GRAPH(R.string.tab_graph, Icons.AutoMirrored.Outlined.ShowChart),
    TOOLS(R.string.tab_tools, Icons.Outlined.Apps),
    NOTEBOOK(R.string.tab_notebook, Icons.Outlined.History),
}

@Composable
fun MathKitApp(
    settingsStore: SettingsStore,
    viewModel: CalculatorViewModel = viewModel(),
    graphViewModel: GraphViewModel = viewModel(),
) {
    var tab by rememberSaveable { mutableStateOf(Tab.CALCULATE) }
    var toolRequest by rememberSaveable(stateSaver = ToolRequestSaver) { mutableStateOf<ToolRequest?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    val graphState by graphViewModel.state.collectAsStateWithLifecycle()
    val settings by settingsStore.settings.collectAsStateWithLifecycle()

    if (!settings.introSeen) {
        IntroScreen(onDone = { settingsStore.setIntroSeen(true) })
        return
    }

    // Phones get a bottom bar; tablets and landscape get a rail on the side.
    val wide = LocalConfiguration.current.screenWidthDp >= 600
    val selectTab: (Tab) -> Unit = { t ->
        // Tapping Tools again goes back to the list of tools.
        if (t == Tab.TOOLS && tab == Tab.TOOLS) toolRequest = null
        tab = t
        showSettings = false
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (!wide) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    for (t in Tab.entries) {
                        NavigationBarItem(
                            selected = tab == t && !showSettings,
                            onClick = { selectTab(t) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(stringResource(t.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Row(Modifier.fillMaxSize().padding(padding)) {
            if (wide) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.background,
                    windowInsets = WindowInsets(0),
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    Spacer(Modifier.weight(1f))
                    for (t in Tab.entries) {
                        NavigationRailItem(
                            selected = tab == t && !showSettings,
                            onClick = { selectTab(t) },
                            icon = { Icon(t.icon, contentDescription = null) },
                            label = { Text(stringResource(t.label)) },
                            modifier = Modifier.padding(vertical = 4.dp),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
            }
            // A short fade between tabs and settings, so switching feels calm rather than abrupt.
            AnimatedContent(
                targetState = if (showSettings) null else tab,
                transitionSpec = { fadeIn(tween(180, delayMillis = 60)) togetherWith fadeOut(tween(120)) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                label = "screen",
            ) { shown ->
            val modifier = Modifier.fillMaxSize()
            if (shown == null) {
                SettingsScreen(
                    store = settingsStore,
                    angleUnit = state.angleUnit,
                    onAngleUnit = viewModel::setAngleUnit,
                    onShowIntro = {
                        showSettings = false
                        settingsStore.setIntroSeen(false)
                    },
                    onBack = { showSettings = false },
                    modifier = modifier,
                )
            } else when (shown) {
                Tab.CALCULATE -> CalculateScreen(
                    state = state,
                    onKey = viewModel::onKey,
                    onToggleAngle = viewModel::toggleAngleUnit,
                    onToggleResultForm = viewModel::toggleResultForm,
                    onStore = viewModel::storeResult,
                    onOpenTool = { id ->
                        toolRequest = ToolRequest(id, viewModel.toolInput(), serial = System.nanoTime())
                        tab = Tab.TOOLS
                    },
                    onLens = { lens ->
                        if (lens.opensGraph) {
                            // "Graph" sends the result to the Graph tab.
                            graphViewModel.addAll(viewModel.graphFunctions())
                            tab = Tab.GRAPH
                        } else {
                            viewModel.onLens(lens)
                        }
                    },
                    onOpenSettings = { showSettings = true },
                    modifier = modifier,
                )
                Tab.GRAPH -> GraphScreen(
                    state = graphState,
                    onDraftChange = graphViewModel::onDraftChange,
                    onAdd = { graphViewModel.addDraft(viewModel.knownValues) },
                    onRemove = graphViewModel::remove,
                    onEdit = graphViewModel::edit,
                    onViewportChange = graphViewModel::setViewport,
                    onResetView = graphViewModel::resetView,
                    onToggleAnalysis = graphViewModel::toggleAnalysis,
                    modifier = modifier,
                )
                Tab.TOOLS -> ToolsScreen(
                    open = toolRequest,
                    onOpen = { toolRequest = it },
                    onUseInCalculator = {
                        viewModel.insertText(it)
                        tab = Tab.CALCULATE
                    },
                    modifier = modifier,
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
    }
}

/** Keeps the open tool and its input across rotation. */
private val ToolRequestSaver = Saver<ToolRequest?, List<Any>>(
    save = { r -> if (r == null) emptyList() else listOf(r.id.name, r.input, r.serial) },
    restore = { l -> if (l.isEmpty()) null else ToolRequest(ToolId.valueOf(l[0] as String), l[1] as String, l[2] as Long) },
)
