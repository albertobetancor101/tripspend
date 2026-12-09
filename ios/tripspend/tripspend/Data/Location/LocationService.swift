import CoreLocation
import Foundation

enum LocationError: Error, Equatable {
    /// El usuario ha denegado el permiso (o está restringido).
    case denied
    /// GPS desactivado, sin señal o error del sistema.
    case unavailable
}

/// Ubicación actual del teléfono. Es un protocolo para poder sustituirla en pruebas o previews.
@MainActor
protocol LocationProviding: AnyObject {
    func currentCoordinates() async -> Result<Coordinates, LocationError>
}

/// Ubicación con Core Location y permiso «mientras se usa la app».
/// El permiso se pide solo cuando el usuario quiere añadir su ubicación a un gasto.
@MainActor
final class CoreLocationService: NSObject, LocationProviding {

    private let manager = CLLocationManager()
    private var authorizationContinuation: CheckedContinuation<CLAuthorizationStatus, Never>?
    private var locationContinuation: CheckedContinuation<Coordinates?, Never>?

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
    }

    func currentCoordinates() async -> Result<Coordinates, LocationError> {
        var status = manager.authorizationStatus
        if status == .notDetermined {
            status = await requestAuthorization()
        }
        guard status == .authorizedWhenInUse || status == .authorizedAlways else {
            return .failure(.denied)
        }
        guard locationContinuation == nil else { return .failure(.unavailable) }
        let coordinates = await withCheckedContinuation { continuation in
            locationContinuation = continuation
            manager.requestLocation()
        }
        guard let coordinates else { return .failure(.unavailable) }
        return .success(coordinates)
    }

    private func requestAuthorization() async -> CLAuthorizationStatus {
        await withCheckedContinuation { continuation in
            authorizationContinuation = continuation
            manager.requestWhenInUseAuthorization()
        }
    }

    fileprivate func finishAuthorization(_ status: CLAuthorizationStatus) {
        guard status != .notDetermined, let continuation = authorizationContinuation else { return }
        authorizationContinuation = nil
        continuation.resume(returning: status)
    }

    fileprivate func finishLocation(_ coordinates: Coordinates?) {
        guard let continuation = locationContinuation else { return }
        locationContinuation = nil
        continuation.resume(returning: coordinates)
    }
}

extension CoreLocationService: CLLocationManagerDelegate {

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in self.finishAuthorization(status) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        let coordinates = locations.last.map {
            Coordinates(latitude: $0.coordinate.latitude, longitude: $0.coordinate.longitude)
        }
        Task { @MainActor in self.finishLocation(coordinates) }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in self.finishLocation(nil) }
    }
}
