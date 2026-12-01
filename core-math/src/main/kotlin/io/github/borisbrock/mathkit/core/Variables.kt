package io.github.borisbrock.mathkit.core

/** Rules for stored variables. */
object Variables {
    /**
     * Letters a value can be stored in. x, y and z stay free as unknowns for
     * equations and systems, and e is Euler's number.
     */
    val storable: List<String> = ('a'..'w').filter { it != 'e' }.map { it.toString() }

    fun isStorable(name: String) = name in storable

    /** Compact text for saving a value: "r:3/4" exactly, or "d:0.1" approximately. */
    fun encode(v: Value): String = when (v) {
        is Value.Exact -> "r:" + v.r.num + "/" + v.r.den
        is Value.Approx -> "d:" + v.d.toString()
    }

    fun decode(s: String): Value? = try {
        when {
            s.startsWith("r:") -> {
                val (n, d) = s.substring(2).split("/")
                Value.Exact(Rational.of(n.toBigInteger(), d.toBigInteger()))
            }
            s.startsWith("d:") -> Value.Approx(s.substring(2).toDouble())
            else -> null
        }
    } catch (e: RuntimeException) {
        null
    }
}
