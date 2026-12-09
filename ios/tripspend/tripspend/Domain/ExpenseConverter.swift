import Foundation

/// Resultado de intentar convertir un gasto: si falla, el gasto vuelve como pendiente.
struct ConversionOutcome: Sendable {
    let expense: Expense
    let error: RemoteError?
}

/// Convierte gastos a la moneda base con la tasa de la fecha del gasto.
/// Recibe el servicio de cotizaciones por el inicializador para poder usar uno falso en las pruebas.
struct ExpenseConverter: Sendable {

    let rates: any ExchangeRateService

    /// Obtiene la tasa (1 si las monedas coinciden, sin usar la red).
    func rateFor(from: String, to: String, date: LocalDay) async -> Result<ExchangeRate, RemoteError> {
        if from == to {
            return .success(ExchangeRate(base: from, quote: to, rate: 1, date: date))
        }
        return await rates.rate(base: from, quote: to, date: date)
    }

    func convert(_ expense: Expense, baseCurrency: String) async -> ConversionOutcome {
        switch await rateFor(from: expense.currency, to: baseCurrency, date: expense.date) {
        case .success(let rate):
            return ConversionOutcome(expense: Self.applyRate(rate, to: expense), error: nil)
        case .failure(let error):
            return ConversionOutcome(expense: expense.asPending(base: baseCurrency), error: error)
        }
    }

    /// Aplica una tasa ya conocida y redondea a los decimales de la moneda base.
    static func applyRate(_ rate: ExchangeRate, to expense: Expense) -> Expense {
        var copy = expense
        copy.status = .converted
        copy.baseCurrency = rate.quote
        copy.amountInBase = convertAmount(expense.amount, rate: rate.rate, quoteCurrency: rate.quote)
        copy.rate = rate.rate
        copy.rateDate = rate.date
        return copy
    }

    /// importe × tasa, redondeado "a la mitad hacia arriba" (52,00 × 0,926 = 48,15).
    static func convertAmount(_ amount: Decimal, rate: Decimal, quoteCurrency: String) -> Decimal {
        var value = amount * rate
        var rounded = Decimal()
        NSDecimalRound(&rounded, &value, fractionDigits(for: quoteCurrency), .plain)
        return rounded
    }

    /// Decimales habituales de una moneda (2 para EUR, 0 para JPY).
    static func fractionDigits(for currencyCode: String) -> Int {
        let formatter = NumberFormatter()
        formatter.numberStyle = .currency
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.currencyCode = currencyCode
        return max(0, formatter.maximumFractionDigits)
    }
}
