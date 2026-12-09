package com.tripspend.app.fakes

import com.tripspend.app.data.settings.AppLanguage
import com.tripspend.app.data.settings.AppSettings
import com.tripspend.app.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Ajustes en memoria (sustituye a DataStore en las pruebas). */
class FakeSettingsRepository(baseCurrency: String = "EUR") : SettingsRepository {

    override val settings = MutableStateFlow(AppSettings(baseCurrency = baseCurrency))

    override suspend fun setBaseCurrency(code: String) = settings.update { it.copy(baseCurrency = code) }

    override suspend fun setLanguage(language: AppLanguage) = settings.update { it.copy(language = language) }
}
