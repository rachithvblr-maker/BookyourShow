package com.doomsday.launcher.core

import kotlin.math.pow

/** A small calculator: + - * / % ^ and brackets. Returns null for anything that is not a sum. */
object MathEval {
    fun eval(input: String): Double? {
        val source = input.replace(" ", "").replace('×', '*').replace('÷', '/')
        if (source.isEmpty() || source.length > 80 || source.none { it in "+-*/%^" }) return null
        var at = 0
        fun peek(): Char = source.getOrElse(at) { ' ' }

        fun sum(): Double {
            fun factor(): Double {
                if (peek() == '-') { at++; return -factor() }
                if (peek() == '+') { at++; return factor() }
                val base = if (peek() == '(') {
                    at++
                    val inner = sum()
                    require(peek() == ')')
                    at++
                    inner
                } else {
                    val start = at
                    while (peek().isDigit() || peek() == '.') at++
                    source.substring(start, at).toDouble()
                }
                if (peek() == '^') { at++; return base.pow(factor()) }
                return base
            }
            fun term(): Double {
                var value = factor()
                while (peek() in "*/%") {
                    val op = source[at++]
                    val next = factor()
                    value = when (op) { '*' -> value * next; '/' -> value / next; else -> value % next }
                }
                return value
            }
            var value = term()
            while (peek() == '+' || peek() == '-') {
                val op = source[at++]
                value = if (op == '+') value + term() else value - term()
            }
            return value
        }

        return runCatching { sum().takeIf { at == source.length && it.isFinite() } }.getOrNull()
    }

    fun show(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else "%.6f".format(value).trimEnd('0')
}

/** Units as multiples of a base unit; temperature is handled on its own. */
object Units {
    val groups: Map<String, List<Pair<String, Double>>> = linkedMapOf(
        "Length" to listOf("m" to 1.0, "km" to 1000.0, "cm" to 0.01, "mile" to 1609.344, "ft" to 0.3048, "inch" to 0.0254),
        "Weight" to listOf("kg" to 1.0, "g" to 0.001, "lb" to 0.45359237, "oz" to 0.028349523),
        "Data" to listOf("GB" to 1024.0, "MB" to 1.0, "KB" to 1.0 / 1024, "TB" to 1048576.0),
        "Temperature" to listOf("°C" to 0.0, "°F" to 0.0, "K" to 0.0)
    )

    fun convert(group: String, value: Double, from: Int, to: Int): Double {
        val units = groups.getValue(group)
        if (group != "Temperature") return value * units[from].second / units[to].second
        val celsius = when (from) { 0 -> value; 1 -> (value - 32) * 5 / 9; else -> value - 273.15 }
        return when (to) { 0 -> celsius; 1 -> celsius * 9 / 5 + 32; else -> celsius + 273.15 }
    }
}
