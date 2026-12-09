import Foundation
import Testing
@testable import tripspend

/// Prueba 2 de la propuesta: filtro por categoría y total recalculado.
struct ExpenseFilterTests {

    private let expenses = [
        TestData.expense("Taxi", category: .transport, amountInBase: "62.49"),
        TestData.expense("Metro", category: .transport, amountInBase: "2.60"),
        TestData.expense("Cena", category: .food, amountInBase: "46.42"),
        TestData.expense("Hotel", category: .lodging, amountInBase: "732.00"),
    ]

    @Test func filterByTransportReturnsOnlyTransport() {
        let filtered = ExpenseCalculator.filter(expenses, with: ExpenseFilter(category: .transport))
        #expect(filtered.count == 2)
        #expect(filtered.allSatisfy { $0.category == .transport })
    }

    @Test func totalIsRecalculatedWithFilter() {
        let all = ExpenseCalculator.summarize(expenses, baseCurrency: "EUR")
        #expect(all.total == Decimal(string: "843.51")!)

        let transport = ExpenseCalculator.filter(expenses, with: ExpenseFilter(category: .transport))
        let summary = ExpenseCalculator.summarize(transport, baseCurrency: "EUR")
        #expect(summary.total == Decimal(string: "65.09")!)
        #expect(summary.convertedCount == 2)
    }

    @Test func totalOnlyAddsConvertedAndCountsPending() {
        let list = expenses + [TestData.expense("Pendiente", convertedTo: nil)]
        let summary = ExpenseCalculator.summarize(list, baseCurrency: "EUR")
        #expect(summary.total == Decimal(string: "843.51")!)
        #expect(summary.pendingCount == 1)
    }

    @Test func filterByDateRange() {
        let list = [
            TestData.expense("A", date: LocalDay(year: 2026, month: 10, day: 10)),
            TestData.expense("B", date: LocalDay(year: 2026, month: 10, day: 12)),
            TestData.expense("C", date: LocalDay(year: 2026, month: 10, day: 15)),
        ]
        let filter = ExpenseFilter(from: LocalDay(year: 2026, month: 10, day: 11),
                                   to: LocalDay(year: 2026, month: 10, day: 14))
        #expect(ExpenseCalculator.filter(list, with: filter).map(\.concept) == ["B"])
    }

    @Test func groupsByDayNewestFirst() {
        let list = [
            TestData.expense("A", date: LocalDay(year: 2026, month: 10, day: 10)),
            TestData.expense("B", date: LocalDay(year: 2026, month: 10, day: 12)),
        ]
        let groups = ExpenseCalculator.groupByDay(list, baseCurrency: "EUR")
        #expect(groups.map(\.date.day) == [12, 10])
    }
}
