package io.github.borisbrock.mathkit.ui.calculate

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.borisbrock.mathkit.ui.theme.MathType

enum class KeyStyle { DIGIT, OPERATOR, FUNCTION, ACCENT }

data class Key(
    val label: String,
    val action: KeyAction,
    val style: KeyStyle = KeyStyle.DIGIT,
    val description: String? = null,
)

private fun ins(label: String, text: String = label, style: KeyStyle = KeyStyle.DIGIT, description: String? = null) =
    Key(label, KeyAction.Insert(text), style, description)

private val Clear = Key("C", KeyAction.Clear, KeyStyle.FUNCTION, "Clear")
private val Backspace = Key("⌫", KeyAction.Backspace, KeyStyle.FUNCTION, "Delete")
private val Enter = Key("↵", KeyAction.Evaluate, KeyStyle.ACCENT, "Calculate")

/** Basic page: digits, the four operations, plus the fraction bar and x that school maths needs most. */
val BasicKeys: List<List<Key>> = listOf(
    listOf(Clear, ins("(", style = KeyStyle.FUNCTION), ins(")", style = KeyStyle.FUNCTION), Backspace, ins("÷", style = KeyStyle.OPERATOR, description = "divide")),
    listOf(ins("7"), ins("8"), ins("9"), ins("x", style = KeyStyle.FUNCTION), ins("×", style = KeyStyle.OPERATOR, description = "times")),
    listOf(ins("4"), ins("5"), ins("6"), ins("a/b", "/", KeyStyle.FUNCTION, "fraction bar"), ins("−", style = KeyStyle.OPERATOR, description = "minus")),
    listOf(ins("1"), ins("2"), ins("3"), ins("=", style = KeyStyle.FUNCTION, description = "equals sign"), ins("+", style = KeyStyle.OPERATOR, description = "plus")),
    listOf(ins("0"), ins("."), ins("xʸ", "^", KeyStyle.FUNCTION, "power"), ins("ans", style = KeyStyle.FUNCTION, description = "previous answer"), Enter),
)

/** Scientific page: functions, constants and cursor keys. */
val ScientificKeys: List<List<Key>> = listOf(
    listOf(ins("sin", "sin("), ins("cos", "cos("), ins("tan", "tan("), ins("π", description = "pi"), ins("e")),
    listOf(ins("sin⁻¹", "asin("), ins("cos⁻¹", "acos("), ins("tan⁻¹", "atan("), ins("√", "√(", description = "square root"), ins("x²", "^2", description = "squared")),
    listOf(ins("ln", "ln("), ins("log", "log("), ins("eˣ", "exp("), ins("n!", "!", description = "factorial"), ins("%", description = "percent")),
    listOf(ins("|x|", "abs(", description = "absolute value"), ins("10ˣ", "10^("), ins("x⁻¹", "^(−1)", description = "reciprocal"),
        Key("◀", KeyAction.CursorLeft, KeyStyle.FUNCTION, "cursor left"), Key("▶", KeyAction.CursorRight, KeyStyle.FUNCTION, "cursor right")),
    listOf(Clear, ins("(", style = KeyStyle.FUNCTION), ins(")", style = KeyStyle.FUNCTION), Backspace, Enter),
).map { row -> row.map { if (it.style == KeyStyle.DIGIT) it.copy(style = KeyStyle.FUNCTION) else it } }

/** Letters page: unknowns and separators for systems of equations, plus stored-variable letters. */
val LetterKeys: List<List<Key>> = listOf(
    listOf(ins("x"), ins("y"), ins("z"), ins("=", description = "equals sign"), ins(";", "; ", description = "next equation")),
    listOf(ins("a"), ins("b"), ins("c"), ins("d"), ins("f")),
    listOf(ins("g"), ins("h"), ins("k"), ins("m"), ins("n")),
    listOf(ins("p"), ins("q"), ins("r"), ins("s"), ins("t")),
    listOf(Clear, Key("◀", KeyAction.CursorLeft, KeyStyle.FUNCTION, "cursor left"), Key("▶", KeyAction.CursorRight, KeyStyle.FUNCTION, "cursor right"), Backspace, Enter),
).map { row -> row.map { if (it.style == KeyStyle.DIGIT) it.copy(style = KeyStyle.FUNCTION) else it } }

/** Swipe sideways between the Basic, Scientific and Letters layouts; dots show which one is active. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Keypad(onKey: (KeyAction) -> Unit, modifier: Modifier = Modifier) {
    val pages = listOf(BasicKeys, ScientificKeys, LetterKeys)
    val pager = rememberPagerState(pageCount = { pages.size })
    Column(modifier) {
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
            KeyGrid(pages[page], onKey, Modifier.fillMaxSize())
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(pages.size) { i ->
                val color = if (pager.currentPage == i) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant
                Box(
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(6.dp)
                        .background(color, CircleShape)
                )
            }
        }
    }
}

@Composable
private fun KeyGrid(rows: List<List<Key>>, onKey: (KeyAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 8.dp)) {
        for (row in rows) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (key in row) {
                    KeyButton(key, onKey, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun KeyButton(key: Key, onKey: (KeyAction) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val (container, content) = when (key.style) {
        KeyStyle.DIGIT -> colors.surfaceContainerHigh to colors.onSurface
        KeyStyle.FUNCTION -> colors.surfaceContainer to colors.onSurfaceVariant
        KeyStyle.OPERATOR -> colors.secondaryContainer to colors.onSecondaryContainer
        KeyStyle.ACCENT -> colors.primary to colors.onPrimary
    }
    val haptics = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onKey(key.action)
        },
        modifier = modifier
            .padding(3.dp)
            .semantics { key.description?.let { contentDescription = it } },
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                key.label,
                style = if (key.label.length > 2) MathType.keySmall else MathType.key,
                color = Color.Unspecified,
            )
        }
    }
}
