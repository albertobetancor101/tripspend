import Foundation
import Observation

/// Ajustes: moneda base, datos de ejemplo y borrado de gastos.
@MainActor
@Observable
final class SettingsViewModel {

    private(set) var isWorking = false
    var message: String?

    @ObservationIgnored private let settings: any SettingsStore
    @ObservationIgnored private let repository: any ExpenseRepository
    @ObservationIgnored private let currencyRepository: any CurrencyRepository
    @ObservationIgnored private let seedLoader: DemoSeedLoader

    init(settings: any SettingsStore, repository: any ExpenseRepository,
         currencies: any CurrencyRepository, seedLoader: DemoSeedLoader) {
        self.settings = settings
        self.repository = repository
        self.currencyRepository = currencies
        self.seedLoader = seedLoader
    }

    var baseCurrency: String { settings.baseCurrency }
    var currencies: [CurrencyInfo] { currencyRepository.currencies }

    func refreshCurrencies() async {
        await currencyRepository.refresh()
    }

    /// Cambia la moneda base y vuelve a convertir cada gasto con la tasa de su propia fecha.
    func changeBaseCurrency(to code: String) async {
        guard code != settings.baseCurrency else { return }
        settings.baseCurrency = code
        isWorking = true
        let report = await repository.rebase(to: code)
        isWorking = false
        var text = String(localized: "Base currency changed to \(code).")
        if report.stillPending > 0 {
            text += "\n" + String(localized: "\(report.stillPending) pending expenses are not included.")
        }
        message = text
    }

    func loadDemo() {
        do {
            let count = try seedLoader.load()
            message = String(localized: "\(count) sample expenses added.")
        } catch {
            message = String(localized: "The sample data could not be loaded.")
        }
    }

    func deleteAll() {
        do {
            try repository.deleteAll()
            message = String(localized: "All expenses have been deleted.")
        } catch {
            message = String(localized: "The expenses could not be read.")
        }
    }
}
