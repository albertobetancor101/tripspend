package com.tripspend.app.ui.expenses.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tripspend.app.R
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.ui.common.CategoryBadge
import com.tripspend.app.ui.common.Formatters
import com.tripspend.app.ui.common.LoadingView
import com.tripspend.app.ui.common.MessageEffect
import com.tripspend.app.ui.common.MessageView
import com.tripspend.app.ui.common.UiState
import com.tripspend.app.ui.common.currentLocale
import com.tripspend.app.ui.common.labelRes

/** Detalle de un gasto (CU2). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseDetailScreen(
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDeleted: (String) -> Unit,
    viewModel: ExpenseDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isConverting by viewModel.isConverting.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val resources = LocalContext.current.resources

    MessageEffect(message, snackbarHostState, viewModel::messageShown)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                DetailEvent.Deleted -> onDeleted(resources.getString(R.string.expense_deleted))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (state is UiState.Success) {
                        IconButton(onClick = { onEdit(viewModel.expenseId) }) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (val current = state) {
            UiState.Loading, UiState.Empty -> LoadingView(modifier)
            is UiState.Error -> MessageView(
                icon = Icons.Filled.ErrorOutline,
                title = stringResource(current.messageRes),
                actionLabel = stringResource(R.string.action_back),
                onAction = onBack,
                modifier = modifier,
            )
            is UiState.Success -> DetailContent(
                expense = current.data,
                isConverting = isConverting,
                onConvert = viewModel::convertNow,
                modifier = modifier,
            )
        }
    }

    if (confirmDelete) {
        val concept = (state as? UiState.Success)?.data?.concept.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_body, concept)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun DetailContent(
    expense: Expense,
    isConverting: Boolean,
    onConvert: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val notSpecified = stringResource(R.string.detail_not_specified)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(expense.category, size = 56.dp)
            Column(Modifier.padding(start = 16.dp)) {
                Text(
                    text = expense.concept,
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = Formatters.money(expense.amount, expense.currency, locale),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        StatusCard(expense, isConverting, onConvert)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                DetailRow(stringResource(R.string.detail_category), stringResource(expense.category.labelRes))
                DetailRow(stringResource(R.string.detail_date), Formatters.longDate(expense.date, locale))
                DetailRow(stringResource(R.string.detail_amount), Formatters.money(expense.amount, expense.currency, locale))
                if (expense.isConverted) {
                    DetailRow(
                        stringResource(R.string.detail_in_base, expense.baseCurrency),
                        Formatters.money(expense.amountInBase!!, expense.baseCurrency, locale),
                    )
                    DetailRow(
                        stringResource(R.string.detail_rate),
                        stringResource(
                            R.string.detail_rate_value,
                            expense.currency,
                            Formatters.rate(expense.rate!!, locale),
                            expense.baseCurrency,
                        ),
                    )
                    expense.rateDate?.let {
                        DetailRow(stringResource(R.string.detail_rate_date), Formatters.date(it, locale))
                    }
                }
                DetailRow(stringResource(R.string.detail_place), expense.placeName?.takeIf { it.isNotBlank() } ?: notSpecified)
                DetailRow(
                    stringResource(R.string.detail_coordinates),
                    expense.coordinates?.let {
                        "${Formatters.coordinate(it.latitude, locale)}, ${Formatters.coordinate(it.longitude, locale)}"
                    } ?: notSpecified,
                    showDivider = false,
                )
            }
        }
    }
}

@Composable
private fun StatusCard(expense: Expense, isConverting: Boolean, onConvert: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (expense.isConverted) Icons.Filled.CheckCircle else Icons.Filled.HourglassTop,
                    contentDescription = null,
                    tint = if (expense.isConverted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                )
                Text(
                    text = stringResource(R.string.detail_status) + ": " +
                        stringResource(if (expense.isConverted) R.string.status_converted else R.string.status_pending),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (!expense.isConverted) {
                Text(stringResource(R.string.detail_pending_info), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onConvert, enabled = !isConverting) {
                    if (isConverting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.converting), modifier = Modifier.padding(start = 8.dp))
                    } else {
                        Icon(Icons.Filled.CloudSync, contentDescription = null)
                        Text(stringResource(R.string.convert_now), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

/** Fila etiqueta/valor. Con fuente grande el valor pasa debajo de la etiqueta sin cortarse. */
@Composable
private fun DetailRow(label: String, value: String, showDivider: Boolean = true) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .semantics(mergeDescendants = true) {},
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
    if (showDivider) HorizontalDivider()
}
