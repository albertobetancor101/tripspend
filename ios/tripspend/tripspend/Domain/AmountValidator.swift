import Foundation

/// Motivos por los que un importe escrito por el usuario no es válido.
enum AmountError: Error, Equatable, Sendable {
    case empty
    case notANumber
    case notPositive
    case tooManyDecimals
    case tooLarge
}

/// Valida el importe del formulario (regla propia del CU1: debe ser mayor que 0).
/// Acepta coma o punto como separador decimal ("52,00" y "52.00") y, si aparecen
/// ambos, el último se toma como decimal ("1.234,56").
enum AmountValidator {

    static let maxDecimals = 2
    static let maxAmount = Decimal(1_000_000_000)

    static func validate(_ input: String) -> Result<Decimal, AmountError> {
        let text = input
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: " ", with: "")
            .replacingOccurrences(of: "\u{00A0}", with: "")
            .replacingOccurrences(of: "\u{202F}", with: "")
        guard !text.isEmpty else { return .failure(.empty) }

        guard let normalized = normalize(text),
              let amount = Decimal(string: normalized, locale: Locale(identifier: "en_US_POSIX"))
        else { return .failure(.notANumber) }

        if amount <= 0 { return .failure(.notPositive) }
        if decimalCount(of: normalized) > maxDecimals { return .failure(.tooManyDecimals) }
        if amount >= maxAmount { return .failure(.tooLarge) }
        return .success(amount)
    }

    /// Convierte el texto a formato con punto decimal y sin separador de miles.
    private static func normalize(_ text: String) -> String? {
        let lastComma = text.lastIndex(of: ",")
        let lastDot = text.lastIndex(of: ".")
        let normalized: String
        if let lastComma, let lastDot {
            normalized = lastComma > lastDot
                ? text.replacingOccurrences(of: ".", with: "").replacingOccurrences(of: ",", with: ".")
                : text.replacingOccurrences(of: ",", with: "")
        } else {
            normalized = text.replacingOccurrences(of: ",", with: ".")
        }
        let pattern = "^-?[0-9]+(\\.[0-9]+)?$"
        return normalized.range(of: pattern, options: .regularExpression) != nil ? normalized : nil
    }

    /// Decimales significativos ("52.00" tiene 0, "52.125" tiene 3).
    private static func decimalCount(of normalized: String) -> Int {
        guard let dot = normalized.firstIndex(of: ".") else { return 0 }
        var fraction = normalized[normalized.index(after: dot)...]
        while fraction.last == "0" { fraction = fraction.dropLast() }
        return fraction.count
    }
}
