package com.tripspend.app.data.sync

import com.tripspend.app.core.ApplicationScope
import com.tripspend.app.data.network.NetworkMonitor
import com.tripspend.app.data.repository.CurrencyRepository
import com.tripspend.app.data.repository.ExpenseRepository
import com.tripspend.app.domain.model.RemoteError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Cada vez que vuelve la conexión, convierte los gastos pendientes y refresca
 * la lista de monedas. Se arranca una sola vez desde la clase Application.
 */
@Singleton
class PendingConversionSync @Inject constructor(
    private val networkMonitor: NetworkMonitor,
    private val expenses: ExpenseRepository,
    private val currencies: CurrencyRepository,
    @param:ApplicationScope private val scope: CoroutineScope,
) {
    private var started = false

    private companion object {
        const val MAX_ATTEMPTS = 4
        const val FIRST_RETRY_MS = 2_000L
    }

    /** Reintenta con espera creciente si la conexión aún no responde del todo. */
    private suspend fun convertWithRetries() {
        var waitMs = FIRST_RETRY_MS
        repeat(MAX_ATTEMPTS) {
            val report = expenses.convertPending()
            val connectionProblem = report.error == RemoteError.NO_CONNECTION ||
                report.error == RemoteError.TIMEOUT
            if (report.stillPending == 0 || !connectionProblem) return
            delay(waitMs)
            waitMs *= 2
        }
    }

    fun start() {
        if (started) return
        started = true
        scope.launch {
            networkMonitor.isOnline
                .filter { online -> online }
                .collectLatest {
                    convertWithRetries()
                    currencies.refresh()
                }
        }
    }
}
