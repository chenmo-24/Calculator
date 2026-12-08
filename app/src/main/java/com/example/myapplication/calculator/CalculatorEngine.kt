package com.example.myapplication.calculator

import java.math.BigDecimal
import java.math.RoundingMode

class CalculationException(message: String) : IllegalArgumentException(message)

/** Pure Kotlin recursive-descent parser. No Android dependencies or script execution. */
class CalculatorEngine {
    fun evaluate(expression: String): String {
        val source = expression.replace('×', '*').replace('÷', '/').replace('−', '-')
            .filterNot { it.isWhitespace() }
        if (source.isEmpty()) throw CalculationException("请输入算式")
        if (source.length > 256) throw CalculationException("算式过长，最多 256 个字符")
        val value = Parser(source).parse()
        val rounded = if (value.scale() > 10) value.setScale(10, RoundingMode.HALF_UP) else value
        val result = rounded.stripTrailingZeros().toPlainString()
        if (result.length > 64) throw CalculationException("结果过大，请缩小数值")
        return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else result
    }

    private class Parser(private val source: String) {
        private var position = 0
        private var depth = 0

        fun parse(): BigDecimal {
            val value = expression()
            if (position != source.length) throw CalculationException("算式格式不正确")
            return value
        }

        // expression := term (('+' | '-') term)*
        private fun expression(): BigDecimal {
            var value = term()
            while (position < source.length) {
                value = when (source[position]) {
                    '+' -> { position++; value.add(term()) }
                    '-' -> { position++; value.subtract(term()) }
                    else -> return value
                }
            }
            return value
        }

        // term := factor (('*' | '/') factor)*
        private fun term(): BigDecimal {
            var value = factor()
            while (position < source.length) {
                value = when (source[position]) {
                    '*' -> { position++; value.multiply(factor()) }
                    '/' -> {
                        position++
                        val divisor = factor()
                        if (divisor.compareTo(BigDecimal.ZERO) == 0) {
                            throw CalculationException("除数不能为零")
                        }
                        value.divide(divisor, 10, RoundingMode.HALF_UP)
                    }
                    else -> return value
                }
            }
            return value
        }

        // factor := ('+' | '-')? factor | '(' expression ')' | number
        private fun factor(): BigDecimal {
            if (position >= source.length) throw CalculationException("算式不完整")
            if (++depth > 32) throw CalculationException("括号或符号嵌套过深")
            try {
                return when (source[position]) {
                    '+' -> { position++; factor() }
                    '-' -> { position++; factor().negate() }
                    '(' -> {
                        position++
                        val value = expression()
                        if (position >= source.length || source[position] != ')') {
                            throw CalculationException("括号不匹配")
                        }
                        position++
                        value
                    }
                    else -> number()
                }
            } finally { depth-- }
        }

        private fun number(): BigDecimal {
            val start = position
            var digits = 0
            var decimal = false
            while (position < source.length) {
                val c = source[position]
                when {
                    c in '0'..'9' -> digits++
                    c == '.' && !decimal -> decimal = true
                    else -> break
                }
                position++
            }
            if (digits == 0) throw CalculationException("算式格式不正确")
            return try { BigDecimal(source.substring(start, position)) }
            catch (_: NumberFormatException) { throw CalculationException("数字格式不正确") }
        }
    }
}
