package io.github.borisbrock.mathkit.core

import kotlin.math.max

/**
 * A formula as it is drawn: fractions stacked, exponents raised, roots
 * under a radical sign. Built from the plain text the core already
 * produces ("x^2 + (3/2)x", "(−3 − √17)/4"), so every result and step can
 * be shown in 2D without changing how it is computed.
 */
sealed interface MathNode {
    data class Text(val text: String) : MathNode
    data class Row(val items: List<MathNode>) : MathNode
    data class Fraction(val numerator: MathNode, val denominator: MathNode) : MathNode
    data class Power(val base: MathNode, val exponent: MathNode) : MathNode
    data class Root(val radicand: MathNode) : MathNode
    data class Brackets(val content: MathNode) : MathNode
}

/** Reads display text into a [MathNode] tree. Anything it does not understand stays plain text. */
object MathDisplay {

    private const val OPERATORS = "+−-×÷=±≈<>≤≥;|·:"

    fun parse(text: String): MathNode = try {
        Reader(text).readAll()
    } catch (e: RuntimeException) {
        MathNode.Text(text)
    }

    /** True when [text] has something to draw in 2D; plain text is shown as it is. */
    fun needsLayout(text: String): Boolean = text.any { it == '^' || it == '/' || it == '√' }

    private class Reader(private val s: String) {
        private var i = 0

        fun readAll(): MathNode = readRow(closing = null)

        /** Reads items until [closing] (or the end) and applies ^ and / inside this level. */
        private fun readRow(closing: Char?): MathNode {
            val items = mutableListOf<MathNode>()
            while (i < s.length) {
                val c = s[i]
                when {
                    c == closing -> break
                    c == ')' -> { items += MathNode.Text(")"); i++ }
                    c == '^' -> {
                        i++
                        val base = items.removeLastOrNull() ?: MathNode.Text("")
                        items += MathNode.Power(base, readOperand(exponent = true))
                    }
                    c == '/' -> {
                        i++
                        skipSpaces()
                        // Spaces before the slash belong to the fraction, not to the text.
                        while (items.lastOrNull() == SPACE) items.removeAt(items.lastIndex)
                        val numerator = items.removeLastOrNull()
                        if (numerator == null) {
                            items += MathNode.Text("/")
                        } else {
                            items += MathNode.Fraction(strip(numerator), readOperand(exponent = false))
                        }
                    }
                    else -> items += readAtom()
                }
            }
            return row(items)
        }

        /** The next atom, for an exponent or a denominator: "2" of "2x", or a bracket group without its brackets. */
        private fun readOperand(exponent: Boolean): MathNode {
            if (i >= s.length) return MathNode.Text("")
            if (s[i] == '−' || s[i] == '-') {
                i++
                return row(listOf(MathNode.Text("−"), readOperand(exponent)))
            }
            if (s[i].isDigit()) return MathNode.Text(readNumber())
            if (s[i] == '(') return strip(readAtom())
            if (s[i] == '√') return readAtom()
            // A letter: exponents take one letter ("e^x"), denominators take the whole word ("x/ab").
            if (exponent) { i++; return MathNode.Text(s[i - 1].toString()) }
            return readAtom()
        }

        private fun readAtom(): MathNode {
            val c = s[i]
            return when {
                c == '(' -> {
                    i++
                    val content = readRow(closing = ')')
                    if (i < s.length && s[i] == ')') {
                        i++
                        // "(3/2)x": a stacked fraction needs no brackets, unless it is raised to a power.
                        if (content is MathNode.Fraction && (i >= s.length || s[i] != '^')) content
                        else MathNode.Brackets(content)
                    } else {
                        row(listOf(MathNode.Text("("), content))
                    }
                }
                c == '√' -> {
                    i++
                    if (i < s.length && s[i] == '(') MathNode.Root(strip(readAtom()))
                    else if (i < s.length && s[i].isDigit()) MathNode.Root(MathNode.Text(readNumber()))
                    else if (i < s.length && isWordChar(i)) MathNode.Root(MathNode.Text(readWord()))
                    else MathNode.Text("√")
                }
                c.isWhitespace() -> { while (i < s.length && s[i].isWhitespace()) i++; SPACE }
                c in OPERATORS || (c == ',' && !isDecimalComma(i)) -> { i++; MathNode.Text(c.toString()) }
                else -> {
                    val word = readWord()
                    // A function call like sin(x) stays together, so "sin(x)/2" puts all of it on top.
                    if (word.length >= 2 && word.all { it.isLetter() } && i < s.length && s[i] == '(') {
                        row(listOf(MathNode.Text(word), readAtom()))
                    } else {
                        MathNode.Text(word)
                    }
                }
            }
        }

        private fun readNumber(): String {
            val start = i
            while (i < s.length && (s[i].isDigit() || ((s[i] == '.' || s[i] == ',') && isDecimalComma(i)))) i++
            return s.substring(start, i)
        }

        private fun readWord(): String {
            val start = i
            while (i < s.length && isWordChar(i)) i++
            if (i == start) i++
            return s.substring(start, i)
        }

        private fun isWordChar(k: Int): Boolean {
            val c = s[k]
            if (c == ',' || c == '.') return isDecimalComma(k)
            return !c.isWhitespace() && c !in OPERATORS && c !in "()^/√"
        }

        private fun isDecimalComma(k: Int) = k > 0 && s[k - 1].isDigit() && k + 1 < s.length && s[k + 1].isDigit()

        private fun skipSpaces() {
            while (i < s.length && s[i].isWhitespace()) i++
        }
    }

    private val SPACE = MathNode.Text(" ")

    /** Brackets around a numerator, denominator or exponent are not drawn: the layout shows the grouping. */
    private fun strip(node: MathNode): MathNode = if (node is MathNode.Brackets) node.content else node

    private fun row(items: List<MathNode>): MathNode {
        // Join neighbouring plain texts, so they are measured and drawn as one run.
        // Spaces stay separate: long formulas wrap there.
        val merged = mutableListOf<MathNode>()
        for (item in items) {
            val last = merged.lastOrNull()
            if (item is MathNode.Text && last is MathNode.Text && item.text.isNotBlank() && last.text.isNotBlank()) merged[merged.lastIndex] = MathNode.Text(last.text + item.text)
            else if (item is MathNode.Row) merged += item.items
            else merged += item
        }
        return merged.singleOrNull() ?: MathNode.Row(merged)
    }
}

/** What to draw: text runs and strokes, in a box measured from the baseline of the first line. */
data class MathBox(val width: Float, val ascent: Float, val descent: Float, val items: List<MathDraw>) {
    val height: Float get() = ascent + descent

    fun shifted(dx: Float, dy: Float) = items.map { it.shifted(dx, dy) }
}

sealed interface MathDraw {
    fun shifted(dx: Float, dy: Float): MathDraw

    /** [text] drawn at [size] with its baseline at ([x], [baseline]). */
    data class Glyphs(val x: Float, val baseline: Float, val text: String, val size: Float) : MathDraw {
        override fun shifted(dx: Float, dy: Float) = copy(x = x + dx, baseline = baseline + dy)
    }

    /** A line through [points] (x0, y0, x1, y1, ...), [width] thick. */
    data class Stroke(val points: List<Float>, val width: Float) : MathDraw {
        override fun shifted(dx: Float, dy: Float) = copy(points = points.mapIndexed { k, v -> if (k % 2 == 0) v + dx else v + dy })
    }
}

/**
 * Lays out a [MathNode] at font size [size]. [widthOf] measures a text run
 * at a given size. Long formulas wrap at spaces when wider than [maxWidth].
 * Coordinates grow to the right and down, with y = 0 at the first baseline.
 */
class MathLayout(private val size: Float, private val widthOf: (String, Float) -> Float) {

    fun layout(node: MathNode, maxWidth: Float = Float.POSITIVE_INFINITY): MathBox {
        val parts = if (node is MathNode.Row) node.items else listOf(node)
        val boxes = parts.map { box(it, size) }
        val lines = mutableListOf<List<MathBox>>()
        var line = mutableListOf<MathBox>()
        var width = 0f
        // Break at a space: best after ";", then before "=", so each line starts a new part.
        var anyBreak = -1
        var goodBreak = -1
        var bestBreak = -1
        fun textAt(k: Int) = (parts.getOrNull(k) as? MathNode.Text)?.text
        for ((k, b) in boxes.withIndex()) {
            val isSpace = textAt(k)?.isBlank() == true
            if (isSpace) {
                anyBreak = line.size
                if (textAt(k + 1) in RELATIONS) goodBreak = line.size
                if (textAt(k - 1)?.endsWith(";") == true) bestBreak = line.size
            }
            val at = listOf(bestBreak, goodBreak, anyBreak).firstOrNull { it > 0 } ?: -1
            if (width + b.width > maxWidth && at > 0 && !isSpace) {
                // Move everything after the break to a new line.
                val carried = line.subList(at + 1, line.size).toMutableList()
                lines += line.subList(0, at).toList()
                line = carried
                width = carried.sumOf { it.width.toDouble() }.toFloat()
                anyBreak = -1
                goodBreak = -1
                bestBreak = -1
            }
            line += b
            width += b.width
        }
        lines += line
        val rows = lines.map { hbox(it) }
        if (rows.size == 1) return rows[0]
        val gap = size * 0.3f
        val items = mutableListOf<MathDraw>()
        var y = 0f
        for ((k, r) in rows.withIndex()) {
            if (k > 0) y += rows[k - 1].descent + gap + r.ascent
            items += r.shifted(0f, y)
        }
        return MathBox(rows.maxOf { it.width }, rows[0].ascent, y + rows.last().descent, items)
    }

    private companion object {
        val RELATIONS = setOf("=", "≈", "<", ">", "≤", "≥")
    }

    private fun ascentOf(s: Float) = s * 0.75f
    private fun descentOf(s: Float) = s * 0.25f
    private fun axisOf(s: Float) = s * 0.28f
    private fun ruleOf(s: Float) = max(1f, s * 0.06f)

    private fun box(node: MathNode, s: Float): MathBox = when (node) {
        is MathNode.Text -> text(node.text, s)
        is MathNode.Row -> hbox(node.items.map { box(it, s) })
        is MathNode.Fraction -> fraction(node, s)
        is MathNode.Power -> power(node, s)
        is MathNode.Root -> root(node, s)
        is MathNode.Brackets -> brackets(node, s)
    }

    private fun text(t: String, s: Float) = MathBox(widthOf(t, s), ascentOf(s), descentOf(s), listOf(MathDraw.Glyphs(0f, 0f, t, s)))

    private fun hbox(boxes: List<MathBox>): MathBox {
        if (boxes.isEmpty()) return MathBox(0f, ascentOf(size), descentOf(size), emptyList())
        val items = mutableListOf<MathDraw>()
        var x = 0f
        for (b in boxes) {
            items += b.shifted(x, 0f)
            x += b.width
        }
        return MathBox(x, boxes.maxOf { it.ascent }, boxes.maxOf { it.descent }, items)
    }

    private fun smaller(s: Float, factor: Float) = max(size * 0.55f, s * factor)

    private fun fraction(f: MathNode.Fraction, s: Float): MathBox {
        val inner = smaller(s, 0.85f)
        val num = box(f.numerator, inner)
        val den = box(f.denominator, inner)
        val pad = s * 0.12f
        val gap = s * 0.14f
        val rule = ruleOf(s)
        val axis = axisOf(s)
        val width = max(num.width, den.width) + 2 * pad
        val numBaseline = -axis - rule / 2 - gap - num.descent
        val denBaseline = -axis + rule / 2 + gap + den.ascent
        val items = num.shifted((width - num.width) / 2, numBaseline) +
            den.shifted((width - den.width) / 2, denBaseline) +
            MathDraw.Stroke(listOf(pad / 2, -axis, width - pad / 2, -axis), rule)
        // A little room on both sides, so neighbouring fractions do not touch.
        val side = s * 0.06f
        return MathBox(width + 2 * side, -numBaseline + num.ascent, denBaseline + den.descent, items.map { it.shifted(side, 0f) })
    }

    private fun power(p: MathNode.Power, s: Float): MathBox {
        val base = box(p.base, s)
        val exp = box(p.exponent, smaller(s, 0.7f))
        val shift = max(s * 0.4f, base.ascent - exp.ascent * 0.55f)
        val items = base.items + exp.shifted(base.width + s * 0.03f, -shift)
        return MathBox(base.width + s * 0.03f + exp.width, max(base.ascent, shift + exp.ascent), max(base.descent, exp.descent - shift), items)
    }

    private fun root(r: MathNode.Root, s: Float): MathBox {
        val inner = box(r.radicand, s)
        val rule = ruleOf(s)
        val gap = s * 0.12f
        val signWidth = s * 0.55f
        val top = -(inner.ascent + gap + rule / 2)
        val bottom = inner.descent
        val mid = (top + bottom) / 2 + (bottom - top) * 0.15f
        val end = signWidth + inner.width + s * 0.08f
        val sign = MathDraw.Stroke(
            listOf(0f, mid, signWidth * 0.25f, mid - s * 0.06f, signWidth * 0.55f, bottom, signWidth, top, end, top),
            rule,
        )
        return MathBox(end + s * 0.05f, -top + rule / 2, bottom, inner.shifted(signWidth, 0f) + sign)
    }

    private fun brackets(b: MathNode.Brackets, s: Float): MathBox {
        val inner = box(b.content, s)
        // Brackets around one line of text are the font's own; taller content gets drawn brackets.
        if (inner.ascent <= ascentOf(s) * 1.4f && inner.descent <= descentOf(s) * 1.05f) {
            val open = text("(", s)
            val close = text(")", s)
            return hbox(listOf(open, inner, close))
        }
        val w = s * 0.32f
        val top = -inner.ascent - s * 0.05f
        val bottom = inner.descent + s * 0.05f
        val rule = ruleOf(s)
        val open = MathDraw.Stroke(arc(w * 0.8f, w * 0.2f, top, bottom), rule)
        val close = MathDraw.Stroke(arc(w * 0.2f, w * 0.8f, top, bottom).let { pts ->
            pts.mapIndexed { k, v -> if (k % 2 == 0) v + w + inner.width else v }
        }, rule)
        return MathBox(2 * w + inner.width, -top, bottom, listOf(open) + inner.shifted(w, 0f) + close)
    }

    /** A bracket curve from ([edge], top) bulging out to [bulge] and back to ([edge], bottom). */
    private fun arc(edge: Float, bulge: Float, top: Float, bottom: Float): List<Float> {
        val pts = mutableListOf<Float>()
        val steps = 12
        for (k in 0..steps) {
            val t = k.toFloat() / steps
            val y = top + (bottom - top) * t
            val curve = 4 * t * (1 - t) // 0 at the ends, 1 in the middle
            pts += edge + (bulge - edge) * curve
            pts += y
        }
        return pts
    }
}
