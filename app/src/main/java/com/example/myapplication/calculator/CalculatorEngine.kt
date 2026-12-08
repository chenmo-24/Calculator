package com.example.myapplication.calculator

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

class CalculationException(message: String) : IllegalArgumentException(message)

enum class ScientificFunction(val token: String) {
    SIN("sin"), COS("cos"), TAN("tan"), SQRT("sqrt"), LOG("log"), LN("ln")
}

/** Pure Kotlin recursive-descent parser. No Android dependencies or script execution. */
class CalculatorEngine {
    fun evaluate(expression: String): String {
        return evaluateNormalized(normalize(expression))
    }

    internal fun normalize(expression: String): String = buildString {
        for (character in expression) {
            if (character.isWhitespace()) continue
            if (length == 256) throw CalculationException("算式过长，最多 256 个字符")
            append(when (character) {
                '×' -> '*'
                '÷' -> '/'
                '−' -> '-'
                '√' -> "sqrt"
                in '！'..'～' -> (character - 0xFEE0).lowercaseChar()
                else -> character.lowercaseChar()
            })
            if (length > 256) throw CalculationException("算式过长，最多 256 个字符")
        }
    }

    internal fun evaluateNormalized(source: String): String {
        if (source.isEmpty()) throw CalculationException("请输入算式")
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

        // Unary signs bind less tightly than powers, and powers associate to the right.
        private fun factor(): BigDecimal {
            if (position >= source.length) throw CalculationException("算式不完整")
            if (++depth > 32) throw CalculationException("括号或符号嵌套过深")
            try {
                return when (source[position]) {
                    '+' -> { position++; factor() }
                    '-' -> { position++; factor().negate() }
                    else -> {
                        val base = primary()
                        if (source.getOrNull(position) != '^') return base
                        position++
                        power(base, factor())
                    }
                }
            } finally { depth-- }
        }

        private fun primary(): BigDecimal {
            return when (source[position]) {
                '(' -> parenthesized()
                'π' -> { position++; PI }
                'e' -> { position++; E }
                in 'a'..'z' -> {
                    val function = ScientificFunction.entries.firstOrNull {
                        source.startsWith("${it.token}(", position)
                    } ?: throw CalculationException("算式格式不正确")
                    position += function.token.length
                    scientific(function, parenthesized())
                }
                else -> number()
            }
        }

        private fun parenthesized(): BigDecimal {
            position++
            val value = expression()
            if (source.getOrNull(position) != ')') throw CalculationException("括号不匹配")
            position++
            return value
        }

        private fun power(base: BigDecimal, exponent: BigDecimal): BigDecimal {
            if (exponent.abs() > MAX_EXPONENT) throw CalculationException("指数绝对值最多为 256")
            if (base.signum() == 0 && exponent.signum() < 0) throw CalculationException("零不能取负次幂")
            if (exponent.stripTrailingZeros().scale() > 0) {
                return finiteDecimal(Math.pow(base.toDouble(), exponent.toDouble()))
            }
            val integer = exponent.toInt()
            val value = base.pow(abs(integer), POWER_PRECISION)
            val result = if (integer < 0) BigDecimal.ONE.divide(value, POWER_PRECISION) else value
            if (abs(result.scale()) > MAX_POWER_SCALE) {
                throw CalculationException("幂运算的数值范围过大")
            }
            return result
        }

        private fun scientific(function: ScientificFunction, argument: BigDecimal): BigDecimal {
            val value = argument.toDouble()
            val result = when (function) {
                ScientificFunction.SQRT -> {
                    if (argument.signum() < 0) throw CalculationException("负数不能开平方")
                    Math.sqrt(value)
                }
                ScientificFunction.LOG, ScientificFunction.LN -> {
                    if (argument.signum() <= 0) throw CalculationException("对数的真数必须大于零")
                    if (function == ScientificFunction.LOG) Math.log10(value) else Math.log(value)
                }
                ScientificFunction.SIN, ScientificFunction.COS, ScientificFunction.TAN -> {
                    val angle = argument.remainder(FULL_TURN)
                    val radians = Math.toRadians(angle.toDouble())
                    when (function) {
                        ScientificFunction.SIN -> Math.sin(radians)
                        ScientificFunction.COS -> Math.cos(radians)
                        else -> {
                            if (angle.remainder(HALF_TURN).abs().compareTo(RIGHT_ANGLE) == 0) {
                                throw CalculationException("该角度的正切值无定义")
                            }
                            Math.tan(radians)
                        }
                    }
                }
            }
            return finiteDecimal(result)
        }

        private fun finiteDecimal(value: Double): BigDecimal {
            if (!value.isFinite()) throw CalculationException("该运算没有有限的实数结果")
            return BigDecimal.valueOf(value)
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

    private companion object {
        val PI = BigDecimal.valueOf(Math.PI)
        val E = BigDecimal.valueOf(Math.E)
        val MAX_EXPONENT = BigDecimal.valueOf(256)
        val POWER_PRECISION = MathContext(80, RoundingMode.HALF_UP)
        const val MAX_POWER_SCALE = 2048
        val FULL_TURN = BigDecimal.valueOf(360)
        val HALF_TURN = BigDecimal.valueOf(180)
        val RIGHT_ANGLE = BigDecimal.valueOf(90)
    }
}
