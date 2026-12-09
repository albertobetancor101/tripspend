package com.tripspend.app.ui.expenses.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.tripspend.app.R
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.data.settings.SettingsRepository
import com.tripspend.app.domain.ExpenseConverter
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.ui.common.UiMessage
import com.tripspend.app.ui.common.UiState
import com.tripspend.app.ui.common.messageRes
import com.tripspend.app.ui.navigation.ExpenseDetailRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DetailEvent {
    data object Deleted : DetailEvent
}

/** Detalle de un gasto (CU2): ver, convertir si está pendiente y eliminar. */
@HiltViewModel
class ExpenseDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ExpenseRepository,
    private val settingsRepository: SettingsRepository,
    private val converter: ExpenseConverter,
) : ViewModel() {

    val expenseId: Long = savedStateHandle.toRoute<ExpenseDetailRoute>().id

    /** Se ignora el "no encontrado" tras borrar, para no mostrar un error mientras se cierra. */
    private var deleting = false

    val uiState: StateFlow<UiState<Expense>> = repository.observeExpense(expenseId)
        .map { expense ->
            when {
                expense != null -> UiState.Success(expense)
                deleting -> UiState.Loading
                else -> UiState.Error(R.string.expense_not_found)
            }
        }
        .catch { emit(UiState.Error(R.string.error_database)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private val _isConverting = MutableStateFlow(false)
    val isConverting: StateFlow<Boolean> = _isConverting.asStateFlow()

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun convertNow() {
        val expense = (uiState.value as? UiState.Success)?.data ?: return
        if (_isConverting.value) return
        viewModelScope.launch {
            _isConverting.value = true
            val base = settingsRepository.current().baseCurrency
            val outcome = converter.convert(expense, base)
            if (outcome.error == null) {
                repository.save(outcome.expense)
                _message.value = UiMessage(R.string.expense_converted)
            } else {
                _message.value = UiMessage(
                    R.string.conversion_failed_with,
                    listOf(UiMessage(outcome.error.messageRes())),
                )
            }
            _isConverting.value = false
        }
    }

    fun delete() {
        viewModelScope.launch {
            deleting = true
            repository.delete(expenseId)
            _events.send(DetailEvent.Deleted)
        }
    }

    fun messageShown() {
        _message.value = null
    }
}
