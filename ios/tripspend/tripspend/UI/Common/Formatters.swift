import Foundation

/// Formatos de números y fechas. Usan el idioma del sistema, así que cambian
/// solos entre español e inglés (52,00 € / €52.00, 12 oct 2026 / Oct 12, 2026).
enum Formatters {

    static func money(_ amount: Decimal, currency: String) -> String {
        let digits = ExpenseConverter.fractionDigits(for: currency)
        return amount.formatted(.currency(code: currency).precision(.fractionLength(digits)))
    }

    static func rate(_ value: Decimal) -> String {
        value.formatted(.number.precision(.fractionLength(0...6)))
    }

    static func day(_ day: LocalDay) -> String {
        day.date().formatted(date: .abbreviated, time: .omitted)
    }

    /// Fecha larga para las cabeceras de cada día, p. ej. "Lunes, 12 de octubre de 2026".
    static func longDay(_ day: LocalDay) -> String {
        let text = day.date().formatted(date: .complete, time: .omitted)
        return text.prefix(1).uppercased() + text.dropFirst()
    }

    static func coordinate(_ value: Double) -> String {
        value.formatted(.number.precision(.fractionLength(5)))
    }

    /// Nombre de la moneda en el idioma activo (o el de la API si el sistema no la conoce).
    static func currencyName(_ code: String, fallback: String) -> String {
        Locale.current.localizedString(forCurrencyCode: code) ?? fallback
    }
}

// MARK: - Mensajes de error traducidos

extension RemoteError {
    var message: String {
        switch self {
        case .noConnection: String(localized: "No Internet connection.")
        case .timeout: String(localized: "The currency service took too long to respond.")
        case .badRequest: String(localized: "The rate request is not valid (error 400).")
        case .notFound: String(localized: "There is no rate for that date (error 404).")
        case .invalidInput: String(localized: "The service does not accept that currency or date (error 422).")
        case .server: String(localized: "The currency service is not available right now.")
        case .unknown: String(localized: "Unexpected error while getting the exchange rate.")
        }
    }
}

extension AmountError {
    var message: String {
        switch self {
        case .empty: String(localized: "Enter an amount.")
        case .notANumber: String(localized: "Enter a valid number.")
        case .notPositive: String(localized: "The amount must be greater than 0.")
        case .tooManyDecimals: String(localized: "Use 2 decimals at most.")
        case .tooLarge: String(localized: "The amount is too large.")
        }
    }
}
