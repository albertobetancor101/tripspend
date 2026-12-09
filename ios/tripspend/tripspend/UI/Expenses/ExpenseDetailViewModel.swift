import Foundation
import Observation

/// Detalle de un gasto (maestro-detalle del CU2): ver, convertir si está pendiente, editar o eliminar.
@MainActor
@Observable
final class ExpenseDetailViewModel {

    let id: UUID
    private(set) var expense: Expense?
    private(set) var notFound = false
    private(set) var isConverting = false
    var message: String?

    @ObservationIgnored private let repository: any ExpenseRepository
    @ObservationIgnored private let settings: any SettingsStore
    let changes: DataChanges

    init(id: UUID, repository: any ExpenseRepository, settings: any SettingsStore, changes: DataChanges) {
        self.id = id
        self.repository = repository
        self.settings = settings
        self.changes = changes
    }

    var baseCurrency: String { settings.baseCurrency }

    func load() {
        expense = try? repository.expense(id: id)
        notFound = expense == nil
    }

    /// "Convertir ahora": usa la tasa de la fecha del gasto.
    func convertNow() async {
        guard !isConverting else { return }
        isConverting = true
        let error = await repository.convert(id: id)
        isConverting = false
        load()
        message = error.map { String(localized: "Could not convert: \($0.message)") }
            ?? String(localized: "Expense converted.")
    }

    /// Devuelve true si se ha eliminado.
    func delete() -> Bool {
        do {
            try repository.delete(id: id)
            return true
        } catch {
            message = String(localized: "The expenses could not be read.")
            return false
        }
    }
}
