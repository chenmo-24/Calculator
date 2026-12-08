package com.example.myapplication.calculator

data class CalculatorState(
    val expression: String = "",
    val result: String = "0",
    val error: String? = null,
    val evaluated: Boolean = false,
    val lastExpression: String = ""
)

sealed interface CalculatorAction {
    data class Digit(val value: Char) : CalculatorAction
    data class Operator(val value: Char) : CalculatorAction
    data class UseResult(val value: String) : CalculatorAction
    data class Paste(val value: String) : CalculatorAction
    data class Function(val value: ScientificFunction) : CalculatorAction
    data class Constant(val value: Char) : CalculatorAction
    data object Decimal : CalculatorAction
    data object ToggleSign : CalculatorAction
    data object Backspace : CalculatorAction
    data object Clear : CalculatorAction
    data object Equals : CalculatorAction
    data object Parenthesis : CalculatorAction
}

/** Single state transition for each key. Kept separate so input rules can be unit tested. */
class CalculatorReducer(private val engine: CalculatorEngine = CalculatorEngine()) {
    fun reduce(state: CalculatorState, action: CalculatorAction): CalculatorState {
        if (action == CalculatorAction.Clear) return CalculatorState()
        if (action == CalculatorAction.Equals) {
            if (state.evaluated) return state
            return try {
                state.copy(result = engine.evaluate(state.expression), error = null,
                    evaluated = true, lastExpression = state.expression)
            } catch (e: CalculationException) { state.copy(error = e.message) }
        }
        if (action is CalculatorAction.UseResult) {
            return CalculatorState(expression = action.value, result = action.value, evaluated = true)
        }
        if (action is CalculatorAction.Paste) {
            return try {
                val expression = engine.normalize(action.value)
                engine.evaluateNormalized(expression)
                CalculatorState(expression = expression)
            } catch (e: CalculationException) {
                state.copy(error = e.message)
            }
        }
        val expression = if (state.evaluated) {
            if (action is CalculatorAction.Digit || action == CalculatorAction.Decimal ||
                action is CalculatorAction.Constant || action == CalculatorAction.Parenthesis) "" else state.result
        } else state.expression
        val next = when (action) {
            is CalculatorAction.Digit -> {
                if (action.value !in '0'..'9') return state
                if (expression.lastOrNull()?.let { it in ")πe" } == true) {
                    return state.copy(error = "请先输入运算符")
                }
                val number = trailingNumber(expression)
                val significant = number.filter(Char::isDigit).trimStart('0')
                if (significant.length >= 12) return state.copy(error = "每个数字最多输入 12 位有效数字")
                if (number == "0") expression.dropLast(1) + action.value else expression + action.value
            }
            CalculatorAction.Decimal -> {
                if (expression.lastOrNull()?.let { it in ")πe" } == true) {
                    return state.copy(error = "请先输入运算符")
                }
                val number = trailingNumber(expression)
                if ('.' in number) return state.copy(error = null)
                expression + if (number.isEmpty()) "0." else "."
            }
            is CalculatorAction.Operator -> {
                if (action.value !in OPERATORS) return state
                if (expression.isEmpty() || expression.endsWith('(')) {
                    if (action.value == '-') expression + "-" else expression
                } else if (expression.last() in OPERATORS) {
                    // Replace the trailing operator chain without leaving a lone unary sign.
                    val base = expression.trimEnd { it in OPERATORS }
                    if (base.isEmpty() || base.endsWith('(')) {
                        if (action.value == '-') base + "-" else expression
                    } else base + action.value
                } else expression + action.value
            }
            is CalculatorAction.Function -> {
                val prefix = "${action.value.token}("
                when {
                    state.evaluated -> prefix + state.result + ")"
                    canStartOperand(expression) -> expression + prefix
                    else -> return state.copy(error = "请先输入运算符")
                }
            }
            is CalculatorAction.Constant -> {
                if (action.value !in "πe") return state
                if (!canStartOperand(expression)) return state.copy(error = "请先输入运算符")
                expression + action.value
            }
            CalculatorAction.ToggleSign -> {
                val number = trailingNumber(expression)
                if (number.isEmpty()) {
                    if (expression.lastOrNull()?.let { it in ")πe" } == true) "-($expression)"
                    else if (expression.endsWith('-') &&
                        (expression.length == 1 || expression[expression.lastIndex - 1] in "${OPERATORS}(")) expression.dropLast(1)
                    else expression + "-"
                } else {
                    val start = expression.length - number.length
                    val unary = start > 0 && expression[start - 1] == '-' &&
                        (start == 1 || expression[start - 2] in "${OPERATORS}(")
                    if (unary) expression.removeRange(start - 1, start)
                    else expression.substring(0, start) + "-" + number
                }
            }
            CalculatorAction.Backspace -> {
                val function = ScientificFunction.entries.firstOrNull { expression.endsWith("${it.token}(") }
                expression.dropLast(function?.let { it.token.length + 1 } ?: 1)
            }
            CalculatorAction.Parenthesis -> {
                val open = expression.count { it == '(' } - expression.count { it == ')' }
                if (canStartOperand(expression)) expression + "("
                else if (open > 0) expression + ")"
                else return state.copy(error = "请先输入运算符")
            }
            else -> expression
        }
        if (next.length > 256) return state.copy(error = "算式过长，最多 256 个字符")
        return state.copy(expression = next, error = null, evaluated = false)
    }

    private fun trailingNumber(value: String): String =
        value.takeLastWhile { it.isDigit() || it == '.' }

    private fun canStartOperand(expression: String): Boolean =
        expression.isEmpty() || expression.last() in "${OPERATORS}("

    private companion object {
        const val OPERATORS = "+-*/^"
    }
}
