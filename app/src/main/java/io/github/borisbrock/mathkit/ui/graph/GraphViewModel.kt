package io.github.borisbrock.mathkit.ui.graph

import androidx.lifecycle.ViewModel
import io.github.borisbrock.mathkit.core.MathError
import io.github.borisbrock.mathkit.core.PlotFunction
import io.github.borisbrock.mathkit.core.Value
import io.github.borisbrock.mathkit.core.Viewport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One plotted function. [colorIndex] stays fixed so a curve keeps its colour when others are removed. */
data class GraphEntry(val id: Long, val function: PlotFunction, val colorIndex: Int)

data class GraphUiState(
    val entries: List<GraphEntry> = emptyList(),
    /** Null means the standard window around the origin, sized to the canvas. */
    val viewport: Viewport? = null,
    val draft: String = "",
    val draftError: String? = null,
)

class GraphViewModel : ViewModel() {

    private val _state = MutableStateFlow(GraphUiState())
    val state: StateFlow<GraphUiState> = _state.asStateFlow()

    private var nextId = 1L

    fun onDraftChange(text: String) = _state.update { it.copy(draft = text, draftError = null) }

    /** Adds the typed function. [known] holds `ans` and the stored variables. */
    fun addDraft(known: Map<String, Value>) {
        val text = _state.value.draft
        if (text.isBlank()) return
        try {
            val f = PlotFunction.parse(text, known)
            if (add(f)) _state.update { it.copy(draft = "", draftError = null) }
        } catch (e: MathError) {
            _state.update { it.copy(draftError = e.message) }
        }
    }

    /** Adds functions sent from a result's Graph lens. Functions already on the graph are kept once. */
    fun addAll(functions: List<PlotFunction>) {
        functions.forEach { add(it) }
    }

    private fun add(f: PlotFunction): Boolean {
        val s = _state.value
        if (s.entries.any { it.function.text == f.text }) return true
        if (s.entries.size >= MAX_FUNCTIONS) {
            _state.update { it.copy(draftError = "Up to $MAX_FUNCTIONS functions at once. Remove one first.") }
            return false
        }
        val used = s.entries.map { it.colorIndex }.toSet()
        val color = (0 until MAX_FUNCTIONS).first { it !in used }
        _state.update { it.copy(entries = it.entries + GraphEntry(nextId++, f, color)) }
        return true
    }

    fun remove(id: Long) = _state.update { s -> s.copy(entries = s.entries.filterNot { it.id == id }, draftError = null) }

    fun setViewport(vp: Viewport) = _state.update { it.copy(viewport = vp) }

    fun resetView() = _state.update { it.copy(viewport = null) }

    companion object {
        /** One per colour of the colour-blind-safe palette. */
        const val MAX_FUNCTIONS = 6
    }
}
