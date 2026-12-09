import Foundation
import Observation

/// Mapa de gastos (CU3): un marcador por gasto con ubicación, respetando el filtro activo.
@MainActor
@Observable
final class ExpenseMapViewModel {

    private(set) var expenses: [Expense] = []
    private(set) var loadFailed = false
    var selectedID: UUID?

    @ObservationIgnored private let repository: any ExpenseRepository
    let filterStore: FilterStore
    let changes: DataChanges

    init(repository: any ExpenseRepository, filterStore: FilterStore, changes: DataChanges) {
        self.repository = repository
        self.filterStore = filterStore
        self.changes = changes
    }

    var filter: ExpenseFilter { filterStore.filter }

    /// Gastos que cumplen el filtro activo (los mismos que en la lista).
    var visibleExpenses: [Expense] { ExpenseCalculator.filter(expenses, with: filter) }

    /// Solo se dibujan los que tienen coordenadas.
    var markers: [Expense] { visibleExpenses.filter { $0.coordinates != nil } }

    /// Gastos sin coordenadas: no se dibujan y se avisa de cuántos son.
    var withoutLocationCount: Int { visibleExpenses.count - markers.count }

    var selectedExpense: Expense? {
        guard let selectedID else { return nil }
        return markers.first { $0.id == selectedID }
    }

    func load() {
        do {
            expenses = try repository.allExpenses()
            loadFailed = false
            // Si el gasto seleccionado ya no está visible, se quita la selección.
            if selectedExpense == nil { selectedID = nil }
        } catch {
            loadFailed = true
        }
    }

    func clearFilter() {
        filterStore.filter = ExpenseFilter()
    }
}
