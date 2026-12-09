import Foundation
import SwiftData

/// Gasto guardado con SwiftData (solo local, sin CloudKit).
/// Los importes se guardan como texto para no perder precisión decimal.
@Model
final class ExpenseRecord {
    @Attribute(.unique) var id: UUID
    var concept: String
    var amountText: String
    var currency: String
    var categoryRaw: String
    /// Fecha del gasto en formato "yyyy-MM-dd" (se ordena bien como texto).
    var dateISO: String
    var statusRaw: String
    var baseCurrency: String
    var amountInBaseText: String?
    var rateText: String?
    var rateDateISO: String?
    var placeName: String?
    var latitude: Double?
    var longitude: Double?
    var createdAt: Date

    init(from expense: Expense) {
        id = expense.id
        concept = expense.concept
        amountText = DecimalText.string(expense.amount)
        currency = expense.currency
        categoryRaw = expense.category.rawValue
        dateISO = expense.date.iso
        statusRaw = expense.status.rawValue
        baseCurrency = expense.baseCurrency
        amountInBaseText = expense.amountInBase.map(DecimalText.string)
        rateText = expense.rate.map(DecimalText.string)
        rateDateISO = expense.rateDate?.iso
        placeName = expense.placeName
        latitude = expense.latitude
        longitude = expense.longitude
        createdAt = Date()
    }

    func update(from expense: Expense) {
        concept = expense.concept
        amountText = DecimalText.string(expense.amount)
        currency = expense.currency
        categoryRaw = expense.category.rawValue
        dateISO = expense.date.iso
        statusRaw = expense.status.rawValue
        baseCurrency = expense.baseCurrency
        amountInBaseText = expense.amountInBase.map(DecimalText.string)
        rateText = expense.rate.map(DecimalText.string)
        rateDateISO = expense.rateDate?.iso
        placeName = expense.placeName
        latitude = expense.latitude
        longitude = expense.longitude
    }

    /// Devuelve nil si el registro está dañado (no debería ocurrir).
    func toDomain() -> Expense? {
        guard let amount = DecimalText.decimal(amountText),
              let category = Category(rawValue: categoryRaw),
              let date = LocalDay(iso: dateISO),
              let status = ExpenseStatus(rawValue: statusRaw)
        else { return nil }
        return Expense(
            id: id,
            concept: concept,
            amount: amount,
            currency: currency,
            category: category,
            date: date,
            status: status,
            baseCurrency: baseCurrency,
            amountInBase: amountInBaseText.flatMap(DecimalText.decimal),
            rate: rateText.flatMap(DecimalText.decimal),
            rateDate: rateDateISO.flatMap { LocalDay(iso: $0) },
            placeName: placeName,
            latitude: latitude,
            longitude: longitude
        )
    }
}

/// Conversión entre Decimal y texto con punto decimal, independiente del idioma.
enum DecimalText {
    private static let posix = Locale(identifier: "en_US_POSIX")

    static func string(_ value: Decimal) -> String {
        NSDecimalNumber(decimal: value).description(withLocale: posix)
    }

    static func decimal(_ text: String) -> Decimal? {
        Decimal(string: text, locale: posix)
    }
}
