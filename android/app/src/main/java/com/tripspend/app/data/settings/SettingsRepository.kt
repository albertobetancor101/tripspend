package com.tripspend.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** Idioma elegido en Ajustes. [tag] es la etiqueta BCP 47 (vacía = idioma del sistema). */
enum class AppLanguage(val tag: String) {
    SYSTEM(""), SPANISH("es"), ENGLISH("en");

    companion object {
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

data class AppSettings(
    val baseCurrency: String = DEFAULT_BASE_CURRENCY,
    val language: AppLanguage = AppLanguage.SYSTEM,
) {
    companion object {
        const val DEFAULT_BASE_CURRENCY = "EUR"
    }
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings = settings.first()
    suspend fun setBaseCurrency(code: String)
    suspend fun setLanguage(language: AppLanguage)
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) : SettingsRepository {

    private val dataStore = context.dataStore

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs ->
            AppSettings(
                baseCurrency = prefs[KEY_BASE_CURRENCY] ?: AppSettings.DEFAULT_BASE_CURRENCY,
                language = AppLanguage.fromTag(prefs[KEY_LANGUAGE]),
            )
        }

    override suspend fun setBaseCurrency(code: String) {
        dataStore.edit { it[KEY_BASE_CURRENCY] = code }
    }

    override suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { it[KEY_LANGUAGE] = language.tag }
    }

    private companion object {
        val KEY_BASE_CURRENCY = stringPreferencesKey("base_currency")
        val KEY_LANGUAGE = stringPreferencesKey("language")
    }
}
