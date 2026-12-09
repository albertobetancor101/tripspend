import Foundation
import Testing
@testable import tripspend

/// Prueba 3 de la propuesta: conversión con un servicio falso.
struct ExpenseConverterTests {

    private func pendingExpense() -> Expense {
        TestData.expense("Cena", amount: "52.00", currency: "USD", convertedTo: nil)
    }

    @Test func converts52DollarsWithRate0926() async {
        let converter = ExpenseConverter(rates: FakeExchangeRateService(rate: Decimal(string: "0.926")!))
        let outcome = await converter.convert(pendingExpense(), baseCurrency: "EUR")

        #expect(outcome.error == nil)
        #expect(outcome.expense.status == .converted)
        #expect(outcome.expense.amountInBase == Decimal(string: "48.15")!)
        #expect(outcome.expense.rate == Decimal(string: "0.926")!)
        #expect(outcome.expense.rateDate == TestData.day)
    }

    @Test func serviceFailureLeavesExpensePending() async {
        let converter = ExpenseConverter(rates: FakeExchangeRateService(error: .noConnection))
        let outcome = await converter.convert(pendingExpense(), baseCurrency: "EUR")

        #expect(outcome.error == .noConnection)
        #expect(outcome.expense.status == .pending)
        #expect(outcome.expense.amountInBase == nil)
    }

    @Test func sameCurrencyDoesNotUseNetwork() async {
        let service = FakeExchangeRateService(error: .noConnection)
        let converter = ExpenseConverter(rates: service)
        let expense = TestData.expense("Vuelo", amount: "540", currency: "EUR", convertedTo: nil)
        let outcome = await converter.convert(expense, baseCurrency: "EUR")

        #expect(outcome.error == nil)
        #expect(outcome.expense.amountInBase == Decimal(540))
        #expect(service.requests == 0)
    }

    @Test func roundsToCurrencyDecimals() {
        #expect(ExpenseConverter.convertAmount(Decimal(string: "52.00")!, rate: Decimal(string: "0.926")!,
                                               quoteCurrency: "EUR") == Decimal(string: "48.15")!)
        #expect(ExpenseConverter.convertAmount(Decimal(10), rate: Decimal(string: "163.456")!,
                                               quoteCurrency: "JPY") == Decimal(1635))
    }

    @Test func mapsHttpErrors() {
        #expect(FrankfurterService.mapHTTPError(400) == .badRequest)
        #expect(FrankfurterService.mapHTTPError(404) == .notFound)
        #expect(FrankfurterService.mapHTTPError(422) == .invalidInput)
        #expect(FrankfurterService.mapHTTPError(503) == .server)
    }
}
