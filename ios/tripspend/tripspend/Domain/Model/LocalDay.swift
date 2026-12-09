import Foundation

/// Día del calendario sin hora ni zona horaria (equivale a `LocalDate` en Android).
/// Se guarda como texto ISO "yyyy-MM-dd", que además se ordena bien como texto.
struct LocalDay: Hashable, Comparable, Codable, Sendable {
    let year: Int
    let month: Int
    let day: Int

    init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    /// Día al que pertenece una fecha en el calendario indicado.
    init(_ date: Date, calendar: Calendar = .current) {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        self.init(year: parts.year ?? 1970, month: parts.month ?? 1, day: parts.day ?? 1)
    }

    /// Lee un texto "yyyy-MM-dd". Devuelve nil si el formato no es válido.
    init?(iso: String) {
        let parts = iso.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3, (1...12).contains(parts[1]), (1...31).contains(parts[2]) else {
            return nil
        }
        self.init(year: parts[0], month: parts[1], day: parts[2])
    }

    static var today: LocalDay { LocalDay(Date()) }

    var iso: String { String(format: "%04d-%02d-%02d", year, month, day) }

    /// Fecha a mediodía de ese día (evita saltos de día por cambios de hora).
    func date(calendar: Calendar = .current) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day, hour: 12)) ?? Date()
    }

    func adding(days: Int, calendar: Calendar = .current) -> LocalDay {
        LocalDay(calendar.date(byAdding: .day, value: days, to: date(calendar: calendar)) ?? date(calendar: calendar),
                 calendar: calendar)
    }

    static func < (lhs: LocalDay, rhs: LocalDay) -> Bool {
        (lhs.year, lhs.month, lhs.day) < (rhs.year, rhs.month, rhs.day)
    }

    // Se codifica como texto ISO para que el borrador y las semillas sean legibles.
    init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        let text = try container.decode(String.self)
        guard let value = LocalDay(iso: text) else {
            throw DecodingError.dataCorruptedError(in: container, debugDescription: "Fecha no válida: \(text)")
        }
        self = value
    }

    func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(iso)
    }
}
