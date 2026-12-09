import Foundation
import Observation

/// Ajustes de la aplicación. En iOS el idioma se cambia en los ajustes del sistema,
/// así que aquí solo se guarda la moneda base.
@MainActor
protocol SettingsStore: AnyObject {
    var baseCurrency: String { get set }
}

@MainActor
@Observable
final class UserDefaultsSettingsStore: SettingsStore {

    static let defaultBaseCurrency = "EUR"
    private static let baseCurrencyKey = "base_currency"

    @ObservationIgnored private let defaults: UserDefaults

    var baseCurrency: String {
        didSet { defaults.set(baseCurrency, forKey: Self.baseCurrencyKey) }
    }

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        self.baseCurrency = defaults.string(forKey: Self.baseCurrencyKey) ?? Self.defaultBaseCurrency
    }
}
