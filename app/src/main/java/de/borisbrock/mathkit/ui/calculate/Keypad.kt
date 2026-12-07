package de.borisbrock.mathkit.ui.calculate

import androidx.annotation.StringRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.res.stringResource
import de.borisbrock.mathkit.R
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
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
import de.borisbrock.mathkit.ui.theme.MathType

enum class KeyStyle { DIGIT, OPERATOR, FUNCTION, ACCENT }

data class Key(
    val label: String,
    val action: KeyAction,
    val style: KeyStyle = KeyStyle.DIGIT,
    @StringRes val description: Int? = null,
)

private fun ins(label: String, text: String = label, style: KeyStyle = KeyStyle.DIGIT, @StringRes description: Int? = null) =
    Key(label, KeyAction.Insert(text), style, description)

private val Clear = Key("C", KeyAction.Clear, KeyStyle.FUNCTION, R.string.key_clear)
private val Backspace = Key("⌫", KeyAction.Backspace, KeyStyle.FUNCTION, R.string.key_delete)
private val Enter = Key("↵", KeyAction.Evaluate, KeyStyle.ACCENT, R.string.key_calculate)
private val OpenBracket = ins("(", style = KeyStyle.FUNCTION)
private val CloseBracket = ins(")", style = KeyStyle.FUNCTION)
private val CursorLeft = Key("◀", KeyAction.CursorLeft, KeyStyle.FUNCTION, R.string.key_cursor_left)
private val CursorRight = Key("▶", KeyAction.CursorRight, KeyStyle.FUNCTION, R.string.key_cursor_right)
private val Equals = ins("=", style = KeyStyle.FUNCTION, description = R.string.key_equals)

/*
 * All three pages share one frame, so keys you use everywhere never move when you swipe:
 *
 *   C  (  )  ⌫  ·        top row: clear, brackets, delete
 *   ·  ·  ·  ·  ·
 *   ·  ·  ·  ·  ·
 *   ·  ·  ·  =  ·        equals (Basic and Letters)
 *   ·  ·  ◀  ▶  ↵        cursor keys (Scientific and Letters), calculate
 *
 * The top-right cell is each page's own most-used key. Basic has no room for the
 * cursor keys; it keeps xʸ and ans in those two cells instead.
 */
private val TopRow = listOf(Clear, OpenBracket, CloseBracket, Backspace)

/** Basic page: digits, the four operations, plus the fraction bar and x that school maths needs most. */
val BasicKeys: List<List<Key>> = listOf(
    TopRow + ins("÷", style = KeyStyle.OPERATOR, description = R.string.key_divide),
    listOf(ins("7"), ins("8"), ins("9"), ins("x", style = KeyStyle.FUNCTION), ins("×", style = KeyStyle.OPERATOR, description = R.string.key_times)),
    listOf(ins("4"), ins("5"), ins("6"), ins("a/b", "/", KeyStyle.FUNCTION, R.string.key_fraction_bar), ins("−", style = KeyStyle.OPERATOR, description = R.string.key_minus)),
    listOf(ins("1"), ins("2"), ins("3"), Equals, ins("+", style = KeyStyle.OPERATOR, description = R.string.key_plus)),
    listOf(ins("0"), ins(".", description = R.string.key_decimal_point), ins("xʸ", "^", KeyStyle.FUNCTION, R.string.key_power), ins("ans", style = KeyStyle.FUNCTION, description = R.string.key_ans), Enter),
)

/** Scientific page: functions and constants. Inverse functions sit right below their partner. */
val ScientificKeys: List<List<Key>> = listOf(
    TopRow + ins("π", description = R.string.key_pi),
    listOf(ins("sin", "sin("), ins("cos", "cos("), ins("tan", "tan("), ins("√", "√(", description = R.string.key_sqrt), ins("e")),
    listOf(ins("sin⁻¹", "asin("), ins("cos⁻¹", "acos("), ins("tan⁻¹", "atan("), ins("x²", "^2", description = R.string.key_squared), ins("x⁻¹", "^(−1)", description = R.string.key_reciprocal)),
    listOf(ins("ln", "ln("), ins("log", "log("), ins("|x|", "abs(", description = R.string.key_abs), ins("n!", "!", description = R.string.key_factorial), ins("%", description = R.string.key_percent)),
    listOf(ins("eˣ", "exp("), ins("10ˣ", "10^("), CursorLeft, CursorRight, Enter),
).map { row -> row.map { if (it.style == KeyStyle.DIGIT) it.copy(style = KeyStyle.FUNCTION) else it } }

/** Letters page: unknowns and separators for systems of equations, plus stored-variable letters. */
val LetterKeys: List<List<Key>> = listOf(
    TopRow + ins(";", "; ", description = R.string.key_next_equation),
    listOf(ins("x"), ins("y"), ins("z"), ins("a"), ins("b")),
    listOf(ins("c"), ins("d"), ins("g"), ins("h"), ins("k")),
    listOf(ins("m"), ins("n"), ins("p"), Equals, ins("r")),
    listOf(ins("s"), ins("t"), CursorLeft, CursorRight, Enter),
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
    val description = key.description?.let { stringResource(it) }
    // The decimal key types a comma in German; the parser reads both.
    val isDecimalKey = key.action == KeyAction.Insert(".")
    val label = if (isDecimalKey) stringResource(R.string.decimal_separator) else key.label
    val action = if (isDecimalKey) KeyAction.Insert(label) else key.action
    // Keys give way a little and round off while pressed, like a physical button.
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(stiffness = Spring.StiffnessHigh), label = "keyScale")
    val corner by animateDpAsState(if (pressed) 28.dp else 16.dp, spring(stiffness = Spring.StiffnessHigh), label = "keyCorner")
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onKey(action)
        },
        modifier = modifier
            .padding(3.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics { description?.let { contentDescription = it } },
        interactionSource = interaction,
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = content,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                style = if (label.length > 2) MathType.keySmall else MathType.key,
                color = Color.Unspecified,
            )
        }
    }
}
