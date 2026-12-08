package com.example.myapplication.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.example.myapplication.calculator.*
import com.example.myapplication.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

class CalculatorViewModel(application: Application, private val saved: SavedStateHandle) : AndroidViewModel(application) {
    private val reducer = CalculatorReducer()
    private val dao = HistoryDatabase.get(application).historyDao()
    private val _state = MutableStateFlow(CalculatorState(
        expression = saved["expression"] ?: "", result = saved["result"] ?: "0",
        evaluated = saved["evaluated"] ?: false, lastExpression = saved["lastExpression"] ?: "",
        error = saved["error"]
    ))
    val state = _state.asStateFlow()
    val history = dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun dispatch(action: CalculatorAction) {
        val before = _state.value
        val next = reducer.reduce(before, action)
        _state.value = next
        saved["expression"] = next.expression
        saved["result"] = next.result
        saved["evaluated"] = next.evaluated
        saved["lastExpression"] = next.lastExpression
        saved["error"] = next.error
        if (action == CalculatorAction.Equals && !before.evaluated && next.evaluated) {
            viewModelScope.launch {
                try { dao.insertAndTrim(HistoryEntry(expression = next.lastExpression, result = next.result)) }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { _state.update { it.copy(error = "结果已计算，历史保存失败") } }
            }
        }
    }

    fun deleteHistory(ids: List<Long>?, onError: () -> Unit) {
        viewModelScope.launch {
            try {
                if (ids == null) dao.clear() else dao.deleteByIds(ids)
            }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { onError() }
        }
    }
}
