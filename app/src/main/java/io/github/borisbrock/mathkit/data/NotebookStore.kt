package io.github.borisbrock.mathkit.data

import io.github.borisbrock.mathkit.core.AngleUnit
import io.github.borisbrock.mathkit.core.Value
import io.github.borisbrock.mathkit.core.Variables
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class HistoryEntry(val id: Long, val input: String, val answer: String, val time: Long)

data class StoredVariable(val name: String, val value: Value)

data class NotebookData(
    val history: List<HistoryEntry> = emptyList(),
    val variables: List<StoredVariable> = emptyList(),
    val ans: Value? = null,
    val angleUnit: AngleUnit = AngleUnit.DEGREES,
)

/**
 * Keeps the Notebook (history, stored variables, ans and the angle unit) in a
 * small JSON file in the app's private storage. Everything stays on the device.
 */
class NotebookStore(private val file: File) {

    fun load(): NotebookData = try {
        if (!file.exists()) NotebookData() else parse(JSONObject(file.readText()))
    } catch (e: Exception) {
        // A damaged file must never stop the calculator from starting.
        NotebookData()
    }

    /** Writes to a temporary file first, so a crash mid-write cannot corrupt the notebook. */
    fun save(data: NotebookData) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(toJson(data).toString())
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    private fun parse(o: JSONObject): NotebookData {
        val history = o.optJSONArray("history")?.let { arr ->
            (0 until arr.length()).mapNotNull { i ->
                val h = arr.optJSONObject(i) ?: return@mapNotNull null
                HistoryEntry(h.getLong("id"), h.getString("input"), h.getString("answer"), h.optLong("time"))
            }
        } ?: emptyList()
        val vars = o.optJSONObject("variables")?.let { v ->
            v.keys().asSequence().mapNotNull { name ->
                val value = Variables.decode(v.getString(name)) ?: return@mapNotNull null
                if (Variables.isStorable(name)) StoredVariable(name, value) else null
            }.sortedBy { it.name }.toList()
        } ?: emptyList()
        val ans = o.optString("ans").takeIf { it.isNotEmpty() }?.let { Variables.decode(it) }
        val unit = if (o.optString("angleUnit") == AngleUnit.RADIANS.name) AngleUnit.RADIANS else AngleUnit.DEGREES
        return NotebookData(history, vars, ans, unit)
    }

    private fun toJson(d: NotebookData) = JSONObject().apply {
        put("version", 1)
        put("history", JSONArray().apply {
            d.history.forEach { h ->
                put(JSONObject().put("id", h.id).put("input", h.input).put("answer", h.answer).put("time", h.time))
            }
        })
        put("variables", JSONObject().apply { d.variables.forEach { put(it.name, Variables.encode(it.value)) } })
        d.ans?.let { put("ans", Variables.encode(it)) }
        put("angleUnit", d.angleUnit.name)
    }

    companion object {
        const val MAX_HISTORY = 500
    }
}
