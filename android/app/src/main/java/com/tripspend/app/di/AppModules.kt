package com.tripspend.app.di

import android.content.Context
import androidx.room.Room
import com.tripspend.app.core.ApplicationScope
import com.tripspend.app.core.IoDispatcher
import com.tripspend.app.data.local.CurrencyDao
import com.tripspend.app.data.local.ExpenseDao
import com.tripspend.app.data.local.TripSpendDatabase
import com.tripspend.app.data.location.AndroidLocationDataSource
import com.tripspend.app.data.location.AndroidPlaceGeocoder
import com.tripspend.app.data.location.LocationDataSource
import com.tripspend.app.data.location.PlaceGeocoder
import com.tripspend.app.data.network.ConnectivityNetworkMonitor
import com.tripspend.app.data.network.NetworkMonitor
import com.tripspend.app.data.remote.ExchangeRateDataSource
import com.tripspend.app.data.remote.FrankfurterApi
import com.tripspend.app.data.remote.FrankfurterRateDataSource
import com.tripspend.app.data.repository.CurrencyRepository
import com.tripspend.app.data.repository.DefaultCurrencyRepository
import com.tripspend.app.data.repository.DefaultExpenseRepository
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.data.settings.DataStoreSettingsRepository
import com.tripspend.app.data.settings.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CoroutinesModule {

    @Provides
    @IoDispatcher
    fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

    @Provides
    @Singleton
    @ApplicationScope
    fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TripSpendDatabase =
        Room.databaseBuilder(context, TripSpendDatabase::class.java, TripSpendDatabase.NAME).build()

    @Provides
    fun provideExpenseDao(db: TripSpendDatabase): ExpenseDao = db.expenseDao()

    @Provides
    fun provideCurrencyDao(db: TripSpendDatabase): CurrencyDao = db.currencyDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val TIMEOUT_SECONDS = 10L

    @Provides
    @Singleton
    fun provideJson(): Json = Json { ignoreUnknownKeys = true }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .callTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .build()

    @Provides
    @Singleton
    fun provideFrankfurterApi(client: OkHttpClient, json: Json): FrankfurterApi = Retrofit.Builder()
        .baseUrl(FrankfurterApi.BASE_URL)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(FrankfurterApi::class.java)
}

/** Enlaza cada interfaz con su implementación real. En pruebas se sustituyen por falsas. */
@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {

    @Binds
    abstract fun bindExchangeRateDataSource(impl: FrankfurterRateDataSource): ExchangeRateDataSource

    @Binds
    abstract fun bindExpenseRepository(impl: DefaultExpenseRepository): ExpenseRepository

    @Binds
    abstract fun bindCurrencyRepository(impl: DefaultCurrencyRepository): CurrencyRepository

    @Binds
    abstract fun bindSettingsRepository(impl: DataStoreSettingsRepository): SettingsRepository

    @Binds
    abstract fun bindLocationDataSource(impl: AndroidLocationDataSource): LocationDataSource

    @Binds
    abstract fun bindPlaceGeocoder(impl: AndroidPlaceGeocoder): PlaceGeocoder

    @Binds
    abstract fun bindNetworkMonitor(impl: ConnectivityNetworkMonitor): NetworkMonitor
}
