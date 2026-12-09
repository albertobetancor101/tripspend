import Foundation
import Observation

/// Borrador del formulario tal como lo escribe el usuario.
/// Es Codable para guardarlo con @SceneStorage y no perderlo al pasar a segundo plano.
struct FormDraft: Codable, Equatable {
    var amountText = ""
    var currency = ""
    var concept = ""
    var category: Category = .food
    var date: LocalDay = .today
    var placeName = ""
    var latitude: Double?
    var longitude: Double?
    /// true si las coordenadas vienen del GPS (no se borran al editar el texto del lugar).
    var coordinatesFromGPS = false

    var hasCoordinates: Bool { latitude != nil && longitude != nil }

    func encoded() -> String {
        (try? JSONEncoder().encode(self)).flatMap { String(data: $0, encoding: .utf8) } ?? ""
    }

    static func decode(_ text: String) -> FormDraft? {
        guard !text.isEmpty, let data = text.data(using: .utf8) else { return nil }
        return try? JSONDecoder().decode(FormDraft.self, from: data)
    }
}

/// Estado de la tasa para la conversión previa.
enum RateState: Equatable {
    case idle
    case loading
    case ready(ExchangeRate, requestedDate: LocalDay)
    case failed(RemoteError)
}

enum LocationStatus: Equatable {
    case idle, locating, denied, unavailable
}

/// Resultado de guardar, para mostrar el mensaje adecuado en la lista.
struct SaveOutcome: Equatable {
    let pending: Bool
    let placeNotFound: Bool

    var message: String {
        if placeNotFound {
            return String(localized: "Expense saved. The place was not found on the map, so it will not have a marker.")
        }
        return pending
            ? String(localized: "Expense saved as pending conversion.")
            : String(localized: "Expense saved.")
    }
}

/// Formulario de nuevo gasto y de edición (CU1).
@MainActor
@Observable
final class ExpenseFormViewModel {

    let editingID: UUID?
    var draft = FormDraft()
    private(set) var rateState: RateState = .idle
    private(set) var locationStatus: LocationStatus = .idle
    private(set) var isSaving = false
    private(set) var notFound = false
    /// Se muestran los errores de validación tras intentar guardar.
    private(set) var showErrors = false
    /// Si no es nil, se muestra el aviso con Reintentar / Guardar como pendiente.
    var saveConversionError: RemoteError?
    /// Contador para forzar una nueva petición de la tasa ("Reintentar").
    private(set) var rateRetries = 0

    @ObservationIgnored private let repository: any ExpenseRepository
    @ObservationIgnored private let currencyRepository: any CurrencyRepository
    @ObservationIgnored private let settings: any SettingsStore
    @ObservationIgnored private let converter: ExpenseConverter
    @ObservationIgnored private let location: any LocationProviding
    @ObservationIgnored private let geocoder: any PlaceGeocoding
    /// Gasto original (en edición) para reutilizar su tasa si no cambian moneda ni fecha.
    @ObservationIgnored private var original: Expense?

    init(editingID: UUID?,
         repository: any ExpenseRepository,
         currencies: any CurrencyRepository,
         settings: any SettingsStore,
         converter: ExpenseConverter,
         location: any LocationProviding,
         geocoder: any PlaceGeocoding) {
        self.editingID = editingID
        self.repository = repository
        self.currencyRepository = currencies
        self.settings = settings
        self.converter = converter
        self.location = location
        self.geocoder = geocoder

        if let editingID {
            original = try? repository.expense(id: editingID)
            if let expense = original {
                draft = FormDraft(
                    amountText: Self.editableAmount(expense.amount),
                    currency: expense.currency,
                    concept: expense.concept,
                    category: expense.category,
                    date: expense.date,
                    placeName: expense.placeName ?? "",
                    latitude: expense.latitude,
                    longitude: expense.longitude,
                    coordinatesFromGPS: (expense.placeName ?? "").isEmpty && expense.coordinates != nil
                )
            } else {
                notFound = true
            }
        } else {
            draft.currency = settings.baseCurrency
        }
    }

    // MARK: - Datos derivados

    var isEditing: Bool { editingID != nil }
    var baseCurrency: String { settings.baseCurrency }
    var currencies: [CurrencyInfo] { currencyRepository.currencies }

    var amountValidation: Result<Decimal, AmountError> { AmountValidator.validate(draft.amountText) }

    /// Error del importe: se muestra al escribir o tras intentar guardar.
    var amountError: AmountError? {
        guard showErrors || !draft.amountText.trimmingCharacters(in: .whitespaces).isEmpty else { return nil }
        if case .failure(let error) = amountValidation { return error }
        return nil
    }

    var conceptError: Bool { showErrors && draft.concept.trimmingCharacters(in: .whitespaces).isEmpty }

    /// Importe convertido para la vista previa, si el importe es válido y la tasa está lista.
    var convertedPreview: Decimal? {
        guard case .success(let amount) = amountValidation,
              case .ready(let rate, _) = rateState else { return nil }
        return ExpenseConverter.convertAmount(amount, rate: rate.rate, quoteCurrency: rate.quote)
    }

    /// Clave que cambia cuando hay que pedir otra vez la tasa (la vista la usa con `.task(id:)`).
    var rateRequestKey: String { "\(draft.currency)|\(draft.date.iso)|\(baseCurrency)|\(rateRetries)" }

    // MARK: - Acciones

    func refreshCurrencies() async {
        await currencyRepository.refresh()
    }

    func retryRate() { rateRetries += 1 }

    /// Pide la tasa de la moneda y fecha actuales para la conversión previa.
    func loadRate() async {
        let currency = draft.currency
        let date = draft.date
        let base = baseCurrency
        guard !currency.isEmpty else { rateState = .idle; return }

        // En edición, si no cambian moneda ni fecha se reutiliza la tasa guardada.
        if let stored = original, stored.isConverted, stored.currency == currency, stored.date == date,
           stored.baseCurrency == base, let rate = stored.rate, let rateDate = stored.rateDate {
            rateState = .ready(ExchangeRate(base: currency, quote: base, rate: rate, date: rateDate), requestedDate: date)
            return
        }

        rateState = .loading
        let result = await converter.rateFor(from: currency, to: base, date: date)
        guard !Task.isCancelled else { return }
        switch result {
        case .success(let rate): rateState = .ready(rate, requestedDate: date)
        case .failure(let error): rateState = .failed(error)
        }
    }

    func useCurrentLocation() async {
        locationStatus = .locating
        switch await location.currentCoordinates() {
        case .success(let coordinates):
            draft.latitude = coordinates.latitude
            draft.longitude = coordinates.longitude
            draft.coordinatesFromGPS = true
            locationStatus = .idle
        case .failure(.denied):
            locationStatus = .denied
        case .failure(.unavailable):
            locationStatus = .unavailable
        }
    }

    func removeLocation() {
        draft.latitude = nil
        draft.longitude = nil
        draft.coordinatesFromGPS = false
        locationStatus = .idle
    }

    /// Si cambia el lugar escrito y las coordenadas venían de él, se recalcularán al guardar.
    func placeChanged() {
        if !draft.coordinatesFromGPS {
            draft.latitude = nil
            draft.longitude = nil
        }
    }

    /// Guarda el gasto. Si `asPending` es true, no intenta convertir.
    /// Devuelve el resultado si se ha guardado, o nil si hay errores o falla la API.
    func save(asPending: Bool = false) async -> SaveOutcome? {
        guard !isSaving else { return nil }
        let concept = draft.concept.trimmingCharacters(in: .whitespacesAndNewlines)
        guard case .success(let amount) = amountValidation, !concept.isEmpty, !draft.currency.isEmpty else {
            showErrors = true
            return nil
        }
        let base = baseCurrency
        isSaving = true
        saveConversionError = nil
        defer { isSaving = false }

        // Lugar escrito a mano sin coordenadas: se intenta situar con el servicio del sistema.
        let place = draft.placeName.trimmingCharacters(in: .whitespacesAndNewlines)
        var placeNotFound = false
        if !draft.hasCoordinates && !place.isEmpty {
            if let coordinates = await geocoder.coordinates(for: place) {
                draft.latitude = coordinates.latitude
                draft.longitude = coordinates.longitude
                draft.coordinatesFromGPS = false
            } else {
                placeNotFound = true
            }
        }

        let expense = Expense(
            id: editingID ?? UUID(),
            concept: concept,
            amount: amount,
            currency: draft.currency,
            category: draft.category,
            date: draft.date,
            status: .pending,
            baseCurrency: base,
            placeName: place.isEmpty ? nil : place,
            latitude: draft.latitude,
            longitude: draft.longitude
        )

        let finalExpense: Expense
        if asPending {
            finalExpense = expense.asPending(base: base)
        } else {
            switch await rateForSave(base: base) {
            case .success(let rate):
                finalExpense = ExpenseConverter.applyRate(rate, to: expense)
            case .failure(let error):
                rateState = .failed(error)
                saveConversionError = error
                return nil
            }
        }

        do {
            try repository.save(finalExpense)
        } catch {
            saveConversionError = .unknown
            return nil
        }
        return SaveOutcome(pending: finalExpense.status == .pending, placeNotFound: placeNotFound)
    }

    // MARK: - Privado

    /// Usa la tasa ya cargada si corresponde a la moneda y fecha actuales; si no, la pide.
    private func rateForSave(base: String) async -> Result<ExchangeRate, RemoteError> {
        if case .ready(let rate, let requested) = rateState,
           rate.base == draft.currency, rate.quote == base, requested == draft.date {
            return .success(rate)
        }
        return await converter.rateFor(from: draft.currency, to: base, date: draft.date)
    }

    /// Importe para editar en el idioma del usuario (52,5 en español, 52.5 en inglés).
    private static func editableAmount(_ amount: Decimal) -> String {
        amount.formatted(.number.precision(.fractionLength(0...2)).grouping(.never))
    }
}
