import Foundation

/// API pública de Frankfurter v2 (sin clave). Formatos:
///  GET /v2/rate/USD/EUR?date=2026-10-31 -> {"date":"2026-10-31","base":"USD","quote":"EUR","rate":0.89456}
///  GET /v2/currencies -> [{"iso_code":"USD","name":"United States Dollar","end_date":"2026-12-08", ...}]
///  Errores -> {"status":422,"message":"invalid currency: XXX"} o {"status":404,"message":"not found"}
/// No hay endpoint de conversión: el importe se multiplica por la tasa en `ExpenseConverter`.
struct FrankfurterService: ExchangeRateService {

    static let baseURL = "https://api.frankfurter.dev"
    /// Tiempo máximo de espera de cada petición (requisito 4 de la propuesta).
    static let timeout: TimeInterval = 10
    /// Monedas sin cotización en este tiempo se consideran retiradas.
    private static let currencyMaxAgeDays = 30

    private let session: URLSession

    init(session: URLSession? = nil) {
        if let session {
            self.session = session
        } else {
            let configuration = URLSessionConfiguration.default
            configuration.timeoutIntervalForRequest = Self.timeout
            configuration.timeoutIntervalForResource = Self.timeout
            configuration.waitsForConnectivity = false
            self.session = URLSession(configuration: configuration)
        }
    }

    func rate(base: String, quote: String, date: LocalDay) async -> Result<ExchangeRate, RemoteError> {
        guard let url = URL(string: "\(Self.baseURL)/v2/rate/\(base)/\(quote)?date=\(date.iso)") else {
            return .failure(.badRequest)
        }
        return await fetch(RateDTO.self, from: url).flatMap { (dto: RateDTO) -> Result<ExchangeRate, RemoteError> in
            // Se pasa por texto para no arrastrar errores de precisión de Double ("0.89456").
            guard let rate = Decimal(string: String(dto.rate), locale: Locale(identifier: "en_US_POSIX")),
                  let day = LocalDay(iso: dto.date)
            else { return .failure(.unknown) }
            return .success(ExchangeRate(base: dto.base, quote: dto.quote, rate: rate, date: day))
        }
    }

    func currencies() async -> Result<[CurrencyInfo], RemoteError> {
        guard let url = URL(string: "\(Self.baseURL)/v2/currencies") else { return .failure(.badRequest) }
        let recent = LocalDay.today.adding(days: -Self.currencyMaxAgeDays).iso
        return await fetch([CurrencyDTO].self, from: url).map { list in
            list
                .filter { ($0.endDate ?? recent) >= recent }
                .map { CurrencyInfo(code: $0.isoCode, name: $0.name) }
                .sorted { $0.code < $1.code }
        }
    }

    // MARK: - Petición común con traducción de errores

    private func fetch<T: Decodable>(_ type: T.Type, from url: URL) async -> Result<T, RemoteError> {
        var request = URLRequest(url: url, timeoutInterval: Self.timeout)
        request.setValue("application/json", forHTTPHeaderField: "Accept")
        do {
            let (data, response) = try await session.data(for: request)
            if let http = response as? HTTPURLResponse, !(200...299).contains(http.statusCode) {
                return .failure(Self.mapHTTPError(http.statusCode))
            }
            return .success(try JSONDecoder().decode(T.self, from: data))
        } catch let error as URLError {
            return .failure(Self.mapURLError(error))
        } catch is DecodingError {
            return .failure(.unknown)
        } catch {
            return .failure(.unknown)
        }
    }

    static func mapHTTPError(_ code: Int) -> RemoteError {
        switch code {
        case 400: return .badRequest
        case 404: return .notFound
        case 422: return .invalidInput
        case 500...599: return .server
        default: return .unknown
        }
    }

    static func mapURLError(_ error: URLError) -> RemoteError {
        switch error.code {
        case .timedOut:
            return .timeout
        case .notConnectedToInternet, .networkConnectionLost, .cannotFindHost, .cannotConnectToHost,
             .dnsLookupFailed, .dataNotAllowed, .internationalRoamingOff:
            return .noConnection
        default:
            return .unknown
        }
    }
}

private struct RateDTO: Decodable {
    let date: String
    let base: String
    let quote: String
    let rate: Double
}

private struct CurrencyDTO: Decodable {
    let isoCode: String
    let name: String
    /// Última fecha con cotización; las monedas retiradas tienen una fecha antigua.
    let endDate: String?

    enum CodingKeys: String, CodingKey {
        case isoCode = "iso_code"
        case name
        case endDate = "end_date"
    }
}
