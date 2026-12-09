import Foundation

/// Total del viaje: solo suma gastos convertidos a la moneda base actual (regla del CU2).
struct ExpenseSummary: Equatable, Sendable {
    let baseCurrency: String
    let total: Decimal
    let convertedCount: Int
    let pendingCount: Int
}

struct DayGroup: Identifiable, Equatable, Sendable {
    let date: LocalDay
    let expenses: [Expense]
    let subtotal: Decimal

    var id: String { date.iso }
}

/// Operaciones puras sobre listas de gastos, sin SwiftUI ni SwiftData, fáciles de probar.
enum ExpenseCalculator {

    static func filter(_ expenses: [Expense], with filter: ExpenseFilter) -> [Expense] {
        expenses.filter(filter.matches)
    }

    static func summarize(_ expenses: [Expense], baseCurrency: String) -> ExpenseSummary {
        let converted = expenses.filter { $0.isConverted && $0.baseCurrency == baseCurrency }
        let total = converted.reduce(Decimal.zero) { $0 + ($1.amountInBase ?? 0) }
        return ExpenseSummary(
            baseCurrency: baseCurrency,
            total: total,
            convertedCount: converted.count,
            pendingCount: expenses.count - converted.count
        )
    }

    /// Agrupa por día, del más reciente al más antiguo, manteniendo el orden dentro de cada día.
    static func groupByDay(_ expenses: [Expense], baseCurrency: String) -> [DayGroup] {
        let grouped = Dictionary(grouping: expenses, by: \.date)
        return grouped.keys.sorted(by: >).map { day in
            let items = grouped[day] ?? []
            return DayGroup(date: day, expenses: items,
                            subtotal: summarize(items, baseCurrency: baseCurrency).total)
        }
    }
}
