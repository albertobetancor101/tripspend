package com.tripspend.app.ui.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tripspend.app.R
import com.tripspend.app.data.settings.AppLanguage
import com.tripspend.app.ui.common.CurrencyPickerDialog
import com.tripspend.app.ui.common.Formatters
import com.tripspend.app.ui.common.LoadingView
import com.tripspend.app.ui.common.MessageEffect
import com.tripspend.app.ui.common.currentLocale

private enum class ConfirmDialog { DEMO, DELETE_ALL }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    snackbarHostState: SnackbarHostState,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var showCurrencyPicker by rememberSaveable { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf<ConfirmDialog?>(null) }

    MessageEffect(message, snackbarHostState, viewModel::messageShown)

    // En Android 13+ el idioma también se puede cambiar desde los ajustes del sistema
    LaunchedEffect(state.isLoading, state.language) {
        val actual = currentAppLanguage()
        if (!state.isLoading && actual != state.language) viewModel.setLanguage(actual)
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }) }) { padding ->
        if (state.isLoading) {
            LoadingView(Modifier.padding(padding))
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            if (state.isWorking) LinearProgressIndicator(Modifier.fillMaxWidth())

            SectionTitle(stringResource(R.string.settings_base_currency))
            BaseCurrencyRow(
                code = state.baseCurrency,
                onChange = { showCurrencyPicker = true },
            )
            Text(
                text = stringResource(R.string.settings_base_currency_info),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            HorizontalDivider(Modifier.padding(top = 16.dp))

            SectionTitle(stringResource(R.string.settings_language))
            LanguageSelector(
                selected = state.language,
                onSelect = { language ->
                    viewModel.setLanguage(language)
                    applyAppLanguage(language)
                },
            )
            HorizontalDivider()

            SectionTitle(stringResource(R.string.settings_data))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_load_demo)) },
                supportingContent = { Text(stringResource(R.string.settings_load_demo_body)) },
                leadingContent = { Icon(Icons.Filled.Luggage, contentDescription = null) },
                modifier = Modifier.clickable(enabled = !state.isWorking) { confirm = ConfirmDialog.DEMO },
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_delete_all)) },
                leadingContent = { Icon(Icons.Filled.DeleteForever, contentDescription = null) },
                modifier = Modifier.clickable(enabled = !state.isWorking) { confirm = ConfirmDialog.DELETE_ALL },
            )
            HorizontalDivider()

            SectionTitle(stringResource(R.string.settings_about))
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_about_body)) },
                leadingContent = { Icon(Icons.Filled.Info, contentDescription = null) },
            )
        }
    }

    if (showCurrencyPicker) {
        CurrencyPickerDialog(
            currencies = state.currencies,
            selectedCode = state.baseCurrency,
            onSelect = {
                viewModel.setBaseCurrency(it)
                showCurrencyPicker = false
            },
            onDismiss = { showCurrencyPicker = false },
        )
    }

    when (confirm) {
        ConfirmDialog.DEMO -> ConfirmationDialog(
            title = stringResource(R.string.settings_load_demo),
            body = stringResource(R.string.settings_load_demo_body),
            confirmLabel = stringResource(R.string.action_ok),
            onConfirm = viewModel::loadDemoData,
            onDismiss = { confirm = null },
        )
        ConfirmDialog.DELETE_ALL -> ConfirmationDialog(
            title = stringResource(R.string.delete_all_confirm_title),
            body = stringResource(R.string.delete_all_confirm_body),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = viewModel::deleteAllExpenses,
            onDismiss = { confirm = null },
        )
        null -> Unit
    }
}

/** Cambia el idioma de la app (Android 13+ lo integra en los ajustes del sistema). */
private fun applyAppLanguage(language: AppLanguage) {
    val locales = if (language == AppLanguage.SYSTEM) {
        LocaleListCompat.getEmptyLocaleList()
    } else {
        LocaleListCompat.forLanguageTags(language.tag)
    }
    AppCompatDelegate.setApplicationLocales(locales)
}

/** Idioma que AppCompat tiene aplicado ahora mismo. */
private fun currentAppLanguage(): AppLanguage =
    AppLanguage.fromTag(AppCompatDelegate.getApplicationLocales()[0]?.language.orEmpty())

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun BaseCurrencyRow(code: String, onChange: () -> Unit) {
    val locale = currentLocale()
    ListItem(
        headlineContent = { Text(code, style = MaterialTheme.typography.titleLarge) },
        supportingContent = { Text(Formatters.currencyName(code, code, locale)) },
        trailingContent = {
            OutlinedButton(onClick = onChange) { Text(stringResource(R.string.settings_change)) }
        },
    )
}

@Composable
private fun LanguageSelector(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    Column(Modifier.selectableGroup()) {
        AppLanguage.entries.forEach { language ->
            val label = stringResource(
                when (language) {
                    AppLanguage.SYSTEM -> R.string.language_system
                    AppLanguage.SPANISH -> R.string.language_es
                    AppLanguage.ENGLISH -> R.string.language_en
                },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = language == selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(language) },
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // El clic lo gestiona la fila completa (área táctil mayor)
                RadioButton(selected = language == selected, onClick = null)
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ConfirmationDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            TextButton(onClick = {
                onConfirm()
                onDismiss()
            }) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
