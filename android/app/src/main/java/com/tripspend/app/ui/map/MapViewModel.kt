package com.tripspend.app.ui.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripspend.app.R
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.data.repository.FilterRepository
import com.tripspend.app.data.settings.SettingsRepository
import com.tripspend.app.domain.ExpenseCalculator
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseFilter
import com.tripspend.app.ui.common.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class MapContent(
    /** Gastos con coordenadas que cumplen el filtro activo. */
    val markers: List<Expense>,
    /** Gastos filtrados que no se dibujan por no tener coordenadas. */
    val withoutLocation: Int,
    val filter: ExpenseFilter,
    val selected: Expense?,
)

/** Mapa de gastos (CU3). Respeta el mismo filtro que la lista. */
@HiltViewModel
class MapViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    expenseRepository: ExpenseRepository,
    filterRepository: FilterRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val selectedId = savedStateHandle.getStateFlow(KEY_SELECTED, NO_SELECTION)

    val uiState: StateFlow<UiState<MapContent>> = combine(
        expenseRepository.observeExpenses(),
        filterRepository.filter,
        selectedId,
    ) { all, filter, selected ->
        val visible = ExpenseCalculator.filter(all, filter)
        if (visible.isEmpty()) {
            UiState.Empty
        } else {
            val (withCoordinates, withoutCoordinates) = visible.partition { it.coordinates != null }
            UiState.Success(
                MapContent(
                    markers = withCoordinates,
                    withoutLocation = withoutCoordinates.size,
                    filter = filter,
                    selected = withCoordinates.firstOrNull { it.id == selected },
                ),
            )
        }
    }
        .catch { emit(UiState.Error(R.string.error_database)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    /** Moneda base para mostrar el importe convertido en la tarjeta. */
    val baseCurrency: StateFlow<String> = settingsRepository.settings
        .map { it.baseCurrency }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    fun select(id: Long) {
        savedStateHandle[KEY_SELECTED] = id
    }

    fun clearSelection() {
        savedStateHandle[KEY_SELECTED] = NO_SELECTION
    }

    private companion object {
        const val KEY_SELECTED = "selected_expense"
        const val NO_SELECTION = -1L
    }
}
