import Foundation

/// Categorías fijas de gasto. El icono, el color y el texto se asignan en la capa de UI.
enum Category: String, CaseIterable, Codable, Identifiable, Sendable {
    case food = "FOOD"
    case transport = "TRANSPORT"
    case lodging = "LODGING"
    case leisure = "LEISURE"
    case shopping = "SHOPPING"

    var id: String { rawValue }
}

/// Un gasto está convertido cuando ya tiene su importe en moneda base y la tasa aplicada.
enum ExpenseStatus: String, Codable, Sendable {
    case converted = "CONVERTED"
    case pending = "PENDING"
}

struct Coordinates: Equatable, Codable, Sendable {
    let latitude: Double
    let longitude: Double
}

/// Gasto de viaje. Se guarda la tasa aplicada y su fecha para que el total no cambie
/// aunque la cotización varíe otro día.
struct Expense: Identifiable, Equatable, Sendable {
    var id: UUID = UUID()
    var concept: String
    var amount: Decimal
    var currency: String
    var category: Category
    var date: LocalDay
    var status: ExpenseStatus
    /// Moneda en la que está expresado `amountInBase`.
    var baseCurrency: String
    var amountInBase: Decimal? = nil
    var rate: Decimal? = nil
    var rateDate: LocalDay? = nil
    var placeName: String? = nil
    var latitude: Double? = nil
    var longitude: Double? = nil

    var coordinates: Coordinates? {
        guard let latitude, let longitude else { return nil }
        return Coordinates(latitude: latitude, longitude: longitude)
    }

    var isConverted: Bool { status == .converted && amountInBase != nil }

    /// Copia sin conversión, pendiente de convertir a `base`.
    func asPending(base: String) -> Expense {
        var copy = self
        copy.status = .pending
        copy.baseCurrency = base
        copy.amountInBase = nil
        copy.rate = nil
        copy.rateDate = nil
        return copy
    }
}

struct ExchangeRate: Equatable, Sendable {
    let base: String
    let quote: String
    let rate: Decimal
    /// Fecha de la cotización que devuelve la API.
    let date: LocalDay
}

/// Moneda disponible. El nombre localizado se obtiene en la UI con `Locale`.
struct CurrencyInfo: Identifiable, Equatable, Codable, Sendable {
    let code: String
    let name: String

    var id: String { code }
}

/// Errores posibles al consultar la API de divisas.
enum RemoteError: Error, Equatable, Sendable {
    case noConnection
    case timeout
    /// HTTP 400: petición mal formada.
    case badRequest
    /// HTTP 404: no hay cotización para esa fecha o par.
    case notFound
    /// HTTP 422: moneda o fecha no válidas.
    case invalidInput
    case server
    case unknown
}
