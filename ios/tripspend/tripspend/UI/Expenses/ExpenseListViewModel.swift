import Foundation
import Observation

/// Estado de la lista de gastos (CU2): agrupada por día, con total del viaje y filtro.
@MainActor
@Observable
final class ExpenseListViewModel {

    enum LoadState: Equatable { case loading, loaded, failed }

    private(set) var expenses: [Expense] = []
    private(set) var loadState: LoadState = .loading
    private(set) var isConverting = false
    /// Mensaje breve tras una acción (conversión, guardado, borrado).
    var message: String?

    @ObservationIgnored private let repository: any ExpenseRepository
    @ObservationIgnored private let settings: any SettingsStore
    let filterStore: FilterStore
    let changes: DataChanges

    init(repository: any ExpenseRepository, settings: any SettingsStore,
         filterStore: FilterStore, changes: DataChanges) {
        self.repository = repository
        self.settings = settings
        self.filterStore = filterStore
        self.changes = changes
    }

    var filter: ExpenseFilter {
        get { filterStore.filter }
        set { filterStore.filter = newValue }
    }

    var baseCurrency: String { settings.baseCurrency }

    /// Gastos que cumplen el filtro activo.
    var visibleExpenses: [Expense] { ExpenseCalculator.filter(expenses, with: filter) }

    /// El total solo suma gastos convertidos y cuenta los pendientes (regla del CU2).
    var summary: ExpenseSummary { ExpenseCalculator.summarize(visibleExpenses, baseCurrency: baseCurrency) }

    var groups: [DayGroup] { ExpenseCalculator.groupByDay(visibleExpenses, baseCurrency: baseCurrency) }

    var pendingTotalCount: Int { ExpenseCalculator.summarize(expenses, baseCurrency: baseCurrency).pendingCount }

    func load() {
        do {
            expenses = try repository.allExpenses()
            loadState = .loaded
        } catch {
            loadState = .failed
        }
    }

    func convertPending() async {
        guard !isConverting else { return }
        isConverting = true
        let report = await repository.convertPending()
        isConverting = false
        load()
        if let error = report.error, report.converted == 0 {
            message = String(localized: "Could not convert: \(error.message)")
        } else if report.converted == 0 {
            message = String(localized: "There are no pending expenses.")
        } else {
            message = String(localized: "\(report.converted) expenses converted.")
        }
    }

    func delete(_ expense: Expense) {
        do {
            try repository.delete(id: expense.id)
            message = String(localized: "Expense deleted.")
        } catch {
            message = String(localized: "The expenses could not be read.")
        }
    }

    func clearFilter() {
        filter = ExpenseFilter()
    }
}
