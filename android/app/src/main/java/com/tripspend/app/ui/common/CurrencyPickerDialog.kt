package com.tripspend.app.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.tripspend.app.R
import com.tripspend.app.domain.model.CurrencyInfo

/** Diálogo con buscador para elegir una moneda por código o nombre. */
@Composable
fun CurrencyPickerDialog(
    currencies: List<CurrencyInfo>,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = currentLocale()
    var query by rememberSaveable { mutableStateOf("") }
    val named = remember(currencies, locale) {
        currencies.map { it.code to Formatters.currencyName(it.code, it.name, locale) }
    }
    val filtered = remember(named, query) {
        val q = query.trim()
        if (q.isEmpty()) named
        else named.filter { (code, name) -> code.contains(q, true) || name.contains(q, true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_currency)) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.search_currency)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 400.dp).padding(top = 8.dp)) {
                    items(filtered, key = { it.first }) { (code, name) ->
                        val selected = code == selectedCode
                        ListItem(
                            headlineContent = { Text(code) },
                            supportingContent = { Text(name) },
                            trailingContent = {
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.cd_selected))
                                }
                            },
                            modifier = Modifier.selectable(
                                selected = selected,
                                role = Role.RadioButton,
                                onClick = { onSelect(code) },
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
