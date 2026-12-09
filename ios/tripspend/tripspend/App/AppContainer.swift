import Foundation
import Observation
import SwiftData

/// Filtro activo compartido entre la lista de gastos y el mapa (solo en memoria).
@MainActor
@Observable
final class FilterStore {
    var filter = ExpenseFilter()
}

/// Raíz de composición: crea todas las dependencias en un solo sitio, fuera de las vistas.
/// Las vistas reciben sus ViewModels ya construidos y estos solo conocen protocolos,
/// así que en las pruebas se pueden sustituir la red y el almacenamiento por versiones falsas.
@MainActor
final class AppContainer {

    let modelContainer: ModelContainer
    let changes: DataChanges
    let filterStore = FilterStore()
    let settings: any SettingsStore
    let converter: ExpenseConverter
    let expenses: any ExpenseRepository
    let currencies: any CurrencyRepository
    let location: any LocationProviding
    let geocoder: any PlaceGeocoding
    let sync: PendingConversionSync

    init(inMemory: Bool = false) {
        let schema = Schema([ExpenseRecord.self])
        // Solo local: sin CloudKit, como indica la propuesta.
        let configuration = ModelConfiguration(schema: schema, isStoredInMemoryOnly: inMemory, cloudKitDatabase: .none)
        let modelContainer: ModelContainer
        do {
            modelContainer = try ModelContainer(for: schema, configurations: [configuration])
        } catch {
            fatalError("No se pudo abrir la base de datos local: \(error)")
        }
        let changes = DataChanges()

        let rateService = FrankfurterService()
        let settings = UserDefaultsSettingsStore()
        let converter = ExpenseConverter(rates: rateService)
        let expenses = SwiftDataExpenseRepository(
            context: modelContainer.mainContext,
            converter: converter,
            settings: settings,
            changes: changes
        )
        let currencies = DefaultCurrencyRepository(service: rateService)

        self.modelContainer = modelContainer
        self.changes = changes
        self.settings = settings
        self.converter = converter
        self.expenses = expenses
        self.currencies = currencies
        self.location = CoreLocationService()
        self.geocoder = SystemPlaceGeocoder()
        self.sync = PendingConversionSync(expenses: expenses, currencies: currencies)
    }

    // MARK: - Fábricas de ViewModels

    func makeListViewModel() -> ExpenseListViewModel {
        ExpenseListViewModel(repository: expenses, settings: settings, filterStore: filterStore, changes: changes)
    }

    func makeDetailViewModel(id: UUID) -> ExpenseDetailViewModel {
        ExpenseDetailViewModel(id: id, repository: expenses, settings: settings, changes: changes)
    }

    func makeFormViewModel(editing id: UUID? = nil) -> ExpenseFormViewModel {
        ExpenseFormViewModel(
            editingID: id,
            repository: expenses,
            currencies: currencies,
            settings: settings,
            converter: converter,
            location: location,
            geocoder: geocoder
        )
    }

    func makeMapViewModel() -> ExpenseMapViewModel {
        ExpenseMapViewModel(repository: expenses, filterStore: filterStore, changes: changes)
    }

    func makeSettingsViewModel() -> SettingsViewModel {
        SettingsViewModel(
            settings: settings,
            repository: expenses,
            currencies: currencies,
            seedLoader: DemoSeedLoader(repository: expenses, settings: settings)
        )
    }
}
