import Foundation

/// Filtro activo de la lista y del mapa. Los campos nulos no filtran.
struct ExpenseFilter: Equatable, Sendable {
    var category: Category? = nil
    var from: LocalDay? = nil
    var to: LocalDay? = nil

    var isActive: Bool { category != nil || from != nil || to != nil }

    func matches(_ expense: Expense) -> Bool {
        (category == nil || expense.category == category) &&
            (from.map { expense.date >= $0 } ?? true) &&
            (to.map { expense.date <= $0 } ?? true)
    }
}
