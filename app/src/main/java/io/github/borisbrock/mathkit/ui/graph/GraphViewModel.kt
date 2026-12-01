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

/** Why the typed function could not be added. */
sealed interface DraftError {
    /** A message from the math core, already in the app's language. */
    data class Message(val text: String) : DraftError
    data object TooMany : DraftError
}

/** One plotted function. [colorIndex] stays fixed so a curve keeps its colour when others are removed. */
data class GraphEntry(val id: Long, val function: PlotFunction, val colorIndex: Int)

data class GraphUiState(
    val entries: List<GraphEntry> = emptyList(),
    /** Null means the standard window around the origin, sized to the canvas. */
    val viewport: Viewport? = null,
    val draft: String = "",
    val draftError: DraftError? = null,
    /** Show roots, extrema, inflection points and intersections on the graph. */
    val analyze: Boolean = false,
    /** The function being edited in the input, or null when the input adds a new one. */
    val editingId: Long? = null,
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
            val editing = _state.value.editingId
            if (editing != null) {
                // Replace the edited function in place, keeping its colour.
                _state.update { s ->
                    s.copy(
                        entries = s.entries.map { if (it.id == editing) it.copy(function = f) else it },
                        draft = "",
                        draftError = null,
                        editingId = null,
                    )
                }
            } else if (add(f)) {
                _state.update { it.copy(draft = "", draftError = null) }
            }
        } catch (e: MathError) {
            _state.update { it.copy(draftError = DraftError.Message(e.message ?: "")) }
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
            _state.update { it.copy(draftError = DraftError.TooMany) }
            return false
        }
        val used = s.entries.map { it.colorIndex }.toSet()
        val color = (0 until MAX_FUNCTIONS).first { it !in used }
        _state.update { it.copy(entries = it.entries + GraphEntry(nextId++, f, color)) }
        return true
    }

    fun remove(id: Long) = _state.update { s ->
        val wasEditing = s.editingId == id
        s.copy(
            entries = s.entries.filterNot { it.id == id },
            draftError = null,
            editingId = if (wasEditing) null else s.editingId,
            draft = if (wasEditing) "" else s.draft,
        )
    }

    /** Puts a function into the input for editing. Tapping the same function again stops editing. */
    fun edit(id: Long) = _state.update { s ->
        if (s.editingId == id) {
            s.copy(editingId = null, draft = "", draftError = null)
        } else {
            val entry = s.entries.firstOrNull { it.id == id } ?: return@update s
            s.copy(editingId = id, draft = entry.function.text, draftError = null)
        }
    }

    fun setViewport(vp: Viewport) = _state.update { it.copy(viewport = vp) }

    fun resetView() = _state.update { it.copy(viewport = null) }

    fun toggleAnalysis() = _state.update { it.copy(analyze = !it.analyze) }

    companion object {
        /** One per colour of the colour-blind-safe palette. */
        const val MAX_FUNCTIONS = 6
    }
}
