package com.example.myapplication

import com.example.myapplication.calculator.*
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class CalculatorEngineTest(private val expression: String, private val expected: String) {
    @Test fun evaluatesWithDocumentedRules() { assertEquals(expected, CalculatorEngine().evaluate(expression)) }
    companion object {
        @JvmStatic @Parameterized.Parameters(name = "{0} = {1}")
        fun cases(): List<Array<String>> = listOf(
            arrayOf("12+8", "20"), arrayOf("20-7", "13"), arrayOf("7*8", "56"),
            arrayOf("12/4", "3"), arrayOf("2+3*4", "14"), arrayOf("20/5*2", "8"),
            arrayOf("10-3-2", "5"), arrayOf("0.1+0.2", "0.3"), arrayOf("-5+2", "-3"),
            arrayOf("2*-3", "-6"), arrayOf("5--3", "8"), arrayOf("1/3", "0.3333333333"),
            arrayOf("2/3", "0.6666666667"), arrayOf("1.200+0.800", "2"),
            arrayOf("(2+3)*4", "20"), arrayOf("-(2+3)", "-5"),
            arrayOf("((2+3)*4)/2", "10"), arrayOf("−5×2+12÷3", "-6"),
            arrayOf("-0.0", "0"), arrayOf("999999999999+1", "1000000000000"),
            arrayOf(".5+.25", "0.75"), arrayOf("12.", "12"),
            arrayOf("1/3*3", "0.9999999999"), arrayOf("1.12345678905", "1.1234567891"),
            arrayOf("（２＋３） × ４÷２", "10"), arrayOf("2+3*2^3", "26"),
            arrayOf("2^3^2", "512"), arrayOf("-2^2", "-4"), arrayOf("(-2)^2", "4"),
            arrayOf("2^-3", "0.125"), arrayOf("0.1^25*10^25", "1"),
            arrayOf("9^0.5", "3"), arrayOf("log(100)+ln(e)", "3"),
            arrayOf("SIN(30)+cos(60)+tan(45)", "2"), arrayOf("√(81)-1", "8"),
            arrayOf("π", "3.1415926536"), arrayOf("tan(-135)", "1")
        )
    }
}

class CalculatorErrorTest {
    private fun invalid(value: String, message: String) {
        try { CalculatorEngine().evaluate(value); throw AssertionError("Expected failure: $value") }
        catch (e: CalculationException) { assertEquals(message, e.message) }
    }
    @Test fun zeroDivision() = invalid("8/0", "除数不能为零")
    @Test fun decimalZeroDivision() = invalid("8/-0.00", "除数不能为零")
    @Test fun emptyExpression() = invalid("", "请输入算式")
    @Test fun incompleteExpression() = invalid("2+", "算式不完整")
    @Test fun missingParenthesis() = invalid("(2+3", "括号不匹配")
    @Test fun extraParenthesis() = invalid("2+3)", "算式格式不正确")
    @Test fun repeatedDecimal() = invalid("1.2.3", "算式格式不正确")
    @Test fun unsupportedCharacters() = invalid("2a3", "算式格式不正确")
    @Test fun longInput() = invalid("1".repeat(257), "算式过长，最多 256 个字符")
    @Test fun nestingLimit() = invalid("(".repeat(33) + "1" + ")".repeat(33), "括号或符号嵌套过深")
    @Test fun oversizedResult() = invalid("9".repeat(64) + "*99", "结果过大，请缩小数值")
    @Test fun scientificDomains() {
        invalid("sqrt(-1)", "负数不能开平方")
        invalid("log(0)", "对数的真数必须大于零")
        invalid("tan(270)", "该角度的正切值无定义")
        invalid("0^-1", "零不能取负次幂")
        invalid("(-1)^0.5", "该运算没有有限的实数结果")
        invalid("2^257", "指数绝对值最多为 256")
    }
}
