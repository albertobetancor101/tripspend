import Foundation
@testable import tripspend

/// Servicio de cotizaciones falso: devuelve una tasa fija o un error, sin usar la red.
final class FakeExchangeRateService: ExchangeRateService, @unchecked Sendable {

    var rateValue: Decimal
    var error: RemoteError?
    private(set) var requests = 0

    init(rate: Decimal = Decimal(string: "0.926")!, error: RemoteError? = nil) {
        self.rateValue = rate
        self.error = error
    }

    func rate(base: String, quote: String, date: LocalDay) async -> Result<ExchangeRate, RemoteError> {
        requests += 1
        if let error { return .failure(error) }
        return .success(ExchangeRate(base: base, quote: quote, rate: rateValue, date: date))
    }

    func currencies() async -> Result<[CurrencyInfo], RemoteError> {
        if let error { return .failure(error) }
        return .success([CurrencyInfo(code: "EUR", name: "Euro"), CurrencyInfo(code: "USD", name: "US Dollar")])
    }
}

/// Datos de prueba comunes.
enum TestData {
    static let day = LocalDay(year: 2026, month: 10, day: 12)

    static func expense(
        _ concept: String,
        amount: String = "10",
        currency: String = "USD",
        category: Category = .food,
        date: LocalDay = day,
        convertedTo base: String? = "EUR",
        amountInBase: String = "9"
    ) -> Expense {
        var expense = Expense(
            concept: concept,
            amount: Decimal(string: amount)!,
            currency: currency,
            category: category,
            date: date,
            status: .pending,
            baseCurrency: base ?? "EUR"
        )
        if base != nil {
            expense.status = .converted
            expense.amountInBase = Decimal(string: amountInBase)!
            expense.rate = Decimal(string: "0.9")!
            expense.rateDate = date
        }
        return expense
    }
}
