package com.example.grammar

import kotlin.math.pow

data class CalcResult(
    val expression: String,
    val formattedValue: String,
    val subtitle: String
)

object InstantCalculator {

    private data class UnitDef(val factor: Double, val category: String, val label: String)

    private val units = mapOf(
        "km" to UnitDef(1000.0, "len", "km"),
        "m" to UnitDef(1.0, "len", "m"),
        "cm" to UnitDef(0.01, "len", "cm"),
        "mm" to UnitDef(0.001, "len", "mm"),
        "mil" to UnitDef(1609.344, "len", "mil"),
        "mi" to UnitDef(1609.344, "len", "mil"),
        "ft" to UnitDef(0.3048, "len", "ft"),
        "in" to UnitDef(0.0254, "len", "inç"),
        "inc" to UnitDef(0.0254, "len", "inç"),
        "kg" to UnitDef(1000.0, "mass", "kg"),
        "g" to UnitDef(1.0, "mass", "g"),
        "lb" to UnitDef(453.59237, "mass", "lb"),
        "oz" to UnitDef(28.3495, "mass", "oz"),
        "l" to UnitDef(1.0, "vol", "L"),
        "lt" to UnitDef(1.0, "vol", "L"),
        "ml" to UnitDef(0.001, "vol", "mL"),
        "gal" to UnitDef(3.78541, "vol", "gal"),
        "gb" to UnitDef(1024.0, "data", "GB"),
        "mb" to UnitDef(1.0, "data", "MB"),
        "kb" to UnitDef(1.0 / 1024.0, "data", "KB"),
        "tb" to UnitDef(1024.0 * 1024.0, "data", "TB"),
        "saat" to UnitDef(3600.0, "time", "saat"),
        "h" to UnitDef(3600.0, "time", "saat"),
        "dk" to UnitDef(60.0, "time", "dk"),
        "min" to UnitDef(60.0, "time", "dk"),
        "sn" to UnitDef(1.0, "time", "sn"),
        "s" to UnitDef(1.0, "time", "sn")
    )

    private val phoneLikeGuardRegex = Regex(
        """^(?:\+\d[\d\s\-()]{5,}|0\d{2,3}[\s\-]\d{3}[\s\-]?\d{2}[\s\-]?\d{2}|\(\d{3}\)\s*\d{3}[\s\-]\d{4}|\d{3}-\d{3}-\d{4})$"""
    )
    private val yuzdeRegex = Regex("""^(\d+(?:\.\d+)?)\s+yuzde\s+(\d+(?:\.\d+)?)$""")
    private val whitespaceRegex = Regex("\\s+")

    fun evaluate(rawInput: String): CalcResult? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.startsWith(".")) return null
        if (phoneLikeGuardRegex.matches(trimmed)) return null

        // Try unit conversion first: e.g. "100 km mil", "30 c f", "72 kg lb"
        tryUnitConversion(trimmed)?.let { return it }

        // Normalize natural Turkish math words so user doesn't need symbol layer
        val prepared = ZarTokenizer.normalize(trimmed)
            .replace(" carpi ", " * ")
            .replace(" bolu ", " / ")
            .replace(" arti ", " + ")
            .replace(" eksi ", " - ")
            .replace("x", "*")
            .replace(',', '.')

        // Handle "25 yuzde 480" -> 25% of 480
        val yuzdeMatch = yuzdeRegex.matchEntire(prepared)
        if (yuzdeMatch != null) {
            val pct = yuzdeMatch.groupValues[1].toDoubleOrNull() ?: return null
            val base = yuzdeMatch.groupValues[2].toDoubleOrNull() ?: return null
            val ans = (pct / 100.0) * base
            return CalcResult(trimmed, formatNumber(ans), "${formatNumber(pct)}% × ${formatNumber(base)}")
        }

        // Must contain at least one digit and one operator to be treated as math
        if (!prepared.any { it.isDigit() }) return null
        if (!prepared.any { it in "+-*/^%" }) return null
        if (prepared.any { it.isLetter() }) return null

        val value = try {
            Parser(prepared).parseExpression()
        } catch (_: Exception) {
            null
        } ?: return null

        if (value.isNaN() || value.isInfinite()) return null
        return CalcResult(
            expression = trimmed,
            formattedValue = formatNumber(value),
            subtitle = "Anlık hesaplama · kopyalamak veya aktarmak için dokun"
        )
    }

    private fun tryUnitConversion(trimmed: String): CalcResult? {
        val norm = ZarTokenizer.normalize(trimmed).replace(',', '.')
        val parts = norm.split(whitespaceRegex).filter { it != "to" && it != "icin" }
        if (parts.size != 3) return null
        val amount = parts[0].toDoubleOrNull() ?: return null
        val from = parts[1]
        val to = parts[2]

        // Temperature special cases
        if ((from == "c" || from == "celsius") && (to == "f" || to == "fahrenheit")) {
            val res = amount * 9.0 / 5.0 + 32.0
            return CalcResult(trimmed, "${formatNumber(res)} °F", "${formatNumber(amount)} °C → °F")
        }
        if ((from == "f" || from == "fahrenheit") && (to == "c" || to == "celsius")) {
            val res = (amount - 32.0) * 5.0 / 9.0
            return CalcResult(trimmed, "${formatNumber(res)} °C", "${formatNumber(amount)} °F → °C")
        }
        if (from == "c" && to == "k") {
            val res = amount + 273.15
            return CalcResult(trimmed, "${formatNumber(res)} K", "${formatNumber(amount)} °C → K")
        }

        val uFrom = units[from] ?: return null
        val uTo = units[to] ?: return null
        if (uFrom.category != uTo.category) return null
        val converted = amount * uFrom.factor / uTo.factor
        return CalcResult(
            expression = trimmed,
            formattedValue = "${formatNumber(converted)} ${uTo.label}",
            subtitle = "${formatNumber(amount)} ${uFrom.label} → ${uTo.label}"
        )
    }

    private fun formatNumber(value: Double): String {
        val rounded = kotlin.math.round(value * 10000.0) / 10000.0
        return if (rounded == rounded.toLong().toDouble()) {
            rounded.toLong().toString()
        } else {
            rounded.toBigDecimal().stripTrailingZeros().toPlainString()
        }
    }

    private class Parser(private val src: String) {
        private var pos = 0

        fun parseExpression(): Double {
            val result = parseAddSub()
            skipSpaces()
            if (pos != src.length) throw IllegalArgumentException("Unexpected trailing char")
            return result
        }

        private fun parseAddSub(): Double {
            var x = parseMulDiv()
            while (true) {
                skipSpaces()
                x = when {
                    eat('+') -> x + parseMulDiv()
                    eat('-') -> x - parseMulDiv()
                    else -> return x
                }
            }
        }

        private fun parseMulDiv(): Double {
            var x = parsePower()
            while (true) {
                skipSpaces()
                x = when {
                    eat('*') -> x * parsePower()
                    eat('/') -> {
                        val d = parsePower()
                        if (d == 0.0) Double.NaN else x / d
                    }
                    eat('%') -> x % parsePower()
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            var x = parseUnary()
            skipSpaces()
            if (eat('^')) {
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseUnary(): Double {
            skipSpaces()
            if (eat('+')) return parseUnary()
            if (eat('-')) return -parseUnary()
            if (eat('(')) {
                val x = parseAddSub()
                skipSpaces()
                if (!eat(')')) throw IllegalArgumentException("Missing ')'")
                return x
            }
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] == '.')) pos++
            if (start == pos) throw IllegalArgumentException("Expected number")
            return src.substring(start, pos).toDouble()
        }

        private fun skipSpaces() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun eat(ch: Char): Boolean {
            if (pos < src.length && src[pos] == ch) {
                pos++
                return true
            }
            return false
        }
    }
}
