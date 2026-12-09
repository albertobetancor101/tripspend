import Foundation
import Observation

/// Lista de monedas para el selector. Se guarda en el teléfono para funcionar sin conexión.
@MainActor
protocol CurrencyRepository: AnyObject {
    var currencies: [CurrencyInfo] { get }
    /// Descarga la lista de la API. Devuelve el error si falla (la lista guardada se mantiene).
    @discardableResult func refresh() async -> RemoteError?
}

@MainActor
@Observable
final class DefaultCurrencyRepository: CurrencyRepository {

    private static let cacheKey = "currencies_cache"

    private(set) var currencies: [CurrencyInfo]

    @ObservationIgnored private let service: any ExchangeRateService
    @ObservationIgnored private let defaults: UserDefaults

    init(service: any ExchangeRateService, defaults: UserDefaults = .standard) {
        self.service = service
        self.defaults = defaults
        if let data = defaults.data(forKey: Self.cacheKey),
           let cached = try? JSONDecoder().decode([CurrencyInfo].self, from: data),
           !cached.isEmpty {
            currencies = cached
        } else {
            currencies = Self.fallbackCurrencies
        }
    }

    @discardableResult
    func refresh() async -> RemoteError? {
        switch await service.currencies() {
        case .success(let list):
            guard !list.isEmpty else { return nil }
            currencies = list
            if let data = try? JSONEncoder().encode(list) {
                defaults.set(data, forKey: Self.cacheKey)
            }
            return nil
        case .failure(let error):
            return error
        }
    }

    /// Monedas más habituales, disponibles antes de la primera descarga.
    static let fallbackCurrencies: [CurrencyInfo] = [
        CurrencyInfo(code: "AUD", name: "Australian Dollar"),
        CurrencyInfo(code: "BRL", name: "Brazilian Real"),
        CurrencyInfo(code: "CAD", name: "Canadian Dollar"),
        CurrencyInfo(code: "CHF", name: "Swiss Franc"),
        CurrencyInfo(code: "CNY", name: "Chinese Renminbi Yuan"),
        CurrencyInfo(code: "CZK", name: "Czech Koruna"),
        CurrencyInfo(code: "DKK", name: "Danish Krone"),
        CurrencyInfo(code: "EUR", name: "Euro"),
        CurrencyInfo(code: "GBP", name: "British Pound"),
        CurrencyInfo(code: "JPY", name: "Japanese Yen"),
        CurrencyInfo(code: "MXN", name: "Mexican Peso"),
        CurrencyInfo(code: "NOK", name: "Norwegian Krone"),
        CurrencyInfo(code: "PLN", name: "Polish Zloty"),
        CurrencyInfo(code: "SEK", name: "Swedish Krona"),
        CurrencyInfo(code: "TRY", name: "Turkish Lira"),
        CurrencyInfo(code: "USD", name: "United States Dollar"),
    ]
}
