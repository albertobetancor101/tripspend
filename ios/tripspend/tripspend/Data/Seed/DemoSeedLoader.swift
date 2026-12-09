import Foundation

/// Formato del archivo de semillas Resources/demo_trip_nyc.json (el mismo que en Android).
private struct SeedFile: Decodable {
    let trip: String
    /// Moneda a la que corresponden las tasas guardadas en el archivo.
    let baseCurrency: String
    let expenses: [SeedExpense]
}

private struct SeedExpense: Decodable {
    let concept: String
    let amount: String
    let currency: String
    let category: String
    let date: String
    let rate: String?
    let rateDate: String?
    let place: String?
    let latitude: Double?
    let longitude: Double?
}

enum SeedError: Error {
    case fileNotFound
    case invalidData
}

/// Carga el viaje de ejemplo a Nueva York desde el archivo de semillas.
@MainActor
struct DemoSeedLoader {

    let repository: any ExpenseRepository
    let settings: any SettingsStore

    /// Inserta los gastos de ejemplo y devuelve cuántos se han añadido.
    func load() throws -> Int {
        let url = Bundle.main.url(forResource: "demo_trip_nyc", withExtension: "json")
            ?? Bundle.main.url(forResource: "demo_trip_nyc", withExtension: "json", subdirectory: "Resources")
        guard let url else { throw SeedError.fileNotFound }
        let seed = try JSONDecoder().decode(SeedFile.self, from: Data(contentsOf: url))
        let base = settings.baseCurrency
        let expenses = try seed.expenses.map { try toExpense($0, seedBase: seed.baseCurrency, base: base) }
        try repository.insertAll(expenses)
        return expenses.count
    }

    /// Si la moneda base del usuario coincide con la del archivo, se usan las tasas guardadas
    /// (funciona sin conexión). Si no, el gasto queda pendiente y se convertirá con la API.
    private func toExpense(_ item: SeedExpense, seedBase: String, base: String) throws -> Expense {
        guard let date = LocalDay(iso: item.date),
              let amount = DecimalText.decimal(item.amount),
              let category = Category(rawValue: item.category)
        else { throw SeedError.invalidData }

        let expense = Expense(
            concept: item.concept,
            amount: amount,
            currency: item.currency,
            category: category,
            date: date,
            status: .pending,
            baseCurrency: base,
            placeName: item.place,
            latitude: item.latitude,
            longitude: item.longitude
        )

        let rate: ExchangeRate?
        if item.currency == base {
            rate = ExchangeRate(base: base, quote: base, rate: 1, date: date)
        } else if seedBase == base, let text = item.rate, let value = DecimalText.decimal(text) {
            rate = ExchangeRate(base: item.currency, quote: base, rate: value,
                                date: item.rateDate.flatMap { LocalDay(iso: $0) } ?? date)
        } else {
            rate = nil
        }
        return rate.map { ExpenseConverter.applyRate($0, to: expense) } ?? expense
    }
}
