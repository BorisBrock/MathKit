package de.borisbrock.mathkit.ui.calculate

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import de.borisbrock.mathkit.data.HistoryEntry
import de.borisbrock.mathkit.data.NotebookData
import de.borisbrock.mathkit.data.NotebookStore
import de.borisbrock.mathkit.data.SettingsStore
import de.borisbrock.mathkit.data.StoredVariable
import de.borisbrock.mathkit.core.Analysis
import de.borisbrock.mathkit.core.AngleUnit
import de.borisbrock.mathkit.core.CalcResult
import de.borisbrock.mathkit.core.LensContent
import de.borisbrock.mathkit.core.LensId
import de.borisbrock.mathkit.core.PlotFunction
import de.borisbrock.mathkit.core.SmartCalculator
import de.borisbrock.mathkit.core.Value
import de.borisbrock.mathkit.core.Variables
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** A confirmed result on the result card. */
data class ResultCard(
    val analysis: Analysis,
    /** The value of `ans` when this result was computed, so lenses see the same `ans`. */
    val ansBefore: Value?,
    val showAlternate: Boolean = false,
    val openLens: LensId? = null,
    val lensContent: LensContent? = null,
)

data class CalculatorUiState(
    val input: String = "",
    val cursor: Int = 0,
    val preview: String? = null,
    val result: ResultCard? = null,
    val error: String? = null,
    val angleUnit: AngleUnit = AngleUnit.DEGREES,
    val history: List<HistoryEntry> = emptyList(),
    val variables: List<StoredVariable> = emptyList(),
)

sealed interface KeyAction {
    data class Insert(val text: String) : KeyAction
    data object Backspace : KeyAction
    data object Clear : KeyAction
    data object Evaluate : KeyAction
    data object CursorLeft : KeyAction
    data object CursorRight : KeyAction
}

/**
 * State holder for the Calculate and Notebook tabs. History, stored variables,
 * `ans` and the angle unit are saved on the device and survive restarts.
 */
class CalculatorViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(CalculatorUiState())
    val state: StateFlow<CalculatorUiState> = _state.asStateFlow()

    private var ans: Value? = null
    private var nextId = 1L

    private val store = NotebookStore(File(app.filesDir, "notebook.json"))
    private val saveLock = Mutex()
    private val settings = SettingsStore.get(app)

    init {
        viewModelScope.launch {
            val data = withContext(Dispatchers.IO) { store.load() }
            ans = data.ans
            nextId = (data.history.maxOfOrNull { it.id } ?: 0) + 1
            // Keep anything calculated while the file was loading.
            _state.update {
                it.copy(
                    history = it.history + data.history,
                    variables = (data.variables.filterNot { v -> it.variables.any { it.name == v.name } } + it.variables).sortedBy { v -> v.name },
                    angleUnit = data.angleUnit,
                )
            }
        }
    }

    private val variableValues: Map<String, Value>
        get() = _state.value.variables.associate { it.name to it.value }

    /** `ans` and the stored variables, for parsing input on other tabs. */
    val knownValues: Map<String, Value>
        get() = variableValues + listOfNotNull(ans?.let { "ans" to it })

    private fun calculator(unit: AngleUnit = _state.value.angleUnit, ansValue: Value? = ans) =
        SmartCalculator(unit, ansValue, variableValues, settings.settings.value.decimalResults)

    private fun persist() {
        val s = _state.value
        val data = NotebookData(s.history, s.variables, ans, s.angleUnit)
        viewModelScope.launch(Dispatchers.IO) {
            saveLock.withLock { store.save(data) }
        }
    }

    fun onKey(action: KeyAction) {
        when (action) {
            is KeyAction.Insert -> insert(action.text)
            KeyAction.Backspace -> edit { input, cursor ->
                if (cursor == 0) input to 0
                else input.removeRange(deleteStart(input, cursor), cursor) to deleteStart(input, cursor)
            }
            KeyAction.Clear -> _state.update { it.copy(input = "", cursor = 0, preview = null, result = null, error = null) }
            KeyAction.CursorLeft -> moveCursor(-1)
            KeyAction.CursorRight -> moveCursor(+1)
            KeyAction.Evaluate -> evaluate()
        }
    }

    fun toggleAngleUnit() {
        _state.update {
            val unit = if (it.angleUnit == AngleUnit.DEGREES) AngleUnit.RADIANS else AngleUnit.DEGREES
            it.copy(angleUnit = unit, preview = calculator(unit).preview(it.input))
        }
        persist()
    }

    fun setAngleUnit(unit: AngleUnit) {
        if (_state.value.angleUnit != unit) toggleAngleUnit()
    }

    /** Taps on the result switch between exact and decimal form. */
    fun toggleResultForm() {
        _state.update { s ->
            val card = s.result ?: return@update s
            if (card.analysis.alternateAnswer == null) s
            else s.copy(result = card.copy(showAlternate = !card.showAlternate))
        }
    }

    fun onLens(id: LensId) {
        _state.update { s ->
            val card = s.result ?: return@update s
            if (card.openLens == id) {
                s.copy(result = card.copy(openLens = null, lensContent = null))
            } else {
                val content = calculator(s.angleUnit, card.ansBefore).lens(card.analysis, id)
                s.copy(result = card.copy(openLens = id, lensContent = content))
            }
        }
    }

    /** Puts an earlier input back into the calculator, for example from the Notebook. */
    fun reuse(entry: HistoryEntry) {
        _state.update {
            it.copy(
                input = entry.input,
                cursor = entry.input.length,
                result = null,
                error = null,
                preview = calculator().preview(entry.input),
            )
        }
    }

    /** The functions the current result's graph lens plots. */
    fun graphFunctions(): List<PlotFunction> {
        val s = _state.value
        val card = s.result ?: return emptyList()
        return calculator(s.angleUnit, card.ansBefore).graphFunctions(card.analysis)
    }

    /** Input for the tool a lens links to, taken from the current result. */
    fun toolInput(): String {
        val card = _state.value.result ?: return ""
        val lens = card.openLens ?: return card.analysis.input
        return calculator(_state.value.angleUnit, card.ansBefore).toolInput(card.analysis, lens)
    }

        fun clearHistory() {
        _state.update { it.copy(history = emptyList()) }
        persist()
    }

    /** Stores the current result in a variable, for example a = 3/4. */
    fun storeResult(name: String) {
        val value = _state.value.result?.analysis?.value ?: return
        if (!Variables.isStorable(name)) return
        _state.update { s ->
            val others = s.variables.filterNot { it.name == name }
            s.copy(variables = (others + StoredVariable(name, value)).sortedBy { it.name })
        }
        persist()
    }

    fun deleteVariable(name: String) {
        _state.update { s -> s.copy(variables = s.variables.filterNot { it.name == name }) }
        persist()
    }

    /** Types text (for example a variable name from the Notebook) at the cursor. */
    fun insertText(text: String) = insert(text)

    private fun insert(text: String) {
        val s = _state.value
        if (s.result != null) {
            // After a result, an operator continues from the answer; anything else starts fresh.
            val continues = text.first() in "+−×÷^!%" || text == "/"
            val start = if (continues) "ans" else ""
            setInput(start + text, (start + text).length)
            return
        }
        edit { input, cursor -> input.substring(0, cursor) + text + input.substring(cursor) to cursor + text.length }
    }

    private fun edit(change: (String, Int) -> Pair<String, Int>) {
        val s = _state.value
        val (input, cursor) = change(s.input, s.cursor.coerceIn(0, s.input.length))
        setInput(input, cursor)
    }

    private fun setInput(input: String, cursor: Int) {
        _state.update {
            it.copy(
                input = input,
                cursor = cursor,
                result = null,
                error = null,
                preview = calculator().preview(input),
            )
        }
    }

    private fun moveCursor(delta: Int) {
        _state.update { s ->
            if (s.result != null) return@update s
            s.copy(cursor = (s.cursor + delta).coerceIn(0, s.input.length))
        }
    }

    private fun evaluate() {
        val s = _state.value
        if (s.input.isBlank() || s.result != null) return
        val ansBefore = ans
        when (val r = calculator().analyze(s.input)) {
            is CalcResult.Ok -> {
                r.analysis.value?.let { ans = it }
                val entry = HistoryEntry(nextId++, s.input, r.analysis.answer, System.currentTimeMillis())
                _state.update {
                    it.copy(
                        result = ResultCard(r.analysis, ansBefore),
                        error = null,
                        preview = null,
                        history = (listOf(entry) + it.history).take(NotebookStore.MAX_HISTORY),
                    )
                }
                persist()
            }
            is CalcResult.Error -> _state.update { it.copy(error = r.message, result = null) }
        }
    }

    /** Deletes whole function names like "sin(" in one step. */
    private fun deleteStart(input: String, cursor: Int): Int {
        val before = input.substring(0, cursor)
        for (token in MULTI_CHAR_TOKENS) {
            if (before.endsWith(token)) return cursor - token.length
        }
        return cursor - 1
    }

    companion object {
        private val MULTI_CHAR_TOKENS = listOf(
            "asin(", "acos(", "atan(", "sqrt(", "sin(", "cos(", "tan(", "log(", "exp(", "abs(", "ln(", "ans",
        )
    }
}
