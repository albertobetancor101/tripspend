import Foundation
import Network

/// Cada vez que vuelve la conexión, convierte los gastos pendientes y refresca
/// la lista de monedas. Se arranca una sola vez al abrir la aplicación.
@MainActor
final class PendingConversionSync {

    private static let maxAttempts = 4
    private static let firstRetrySeconds: Double = 2

    private let expenses: any ExpenseRepository
    private let currencies: any CurrencyRepository
    private let monitor = NWPathMonitor()
    private let queue = DispatchQueue(label: "tripspend.network-monitor")
    private var isOnline = false
    private var started = false
    private var syncTask: Task<Void, Never>?

    init(expenses: any ExpenseRepository, currencies: any CurrencyRepository) {
        self.expenses = expenses
        self.currencies = currencies
    }

    func start() {
        guard !started else { return }
        started = true
        monitor.pathUpdateHandler = { [weak self] path in
            let online = path.status == .satisfied
            Task { @MainActor in self?.connectionChanged(online: online) }
        }
        monitor.start(queue: queue)
    }

    private func connectionChanged(online: Bool) {
        defer { isOnline = online }
        guard online, !isOnline else { return }
        syncTask?.cancel()
        syncTask = Task { [weak self] in
            await self?.convertWithRetries()
            await self?.currencies.refresh()
        }
    }

    /// Reintenta con espera creciente si la conexión aún no responde del todo.
    private func convertWithRetries() async {
        var wait = Self.firstRetrySeconds
        for _ in 0..<Self.maxAttempts {
            let report = await expenses.convertPending()
            let connectionProblem = report.error == .noConnection || report.error == .timeout
            if report.stillPending == 0 || !connectionProblem || Task.isCancelled { return }
            try? await Task.sleep(nanoseconds: UInt64(wait * 1_000_000_000))
            wait *= 2
        }
    }
}
