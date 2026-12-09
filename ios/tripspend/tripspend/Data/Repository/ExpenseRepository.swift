import Foundation
import Observation
import SwiftData

/// Resultado de convertir los gastos pendientes.
struct PendingConversionReport: Equatable, Sendable {
    let converted: Int
    let stillPending: Int
    let error: RemoteError?
}

/// Aviso de que los gastos han cambiado. Las pantallas lo observan para recargar
/// (la lista y el mapa se actualizan solos al guardar desde otra pantalla).
@MainActor
@Observable
final class DataChanges {
    private(set) var revision = 0

    func notify() { revision += 1 }
}

/// Acceso a los gastos. La interfaz y los ViewModels solo conocen este protocolo;
/// el repositorio decide si lee de la base local o consulta la API.
@MainActor
protocol ExpenseRepository: AnyObject {
    func allExpenses() throws -> [Expense]
    func expense(id: UUID) throws -> Expense?
    /// Inserta o actualiza.
    func save(_ expense: Expense) throws
    func delete(id: UUID) throws
    func deleteAll() throws
    func insertAll(_ expenses: [Expense]) throws

    /// Convierte un gasto pendiente ("Convertir ahora"). Devuelve el error si falla.
    func convert(id: UUID) async -> RemoteError?
    /// Intenta convertir todos los pendientes a la moneda base actual.
    func convertPending() async -> PendingConversionReport
    /// Tras cambiar la moneda base, deja pendientes los gastos expresados en otra y los reconvierte.
    func rebase(to newBase: String) async -> PendingConversionReport
}

@MainActor
final class SwiftDataExpenseRepository: ExpenseRepository {

    private let context: ModelContext
    private let converter: ExpenseConverter
    private let settings: any SettingsStore
    private let changes: DataChanges
    /// Evita dos conversiones simultáneas de los mismos pendientes.
    private var isConverting = false

    init(context: ModelContext, converter: ExpenseConverter, settings: any SettingsStore, changes: DataChanges) {
        self.context = context
        self.converter = converter
        self.settings = settings
        self.changes = changes
    }

    func allExpenses() throws -> [Expense] {
        let descriptor = FetchDescriptor<ExpenseRecord>(sortBy: [
            SortDescriptor(\.dateISO, order: .reverse),
            SortDescriptor(\.createdAt, order: .reverse),
        ])
        return try context.fetch(descriptor).compactMap { $0.toDomain() }
    }

    func expense(id: UUID) throws -> Expense? {
        try record(id: id)?.toDomain()
    }

    func save(_ expense: Expense) throws {
        if let existing = try record(id: expense.id) {
            existing.update(from: expense)
        } else {
            context.insert(ExpenseRecord(from: expense))
        }
        try commit()
    }

    func delete(id: UUID) throws {
        if let existing = try record(id: id) {
            context.delete(existing)
            try commit()
        }
    }

    func deleteAll() throws {
        try context.delete(model: ExpenseRecord.self)
        try commit()
    }

    func insertAll(_ expenses: [Expense]) throws {
        for expense in expenses {
            context.insert(ExpenseRecord(from: expense))
        }
        try commit()
    }

    func convert(id: UUID) async -> RemoteError? {
        guard let expense = try? self.expense(id: id) else { return nil }
        let outcome = await converter.convert(expense, baseCurrency: settings.baseCurrency)
        if outcome.error == nil {
            try? save(outcome.expense)
        }
        return outcome.error
    }

    func convertPending() async -> PendingConversionReport {
        guard !isConverting else { return PendingConversionReport(converted: 0, stillPending: 0, error: nil) }
        isConverting = true
        defer { isConverting = false }

        let base = settings.baseCurrency
        let pending = ((try? allExpenses()) ?? []).filter { !$0.isConverted }
        var converted = 0
        var lastError: RemoteError?
        for expense in pending {
            let outcome = await converter.convert(expense, baseCurrency: base)
            if let error = outcome.error {
                lastError = error
                // Sin conexión no tiene sentido seguir intentándolo con el resto.
                if error == .noConnection || error == .timeout { break }
            } else {
                try? save(outcome.expense)
                converted += 1
            }
        }
        return PendingConversionReport(converted: converted, stillPending: pending.count - converted, error: lastError)
    }

    func rebase(to newBase: String) async -> PendingConversionReport {
        let toRebase = ((try? allExpenses()) ?? []).filter { $0.baseCurrency != newBase }
        for expense in toRebase {
            try? save(expense.asPending(base: newBase))
        }
        return await convertPending()
    }

    // MARK: - Privado

    private func record(id: UUID) throws -> ExpenseRecord? {
        let target = id
        var descriptor = FetchDescriptor<ExpenseRecord>(predicate: #Predicate { $0.id == target })
        descriptor.fetchLimit = 1
        return try context.fetch(descriptor).first
    }

    private func commit() throws {
        try context.save()
        changes.notify()
    }
}
