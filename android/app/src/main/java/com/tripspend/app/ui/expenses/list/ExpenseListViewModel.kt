package com.tripspend.app.ui.expenses.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripspend.app.R
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.data.repository.FilterRepository
import com.tripspend.app.data.settings.SettingsRepository
import com.tripspend.app.domain.DayGroup
import com.tripspend.app.domain.ExpenseCalculator
import com.tripspend.app.domain.ExpenseSummary
import com.tripspend.app.domain.model.ExpenseFilter
import com.tripspend.app.ui.common.UiMessage
import com.tripspend.app.ui.common.UiState
import com.tripspend.app.ui.common.messageRes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExpenseListContent(
    val groups: List<DayGroup>,
    /** Total de los gastos visibles (con el filtro aplicado). */
    val summary: ExpenseSummary,
    val filter: ExpenseFilter,
    /** Total de gastos guardados sin filtrar. */
    val totalCount: Int,
    /** Pendientes de todo el viaje (para el botón Convertir pendientes). */
    val pendingTotal: Int,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExpenseListViewModel @Inject constructor(
    private val expenseRepository: ExpenseRepository,
    private val filterRepository: FilterRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val reloads = MutableStateFlow(0)

    val uiState: StateFlow<UiState<ExpenseListContent>> = reloads
        .flatMapLatest {
            combine(
                expenseRepository.observeExpenses(),
                filterRepository.filter,
                settingsRepository.settings.map { it.baseCurrency },
            ) { all, filter, base ->
                if (all.isEmpty()) {
                    UiState.Empty
                } else {
                    val visible = ExpenseCalculator.filter(all, filter)
                    UiState.Success(
                        ExpenseListContent(
                            groups = ExpenseCalculator.groupByDay(visible, base),
                            summary = ExpenseCalculator.summarize(visible, base),
                            filter = filter,
                            totalCount = all.size,
                            pendingTotal = ExpenseCalculator.summarize(all, base).pendingCount,
                        ),
                    )
                }
            }.catch { emit(UiState.Error(R.string.error_database)) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private val _isConverting = MutableStateFlow(false)
    val isConverting: StateFlow<Boolean> = _isConverting.asStateFlow()

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    fun retry() {
        reloads.value++
    }

    fun updateFilter(filter: ExpenseFilter) = filterRepository.update(filter)

    fun clearFilter() = filterRepository.clear()

    /** Convierte los pendientes (por ejemplo, al volver la conexión) e informa del resultado. */
    fun convertPending() {
        if (_isConverting.value) return
        viewModelScope.launch {
            _isConverting.value = true
            val report = expenseRepository.convertPending()
            _isConverting.value = false
            _message.value = when {
                report.error != null && report.converted == 0 ->
                    UiMessage(R.string.conversion_failed_with, listOf(UiMessage(report.error.messageRes())))
                report.converted == 0 -> UiMessage(R.string.nothing_pending)
                else -> UiMessage(R.plurals.converted_report, listOf(report.converted), report.converted)
            }
        }
    }

    fun messageShown() {
        _message.value = null
    }
}
