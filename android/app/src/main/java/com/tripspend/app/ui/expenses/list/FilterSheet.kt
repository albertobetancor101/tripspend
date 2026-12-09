package com.tripspend.app.ui.expenses.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tripspend.app.R
import com.tripspend.app.domain.model.Category
import com.tripspend.app.domain.model.ExpenseFilter
import com.tripspend.app.ui.common.Formatters
import com.tripspend.app.ui.common.currentLocale
import com.tripspend.app.ui.common.icon
import com.tripspend.app.ui.common.labelRes
import com.tripspend.app.ui.expenses.form.ExpenseDatePicker
import java.time.LocalDate

private enum class DateField { FROM, TO }

/** Hoja inferior para filtrar por categoría y rango de fechas. Los cambios se aplican al momento. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    filter: ExpenseFilter,
    onFilterChange: (ExpenseFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = currentLocale()
    var editingDate by rememberSaveable { mutableStateOf<DateField?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.filter_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )

            Text(stringResource(R.string.filter_category), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filter.category == null,
                    onClick = { onFilterChange(filter.copy(category = null)) },
                    label = { Text(stringResource(R.string.filter_all_categories)) },
                )
                Category.entries.forEach { category ->
                    FilterChip(
                        selected = filter.category == category,
                        onClick = { onFilterChange(filter.copy(category = category)) },
                        label = { Text(stringResource(category.labelRes)) },
                        leadingIcon = {
                            Icon(category.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                    )
                }
            }

            Text(stringResource(R.string.filter_dates), style = MaterialTheme.typography.titleSmall)
            DateFilterButton(
                label = stringResource(R.string.filter_from),
                value = filter.from?.let { Formatters.date(it, locale) },
                onClick = { editingDate = DateField.FROM },
            )
            DateFilterButton(
                label = stringResource(R.string.filter_to),
                value = filter.to?.let { Formatters.date(it, locale) },
                onClick = { editingDate = DateField.TO },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            ) {
                TextButton(onClick = { onFilterChange(ExpenseFilter()) }, enabled = filter.isActive) {
                    Text(stringResource(R.string.filter_clear))
                }
                Button(onClick = onDismiss) { Text(stringResource(R.string.filter_apply)) }
            }
        }
    }

    editingDate?.let { field ->
        val initial = (if (field == DateField.FROM) filter.from else filter.to) ?: LocalDate.now()
        ExpenseDatePicker(
            initial = initial,
            onConfirm = { date ->
                val updated = if (field == DateField.FROM) {
                    // Si el rango queda al revés, se ajusta el otro extremo
                    filter.copy(from = date, to = filter.to?.takeIf { !it.isBefore(date) })
                } else {
                    filter.copy(to = date, from = filter.from?.takeIf { !it.isAfter(date) })
                }
                onFilterChange(updated)
                editingDate = null
            },
            onDismiss = { editingDate = null },
        )
    }
}

@Composable
private fun DateFilterButton(label: String, value: String?, onClick: () -> Unit) {
    val text = "$label: ${value ?: stringResource(R.string.filter_any_date)}"
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = text },
    ) {
        Icon(Icons.Filled.CalendarMonth, contentDescription = null)
        Text(text, modifier = Modifier.padding(start = 8.dp))
    }
}
