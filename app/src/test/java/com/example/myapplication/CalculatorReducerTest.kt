package com.example.myapplication

import com.example.myapplication.calculator.*
import org.junit.Assert.*
import org.junit.Test

class CalculatorReducerTest {
    private val reducer = CalculatorReducer()
    private fun keys(vararg actions: CalculatorAction): CalculatorState =
        actions.fold(CalculatorState()) { state, action -> reducer.reduce(state, action) }
    private fun edit(expression: String, action: CalculatorAction) = reducer.reduce(CalculatorState(expression = expression), action)

    @Test fun duplicateDecimalIsIgnored() { assertEquals("1.2", edit("1.2", CalculatorAction.Decimal).expression) }
    @Test fun initialDecimalGetsLeadingZero() { assertEquals("0.", edit("", CalculatorAction.Decimal).expression) }
    @Test fun digitReplacesLeadingZero() { assertEquals("5", edit("0", CalculatorAction.Digit('5')).expression) }
    @Test fun digitLimit() { assertNotNull(edit("123456789012", CalculatorAction.Digit('3')).error) }
    @Test fun operatorReplacement() {
        assertEquals("5*", edit("5+", CalculatorAction.Operator('*')).expression)
        assertEquals("-", edit("-", CalculatorAction.Operator('*')).expression)
        assertEquals("(-", edit("(-", CalculatorAction.Operator('/')).expression)
    }
    @Test fun unarySign() { assertEquals("-5", edit("5", CalculatorAction.ToggleSign).expression) }
    @Test fun unarySignTwice() { assertEquals("5", edit("-5", CalculatorAction.ToggleSign).expression) }
    @Test fun signOfSecondOperand() { assertEquals("5--3", edit("5-3", CalculatorAction.ToggleSign).expression) }
    @Test fun signAfterMultiply() { assertEquals("5*-", edit("5*", CalculatorAction.ToggleSign).expression) }
    @Test fun clearResetsAllState() { assertEquals(CalculatorState(), edit("5+3", CalculatorAction.Clear)) }
    @Test fun backspace() { assertEquals("12", edit("123", CalculatorAction.Backspace).expression) }
    @Test fun backspaceOnEmpty() { assertEquals("", edit("", CalculatorAction.Backspace).expression) }
    @Test fun errorRetainsEditableInput() {
        val error = edit("8/0", CalculatorAction.Equals)
        assertEquals("除数不能为零", error.error)
        val fixed = reducer.reduce(reducer.reduce(error, CalculatorAction.Backspace), CalculatorAction.Digit('2'))
        assertEquals("4", reducer.reduce(fixed, CalculatorAction.Equals).result)
    }
    @Test fun digitStartsNewCalculation() {
        val result = edit("2+3", CalculatorAction.Equals)
        assertEquals("7", reducer.reduce(result, CalculatorAction.Digit('7')).expression)
    }
    @Test fun operatorContinuesResult() {
        val result = edit("2+3", CalculatorAction.Equals)
        assertEquals("5*", reducer.reduce(result, CalculatorAction.Operator('*')).expression)
    }
    @Test fun repeatedEqualsDoesNotRecalculate() {
        val result = edit("2+3", CalculatorAction.Equals)
        assertEquals(result, reducer.reduce(result, CalculatorAction.Equals))
    }
    @Test fun historyReuse() {
        val reused = keys(CalculatorAction.UseResult("14"), CalculatorAction.Operator('+'), CalculatorAction.Digit('1'), CalculatorAction.Equals)
        assertEquals("15", reused.result)
    }
    @Test fun parenthesisOpensAndCloses() {
        assertEquals("(", edit("", CalculatorAction.Parenthesis).expression)
        assertEquals("(2+3)", edit("(2+3", CalculatorAction.Parenthesis).expression)
    }
    @Test fun implicitMultiplicationIsRejected() {
        assertNotNull(edit("(2)", CalculatorAction.Digit('3')).error)
    }
    @Test fun expressionLengthLimit() {
        assertNotNull(edit("1+".repeat(128), CalculatorAction.Digit('3')).error)
    }
    @Test fun pasteReplacesInputAndWaitsForEquals() {
        val pasted = edit("42", CalculatorAction.Paste(" （２＋３） × ４ "))
        assertEquals("(2+3)*4", pasted.expression)
        assertFalse(pasted.evaluated)
        assertEquals("20", reducer.reduce(pasted, CalculatorAction.Equals).result)
    }
    @Test fun invalidPasteKeepsCurrentInput() {
        val pasted = edit("12+3", CalculatorAction.Paste("2 + xyz"))
        assertEquals("12+3", pasted.expression)
        assertNotNull(pasted.error)
    }
    @Test fun scientificFunctionCanWrapTheResult() {
        val result = edit("40+41", CalculatorAction.Equals)
        val wrapped = reducer.reduce(result, CalculatorAction.Function(ScientificFunction.SQRT))
        assertEquals("sqrt(81)", wrapped.expression)
        assertEquals("9", reducer.reduce(wrapped, CalculatorAction.Equals).result)
    }
    @Test fun exponentWithNegativeOperand() {
        val result = keys(CalculatorAction.Digit('2'), CalculatorAction.Operator('^'),
            CalculatorAction.ToggleSign, CalculatorAction.Digit('3'), CalculatorAction.Equals)
        assertEquals("0.125", result.result)
    }
    @Test fun scientificFunctionTokenCanBeDeleted() {
        assertEquals("2+", edit("2+sin(", CalculatorAction.Backspace).expression)
    }
}
