import Foundation
import Testing
@testable import tripspend

/// Prueba 1 de la propuesta: validación del importe (0, vacío y negativo se rechazan; 52,00 se acepta).
struct AmountValidatorTests {

    @Test func rejectsEmptyAmount() {
        #expect(AmountValidator.validate("") == .failure(.empty))
        #expect(AmountValidator.validate("   ") == .failure(.empty))
    }

    @Test func rejectsZero() {
        #expect(AmountValidator.validate("0") == .failure(.notPositive))
        #expect(AmountValidator.validate("0,00") == .failure(.notPositive))
    }

    @Test func rejectsNegative() {
        #expect(AmountValidator.validate("-5") == .failure(.notPositive))
    }

    @Test func rejectsText() {
        #expect(AmountValidator.validate("abc") == .failure(.notANumber))
        #expect(AmountValidator.validate("12,3,4") == .failure(.notANumber))
    }

    @Test func rejectsTooManyDecimals() {
        #expect(AmountValidator.validate("1,234") == .failure(.tooManyDecimals))
    }

    @Test(arguments: ["52,00", "52.00", "52"])
    func accepts52(input: String) {
        #expect(AmountValidator.validate(input) == .success(Decimal(52)))
    }

    @Test func acceptsThousandsSeparators() {
        #expect(AmountValidator.validate("1.234,56") == .success(Decimal(string: "1234.56")!))
        #expect(AmountValidator.validate("1,234.56") == .success(Decimal(string: "1234.56")!))
    }
}
