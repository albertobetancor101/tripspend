package com.tripspend.app.ui.expenses.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.tripspend.app.data.location.LocationDataSource
import com.tripspend.app.data.location.PlaceGeocoder
import com.tripspend.app.data.repository.CurrencyRepository
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.data.settings.SettingsRepository
import com.tripspend.app.domain.AmountError
import com.tripspend.app.domain.AmountValidation
import com.tripspend.app.domain.AmountValidator
import com.tripspend.app.domain.ExpenseConverter
import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.CurrencyInfo
import com.tripspend.app.domain.model.DataResult
import com.tripspend.app.domain.model.ExchangeRate
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseStatus
import com.tripspend.app.domain.model.RemoteError
import com.tripspend.app.ui.navigation.ExpenseFormRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import javax.inject.Inject

/** Borrador del formulario tal como lo escribe el usuario. */
data class FormDraft(
    val amountText: String = "",
    val currency: String = "",
    val concept: String = "",
    val category: Category = Category.FOOD,
    val date: LocalDate = LocalDate.now(),
    val placeName: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    /** true si las coordenadas vienen del GPS (no se borran al editar el texto del lugar). */
    val coordinatesFromGps: Boolean = false,
) {
    val hasCoordinates: Boolean get() = latitude != null && longitude != null
}

/** Estado de la tasa para la conversión previa. */
sealed interface RateState {
    data object Loading : RateState
    data class Ready(val rate: ExchangeRate, val requestedDate: LocalDate) : RateState
    data class Failed(val error: RemoteError) : RateState
}

enum class LocationStatus { IDLE, LOCATING, DENIED, UNAVAILABLE }

data class ExpenseFormUiState(
    val isEditing: Boolean = false,
    val isLoadingExpense: Boolean = false,
    val notFound: Boolean = false,
    val draft: FormDraft = FormDraft(),
    val baseCurrency: String = "",
    val currencies: List<CurrencyInfo> = emptyList(),
    val amountError: AmountError? = null,
    val conceptError: Boolean = false,
    val rateState: RateState = RateState.Loading,
    /** Importe convertido si el importe es válido y la tasa está lista. */
    val convertedAmount: BigDecimal? = null,
    val locationStatus: LocationStatus = LocationStatus.IDLE,
    val isSaving: Boolean = false,
    /** Si no es null, se muestra el diálogo con Reintentar / Guardar como pendiente. */
    val saveConversionError: RemoteError? = null,
)

sealed interface FormEvent {
    data class Saved(val pending: Boolean, val placeNotFound: Boolean) : FormEvent
}

@HiltViewModel
class ExpenseFormViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val expenseRepository: ExpenseRepository,
    private val currencyRepository: CurrencyRepository,
    private val settingsRepository: SettingsRepository,
    private val converter: ExpenseConverter,
    private val locationDataSource: LocationDataSource,
    private val geocoder: PlaceGeocoder,
) : ViewModel() {

    private val editingId: Long? = savedStateHandle.toRoute<ExpenseFormRoute>().id.takeIf { it > 0 }

    /** Gasto original (en edición) para reutilizar su tasa si no cambian moneda ni fecha. */
    private var original: Expense? = null

    private val draft = MutableStateFlow(restoreDraft())
    private val showErrors = MutableStateFlow(savedStateHandle[KEY_SHOW_ERRORS] ?: false)
    private val rateState = MutableStateFlow<RateState>(RateState.Loading)
    private val transient = MutableStateFlow(
        ExpenseFormUiState(isEditing = editingId != null, isLoadingExpense = editingId != null),
    )
    private val baseCurrency = settingsRepository.settings.map { it.baseCurrency }.distinctUntilChanged()
    private val rateRetries = MutableStateFlow(0)

    private val _events = Channel<FormEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    val uiState: StateFlow<ExpenseFormUiState> = combine(
        transient,
        draft,
        showErrors,
        rateState,
        combine(baseCurrency, currencyRepository.observeCurrencies(), ::Pair),
    ) { screen, draft, showErrors, rate, (baseCode, currencies) ->
        val validation = AmountValidator.validate(draft.amountText)
        val amount = (validation as? AmountValidation.Valid)?.amount
        val readyRate = (rate as? RateState.Ready)?.rate
        screen.copy(
            draft = draft,
            baseCurrency = baseCode,
            currencies = currencies,
            amountError = (validation as? AmountValidation.Invalid)?.error
                ?.takeIf { showErrors || draft.amountText.isNotBlank() },
            conceptError = showErrors && draft.concept.isBlank(),
            rateState = rate,
            convertedAmount = if (amount != null && readyRate != null) {
                ExpenseConverter.convertAmount(amount, readyRate.rate, readyRate.quote)
            } else null,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), transient.value)

    init {
        viewModelScope.launch { currencyRepository.refresh() }
        viewModelScope.launch { loadOriginal() }
        observeRate()
    }

    // region Edición de campos

    fun onAmountChange(value: String) = updateDraft { it.copy(amountText = value) }
    fun onConceptChange(value: String) = updateDraft { it.copy(concept = value) }
    fun onCategoryChange(value: Category) = updateDraft { it.copy(category = value) }
    fun onCurrencyChange(code: String) = updateDraft { it.copy(currency = code) }
    fun onDateChange(date: LocalDate) = updateDraft { it.copy(date = date) }

    fun onPlaceChange(value: String) = updateDraft {
        // Si el lugar cambia y las coordenadas venían de geocodificarlo, se recalcularán al guardar
        if (it.coordinatesFromGps) it.copy(placeName = value)
        else it.copy(placeName = value, latitude = null, longitude = null)
    }

    fun retryRate() = rateRetries.update { it + 1 }

    // endregion

    // region Ubicación

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) requestCurrentLocation()
        else transient.update { it.copy(locationStatus = LocationStatus.DENIED) }
    }

    fun requestCurrentLocation() {
        if (!locationDataSource.hasPermission()) {
            transient.update { it.copy(locationStatus = LocationStatus.DENIED) }
            return
        }
        viewModelScope.launch {
            transient.update { it.copy(locationStatus = LocationStatus.LOCATING) }
            val coordinates = locationDataSource.currentLocation()
            if (coordinates == null) {
                transient.update { it.copy(locationStatus = LocationStatus.UNAVAILABLE) }
            } else {
                updateDraft {
                    it.copy(
                        latitude = coordinates.latitude,
                        longitude = coordinates.longitude,
                        coordinatesFromGps = true,
                    )
                }
                transient.update { it.copy(locationStatus = LocationStatus.IDLE) }
            }
        }
    }

    fun removeLocation() {
        updateDraft { it.copy(latitude = null, longitude = null, coordinatesFromGps = false) }
        transient.update { it.copy(locationStatus = LocationStatus.IDLE) }
    }

    // endregion

    // region Guardar

    fun dismissConversionError() = transient.update { it.copy(saveConversionError = null) }

    /** Guarda el gasto. Si [asPending] es true, no intenta convertir. */
    fun save(asPending: Boolean = false) {
        val current = uiState.value
        if (current.isSaving) return
        val d = draft.value
        val amount = (AmountValidator.validate(d.amountText) as? AmountValidation.Valid)?.amount
        if (amount == null || d.concept.isBlank() || d.currency.isBlank()) {
            showErrors.value = true
            savedStateHandle[KEY_SHOW_ERRORS] = true
            return
        }
        val base = current.baseCurrency.ifBlank { return }

        viewModelScope.launch {
            transient.update { it.copy(isSaving = true, saveConversionError = null) }

            val (expense, placeNotFound) = buildExpense(d, amount, base)

            val finalExpense = if (asPending) {
                expense.asPending(base)
            } else {
                when (val rate = rateForSave(d, base)) {
                    is DataResult.Success -> ExpenseConverter.applyRate(expense, rate.data)
                    is DataResult.Failure -> {
                        rateState.value = RateState.Failed(rate.error)
                        transient.update { it.copy(isSaving = false, saveConversionError = rate.error) }
                        return@launch
                    }
                }
            }

            expenseRepository.save(finalExpense)
            clearSavedDraft()
            transient.update { it.copy(isSaving = false) }
            _events.send(
                FormEvent.Saved(
                    pending = finalExpense.status == ExpenseStatus.PENDING,
                    placeNotFound = placeNotFound,
                ),
            )
        }
    }

    /** Monta el gasto y, si hay lugar escrito sin coordenadas, intenta localizarlo con Geocoder. */
    private suspend fun buildExpense(d: FormDraft, amount: BigDecimal, base: String): Pair<Expense, Boolean> {
        var latitude = d.latitude
        var longitude = d.longitude
        var placeNotFound = false
        val place = d.placeName.trim()
        if (!d.hasCoordinates && place.isNotEmpty()) {
            val coordinates = geocoder.geocode(place)
            if (coordinates != null) {
                latitude = coordinates.latitude
                longitude = coordinates.longitude
                updateDraft { it.copy(latitude = latitude, longitude = longitude, coordinatesFromGps = false) }
            } else {
                placeNotFound = true
            }
        }
        val expense = Expense(
            id = editingId ?: 0,
            concept = d.concept.trim(),
            amount = amount,
            currency = d.currency,
            category = d.category,
            date = d.date,
            status = ExpenseStatus.PENDING,
            baseCurrency = base,
            placeName = place.ifEmpty { null },
            latitude = latitude,
            longitude = longitude,
        )
        return expense to placeNotFound
    }

    /** Usa la tasa ya cargada si corresponde a la moneda y fecha actuales; si no, la pide. */
    private suspend fun rateForSave(d: FormDraft, base: String): DataResult<ExchangeRate> {
        val ready = rateState.value as? RateState.Ready
        if (ready != null && ready.rate.base == d.currency && ready.rate.quote == base &&
            ready.requestedDate == d.date
        ) {
            return DataResult.Success(ready.rate)
        }
        return converter.rateFor(d.currency, base, d.date)
    }

    // endregion

    /** Pide la tasa cada vez que cambian la moneda, la fecha o la moneda base. */
    private fun observeRate() {
        viewModelScope.launch {
            combine(
                draft.map { it.currency to it.date }.distinctUntilChanged(),
                baseCurrency,
                rateRetries,
            ) { (currency, date), base, _ -> Triple(currency, date, base) }
                .collect { (currency, date, base) ->
                    if (currency.isBlank()) return@collect
                    val stored = original?.takeIf {
                        it.isConverted && it.currency == currency && it.date == date &&
                            it.baseCurrency == base && it.rate != null && it.rateDate != null
                    }
                    if (stored != null) {
                        val rate = ExchangeRate(currency, base, stored.rate!!, stored.rateDate!!)
                        rateState.value = RateState.Ready(rate, date)
                        return@collect
                    }
                    rateState.value = RateState.Loading
                    rateState.value = when (val result = converter.rateFor(currency, base, date)) {
                        is DataResult.Success -> RateState.Ready(result.data, date)
                        is DataResult.Failure -> RateState.Failed(result.error)
                    }
                }
        }
    }

    private suspend fun loadOriginal() {
        val alreadyLoaded = savedStateHandle[KEY_LOADED] ?: false
        if (editingId == null) {
            // Gasto nuevo: la moneda por defecto es la moneda base
            if (draft.value.currency.isBlank()) {
                val base = settingsRepository.current().baseCurrency
                updateDraft { it.copy(currency = base) }
            }
            return
        }
        val expense = expenseRepository.getExpense(editingId)
        original = expense
        if (expense == null) {
            transient.update { it.copy(isLoadingExpense = false, notFound = true) }
            return
        }
        if (!alreadyLoaded) {
            updateDraft {
                FormDraft(
                    amountText = expense.amount.toPlainString(),
                    currency = expense.currency,
                    concept = expense.concept,
                    category = expense.category,
                    date = expense.date,
                    placeName = expense.placeName.orEmpty(),
                    latitude = expense.latitude,
                    longitude = expense.longitude,
                    coordinatesFromGps = expense.placeName.isNullOrBlank() && expense.coordinates != null,
                )
            }
            savedStateHandle[KEY_LOADED] = true
        }
        transient.update { it.copy(isLoadingExpense = false) }
        // Fuerza a reevaluar la tasa ahora que se conoce el gasto original
        retryRate()
    }

    // region Persistencia del borrador (sobrevive a rotación y muerte del proceso)

    private fun updateDraft(transform: (FormDraft) -> FormDraft) {
        draft.update(transform)
        persistDraft(draft.value)
    }

    private fun persistDraft(d: FormDraft) {
        savedStateHandle[KEY_AMOUNT] = d.amountText
        savedStateHandle[KEY_CURRENCY] = d.currency
        savedStateHandle[KEY_CONCEPT] = d.concept
        savedStateHandle[KEY_CATEGORY] = d.category.name
        savedStateHandle[KEY_DATE] = d.date.toEpochDay()
        savedStateHandle[KEY_PLACE] = d.placeName
        savedStateHandle[KEY_LATITUDE] = d.latitude
        savedStateHandle[KEY_LONGITUDE] = d.longitude
        savedStateHandle[KEY_FROM_GPS] = d.coordinatesFromGps
    }

    private fun restoreDraft(): FormDraft {
        val defaults = FormDraft()
        return FormDraft(
            amountText = savedStateHandle[KEY_AMOUNT] ?: defaults.amountText,
            currency = savedStateHandle[KEY_CURRENCY] ?: defaults.currency,
            concept = savedStateHandle[KEY_CONCEPT] ?: defaults.concept,
            category = savedStateHandle.get<String>(KEY_CATEGORY)
                ?.let { runCatching { Category.valueOf(it) }.getOrNull() } ?: defaults.category,
            date = savedStateHandle.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay) ?: defaults.date,
            placeName = savedStateHandle[KEY_PLACE] ?: defaults.placeName,
            latitude = savedStateHandle[KEY_LATITUDE],
            longitude = savedStateHandle[KEY_LONGITUDE],
            coordinatesFromGps = savedStateHandle[KEY_FROM_GPS] ?: false,
        )
    }

    private fun clearSavedDraft() {
        DRAFT_KEYS.forEach { savedStateHandle.remove<Any>(it) }
    }

    // endregion

    private companion object {
        const val KEY_AMOUNT = "draft_amount"
        const val KEY_CURRENCY = "draft_currency"
        const val KEY_CONCEPT = "draft_concept"
        const val KEY_CATEGORY = "draft_category"
        const val KEY_DATE = "draft_date"
        const val KEY_PLACE = "draft_place"
        const val KEY_LATITUDE = "draft_latitude"
        const val KEY_LONGITUDE = "draft_longitude"
        const val KEY_FROM_GPS = "draft_from_gps"
        const val KEY_SHOW_ERRORS = "draft_show_errors"
        const val KEY_LOADED = "draft_loaded"
        val DRAFT_KEYS = listOf(
            KEY_AMOUNT, KEY_CURRENCY, KEY_CONCEPT, KEY_CATEGORY, KEY_DATE, KEY_PLACE,
            KEY_LATITUDE, KEY_LONGITUDE, KEY_FROM_GPS, KEY_SHOW_ERRORS, KEY_LOADED,
        )
    }
}
