package com.tripspend.app.ui.expenses.list

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tripspend.app.R
import com.tripspend.app.domain.DayGroup
import com.tripspend.app.domain.ExpenseSummary
import com.tripspend.app.domain.model.Expense
import com.tripspend.app.domain.model.ExpenseFilter
import com.tripspend.app.ui.common.CategoryBadge
import com.tripspend.app.ui.common.Formatters
import com.tripspend.app.ui.common.LoadingView
import com.tripspend.app.ui.common.MessageEffect
import com.tripspend.app.ui.common.MessageView
import com.tripspend.app.ui.common.UiState
import com.tripspend.app.ui.common.currentLocale
import com.tripspend.app.ui.common.labelRes

/** Lista de gastos agrupada por día con el total del viaje (CU2, maestro). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseListScreen(
    snackbarHostState: SnackbarHostState,
    onAddExpense: () -> Unit,
    onOpenExpense: (Long) -> Unit,
    viewModel: ExpenseListViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isConverting by viewModel.isConverting.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var showFilter by rememberSaveable { mutableStateOf(false) }

    MessageEffect(message, snackbarHostState, viewModel::messageShown)

    val filterActive = (state as? UiState.Success)?.data?.filter?.isActive == true

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.expenses_title)) },
                actions = {
                    if (state is UiState.Success) {
                        IconButton(onClick = { showFilter = true }) {
                            BadgedBox(badge = { if (filterActive) Badge() }) {
                                Icon(
                                    Icons.Filled.FilterList,
                                    contentDescription = stringResource(
                                        if (filterActive) R.string.filter_active else R.string.filter,
                                    ),
                                )
                            }
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddExpense,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.add_expense)) },
            )
        },
    ) { padding ->
        val modifier = Modifier.padding(padding)
        when (val current = state) {
            UiState.Loading -> LoadingView(modifier)
            UiState.Empty -> MessageView(
                icon = Icons.Filled.Luggage,
                title = stringResource(R.string.expenses_empty_title),
                body = stringResource(R.string.expenses_empty_body),
                modifier = modifier,
            )
            is UiState.Error -> MessageView(
                icon = Icons.Filled.ErrorOutline,
                title = stringResource(current.messageRes),
                actionLabel = stringResource(R.string.action_retry),
                onAction = viewModel::retry,
                modifier = modifier,
            )
            is UiState.Success -> ExpenseListContentView(
                content = current.data,
                isConverting = isConverting,
                onConvertPending = viewModel::convertPending,
                onOpenExpense = onOpenExpense,
                onClearFilter = viewModel::clearFilter,
                modifier = modifier,
            )
        }
    }

    if (showFilter) {
        val filter = (state as? UiState.Success)?.data?.filter ?: ExpenseFilter()
        FilterSheet(
            filter = filter,
            onFilterChange = viewModel::updateFilter,
            onDismiss = { showFilter = false },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpenseListContentView(
    content: ExpenseListContent,
    isConverting: Boolean,
    onConvertPending: () -> Unit,
    onOpenExpense: (Long) -> Unit,
    onClearFilter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        // Margen inferior para que el botón flotante no tape el último gasto
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item(key = "summary") {
            SummaryCard(
                summary = content.summary,
                filterActive = content.filter.isActive,
                pendingTotal = content.pendingTotal,
                isConverting = isConverting,
                onConvertPending = onConvertPending,
            )
        }
        if (content.filter.isActive) {
            item(key = "filter") { ActiveFilterRow(content.filter, onClearFilter) }
        }
        if (content.groups.isEmpty()) {
            item(key = "filter_empty") {
                MessageView(
                    icon = Icons.Filled.FilterListOff,
                    title = stringResource(R.string.filter_empty_title),
                    body = stringResource(R.string.filter_empty_body),
                    actionLabel = stringResource(R.string.filter_clear),
                    onAction = onClearFilter,
                )
            }
        }
        content.groups.forEach { group ->
            stickyHeader(key = "day_${group.date}") { DayHeader(group, content.summary.baseCurrency) }
            items(group.expenses, key = { it.id }) { expense ->
                ExpenseRow(expense = expense, onClick = { onOpenExpense(expense.id) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun SummaryCard(
    summary: ExpenseSummary,
    filterActive: Boolean,
    pendingTotal: Int,
    isConverting: Boolean,
    onConvertPending: () -> Unit,
) {
    val locale = currentLocale()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(if (filterActive) R.string.trip_total_filtered else R.string.trip_total),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = Formatters.money(summary.total, summary.baseCurrency, locale),
                style = MaterialTheme.typography.headlineMedium,
            )
            if (summary.pendingCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.HourglassTop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(
                        text = pluralStringResource(R.plurals.pending_excluded, summary.pendingCount, summary.pendingCount),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            if (pendingTotal > 0) {
                OutlinedButton(onClick = onConvertPending, enabled = !isConverting) {
                    if (isConverting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.converting), modifier = Modifier.padding(start = 8.dp))
                    } else {
                        Icon(Icons.Filled.CloudSync, contentDescription = null)
                        Text(stringResource(R.string.convert_pending), modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveFilterRow(filter: ExpenseFilter, onClear: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onClear,
        label = {
            Text(
                text = filterDescription(filter),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingIcon = { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.filter_clear)) },
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

/** Texto legible del filtro, p. ej. "Categoría: Comida · 12 oct 2026 – 14 oct 2026". */
@Composable
fun filterDescription(filter: ExpenseFilter): String {
    val locale = currentLocale()
    val parts = mutableListOf<String>()
    filter.category?.let { parts += stringResource(R.string.filter_summary_category, stringResource(it.labelRes)) }
    if (filter.from != null || filter.to != null) {
        val from = filter.from?.let { Formatters.date(it, locale) } ?: "…"
        val to = filter.to?.let { Formatters.date(it, locale) } ?: "…"
        parts += stringResource(R.string.filter_range, from, to)
    }
    return parts.joinToString(" · ")
}

@Composable
private fun DayHeader(group: DayGroup, baseCurrency: String) {
    val locale = currentLocale()
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Text(
                text = Formatters.longDate(group.date, locale),
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = pluralStringResource(R.plurals.expense_count, group.expenses.size, group.expenses.size) +
                    " · " + stringResource(
                        R.string.day_subtotal,
                        Formatters.money(group.subtotal, baseCurrency, locale),
                    ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ExpenseRow(expense: Expense, onClick: () -> Unit) {
    val locale = currentLocale()
    val category = stringResource(expense.category.labelRes)
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        leadingContent = { CategoryBadge(expense.category, contentDescription = null) },
        headlineContent = { Text(expense.concept, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = {
            val place = expense.placeName?.takeIf { it.isNotBlank() }
            Text(
                text = if (place != null) "$category · $place" else category,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Formatters.money(expense.amount, expense.currency, locale),
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (expense.isConverted) {
                    if (expense.currency != expense.baseCurrency) {
                        Text(
                            text = Formatters.money(expense.amountInBase!!, expense.baseCurrency, locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    PendingLabel()
                }
            }
        },
    )
}

/** Etiqueta de pendiente con icono y texto (no depende solo del color). */
@Composable
fun PendingLabel(modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.Filled.HourglassTop,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = stringResource(R.string.pending_badge),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.padding(start = 2.dp),
        )
    }
}
