import Foundation

/// Fuente de cotizaciones. Es un protocolo para sustituirla por una falsa en las pruebas.
protocol ExchangeRateService: Sendable {
    func rate(base: String, quote: String, date: LocalDay) async -> Result<ExchangeRate, RemoteError>
    func currencies() async -> Result<[CurrencyInfo], RemoteError>
}
