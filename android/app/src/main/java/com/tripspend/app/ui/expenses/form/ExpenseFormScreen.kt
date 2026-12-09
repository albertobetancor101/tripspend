package com.tripspend.app.ui.expenses.form

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tripspend.app.R
import com.tripspend.app.domain.model.Category
import com.tripspend.app.ui.common.CurrencyPickerDialog
import com.tripspend.app.ui.common.Formatters
import com.tripspend.app.ui.common.LoadingView
import com.tripspend.app.ui.common.MessageView
import com.tripspend.app.ui.common.currentLocale
import com.tripspend.app.ui.common.icon
import com.tripspend.app.ui.common.labelRes
import com.tripspend.app.ui.common.messageRes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Formulario para crear o editar un gasto (CU1). [onSaved] recibe el texto a mostrar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormScreen(
    onBack: () -> Unit,
    onSaved: (String) -> Unit,
    viewModel: ExpenseFormViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalContext.current.resources

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is FormEvent.Saved -> {
                    val text = when {
                        event.placeNotFound -> resources.getString(R.string.place_not_found)
                        event.pending -> resources.getString(R.string.expense_saved_pending)
                        else -> resources.getString(R.string.expense_saved)
                    }
                    onSaved(text)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (state.isEditing) R.string.form_edit_title else R.string.form_new_title),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        when {
            state.isLoadingExpense -> LoadingView(Modifier.padding(padding))
            state.notFound -> MessageView(
                icon = Icons.Filled.SearchOff,
                title = stringResource(R.string.expense_not_found),
                actionLabel = stringResource(R.string.action_back),
                onAction = onBack,
                modifier = Modifier.padding(padding),
            )
            else -> FormContent(
                state = state,
                viewModel = viewModel,
                modifier = Modifier.padding(padding),
            )
        }
    }

    state.saveConversionError?.let { error ->
        ConversionErrorDialog(
            message = stringResource(error.messageRes()),
            onRetry = { viewModel.save() },
            onSavePending = { viewModel.save(asPending = true) },
            onDismiss = viewModel::dismissConversionError,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormContent(
    state: ExpenseFormUiState,
    viewModel: ExpenseFormViewModel,
    modifier: Modifier = Modifier,
) {
    val draft = state.draft
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val locale = currentLocale()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Importe y moneda
        val amountErrorText = state.amountError?.let { stringResource(it.messageRes()) }
        OutlinedTextField(
            value = draft.amountText,
            onValueChange = viewModel::onAmountChange,
            label = { Text(stringResource(R.string.field_amount)) },
            isError = amountErrorText != null,
            supportingText = amountErrorText?.let { { Text(it) } },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier
                .fillMaxWidth()
                .semantics { if (amountErrorText != null) error(amountErrorText) },
        )

        val currencyLabel = stringResource(R.string.field_currency)
        val currencyName = Formatters.currencyName(draft.currency, draft.currency, locale)
        OutlinedButton(
            onClick = { showCurrencyPicker = true },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "$currencyLabel: ${draft.currency}, $currencyName" },
        ) {
            Icon(Icons.Filled.CurrencyExchange, contentDescription = null)
            Text(
                text = "$currencyLabel: ${draft.currency} · $currencyName",
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        // Concepto
        OutlinedTextField(
            value = draft.concept,
            onValueChange = viewModel::onConceptChange,
            label = { Text(stringResource(R.string.field_concept)) },
            isError = state.conceptError,
            supportingText = if (state.conceptError) {
                { Text(stringResource(R.string.concept_error_empty)) }
            } else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        // Categoría: icono + texto en cada chip
        Text(
            text = stringResource(R.string.field_category),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Category.entries.forEach { category ->
                FilterChip(
                    selected = draft.category == category,
                    onClick = { viewModel.onCategoryChange(category) },
                    label = { Text(stringResource(category.labelRes)) },
                    leadingIcon = { Icon(category.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                )
            }
        }

        // Fecha
        val dateLabel = stringResource(R.string.field_date)
        val dateText = Formatters.date(draft.date, locale)
        OutlinedButton(
            onClick = { showDatePicker = true },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "$dateLabel: $dateText" },
        ) {
            Icon(Icons.Filled.CalendarMonth, contentDescription = null)
            Text("$dateLabel: $dateText", modifier = Modifier.padding(start = 8.dp))
        }

        ConversionPreviewCard(state = state, onRetry = viewModel::retryRate)

        LocationSection(state = state, viewModel = viewModel)

        Button(
            onClick = { viewModel.save() },
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.saving), modifier = Modifier.padding(start = 8.dp))
            } else {
                Text(stringResource(R.string.action_save))
            }
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            currencies = state.currencies,
            selectedCode = draft.currency,
            onSelect = {
                viewModel.onCurrencyChange(it)
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false },
        )
    }
    if (showDatePicker) {
        ExpenseDatePicker(
            initial = draft.date,
            onConfirm = {
                viewModel.onDateChange(it)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }
}

/** Muestra el importe convertido con la tasa de la fecha, o el error con Reintentar. */
@Composable
private fun ConversionPreviewCard(state: ExpenseFormUiState, onRetry: () -> Unit) {
    val locale = currentLocale()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.conversion_preview_title),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
            when (val rate = state.rateState) {
                RateState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(stringResource(R.string.conversion_loading), modifier = Modifier.padding(start = 8.dp))
                }
                is RateState.Failed -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text(
                            text = stringResource(rate.error.messageRes()),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    Text(
                        stringResource(R.string.conversion_can_save_pending),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
                }
                is RateState.Ready -> {
                    val converted = state.convertedAmount
                    if (converted == null) {
                        Text(stringResource(R.string.conversion_enter_amount))
                    } else {
                        Text(
                            text = stringResource(
                                R.string.conversion_result,
                                Formatters.money(converted, state.baseCurrency, locale),
                            ),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    if (rate.rate.base == rate.rate.quote) {
                        Text(stringResource(R.string.conversion_same_currency), style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(
                            text = stringResource(
                                R.string.conversion_rate_info,
                                rate.rate.base,
                                Formatters.rate(rate.rate.rate, locale),
                                rate.rate.quote,
                                Formatters.date(rate.rate.date, locale),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

/** Ubicación actual opcional; si no hay permiso o GPS, se escribe el lugar a mano. */
@Composable
private fun LocationSection(state: ExpenseFormUiState, viewModel: ExpenseFormViewModel) {
    val draft = state.draft
    val locale = currentLocale()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results -> viewModel.onLocationPermissionResult(results.values.any { it }) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.location_section),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.semantics { heading() },
        )

        if (draft.hasCoordinates) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = stringResource(
                        if (draft.coordinatesFromGps) R.string.location_obtained else R.string.location_saved,
                        Formatters.coordinate(draft.latitude!!, locale),
                        Formatters.coordinate(draft.longitude!!, locale),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 8.dp),
                )
                IconButton(onClick = viewModel::removeLocation) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_location))
                }
            }
        } else if (state.locationStatus == LocationStatus.LOCATING) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.locating), modifier = Modifier.padding(start = 8.dp))
            }
        } else {
            OutlinedButton(
                onClick = {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.MyLocation, contentDescription = null)
                Text(stringResource(R.string.use_current_location), modifier = Modifier.padding(start = 8.dp))
            }
        }

        val warning = when (state.locationStatus) {
            LocationStatus.DENIED -> R.string.location_permission_denied
            LocationStatus.UNAVAILABLE -> R.string.location_unavailable
            else -> null
        }
        if (warning != null && !draft.hasCoordinates) {
            Text(
                text = stringResource(warning),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        // Campo manual: siempre disponible si no hay coordenadas del GPS
        if (!draft.coordinatesFromGps) {
            OutlinedTextField(
                value = draft.placeName,
                onValueChange = viewModel::onPlaceChange,
                label = { Text(stringResource(R.string.field_place)) },
                placeholder = { Text(stringResource(R.string.field_place_hint)) },
                supportingText = { Text(stringResource(R.string.field_place_help)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ConversionErrorDialog(
    message: String,
    onRetry: () -> Unit,
    onSavePending: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.ErrorOutline, contentDescription = null) },
        title = { Text(stringResource(R.string.conversion_error_title)) },
        text = { Text(stringResource(R.string.conversion_error_body, message)) },
        confirmButton = {
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
                TextButton(onClick = onSavePending) { Text(stringResource(R.string.save_as_pending)) }
            }
        },
    )
}

/** Selector de fecha que no permite fechas futuras (no hay cotización para ellas). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDatePicker(
    initial: LocalDate,
    onConfirm: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val todayMillis = LocalDate.now().toUtcMillis()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial.toUtcMillis(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let { onConfirm(it.toLocalDate()) } ?: onDismiss() },
            ) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    ) {
        DatePicker(state = pickerState)
    }
}

fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

fun Long.toLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
