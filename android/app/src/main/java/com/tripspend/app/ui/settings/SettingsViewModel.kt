package com.tripspend.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tripspend.app.R
import com.tripspend.app.data.repository.CurrencyRepository
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.data.seed.DemoSeedLoader
import com.tripspend.app.data.settings.AppLanguage
import com.tripspend.app.data.settings.SettingsRepository
import com.tripspend.app.domain.model.CurrencyInfo
import com.tripspend.app.ui.common.UiMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import java.io.IOException
import javax.inject.Inject

data class SettingsUiState(
    val isLoading: Boolean = true,
    val baseCurrency: String = "",
    val language: AppLanguage = AppLanguage.SYSTEM,
    val currencies: List<CurrencyInfo> = emptyList(),
    val isWorking: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val currencyRepository: CurrencyRepository,
    private val expenseRepository: ExpenseRepository,
    private val seedLoader: DemoSeedLoader,
) : ViewModel() {

    private val isWorking = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        currencyRepository.observeCurrencies(),
        isWorking,
    ) { settings, currencies, working ->
        SettingsUiState(
            isLoading = false,
            baseCurrency = settings.baseCurrency,
            language = settings.language,
            currencies = currencies,
            isWorking = working,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    init {
        viewModelScope.launch { currencyRepository.refresh() }
    }

    /** Cambia la moneda base y reconvierte los gastos con la tasa de su fecha. */
    fun setBaseCurrency(code: String) {
        if (code == uiState.value.baseCurrency) return
        viewModelScope.launch {
            settingsRepository.setBaseCurrency(code)
            _message.value = UiMessage(R.string.base_currency_changed, listOf(code))
            runWorking { expenseRepository.rebase(code) }
        }
    }

    /** Guarda el idioma en DataStore. La pantalla lo aplica con AppCompatDelegate. */
    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsRepository.setLanguage(language) }
    }

    fun loadDemoData() {
        viewModelScope.launch {
            runWorking {
                try {
                    val count = seedLoader.load()
                    _message.value = UiMessage(R.plurals.demo_loaded, listOf(count), count)
                    // Los que no tengan tasa guardada se convierten si hay conexión
                    expenseRepository.convertPending()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: IOException) {
                    _message.value = UiMessage(R.string.demo_error)
                } catch (e: SerializationException) {
                    _message.value = UiMessage(R.string.demo_error)
                } catch (e: IllegalArgumentException) {
                    _message.value = UiMessage(R.string.demo_error)
                }
            }
        }
    }

    fun deleteAllExpenses() {
        viewModelScope.launch {
            runWorking { expenseRepository.deleteAll() }
            _message.value = UiMessage(R.string.all_deleted)
        }
    }

    fun messageShown() {
        _message.value = null
    }

    private suspend fun runWorking(block: suspend () -> Unit) {
        isWorking.value = true
        try {
            block()
        } finally {
            isWorking.value = false
        }
    }
}
