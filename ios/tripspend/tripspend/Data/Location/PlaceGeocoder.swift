import CoreLocation
import Foundation

/// Sitúa en el mapa un lugar escrito a mano (p. ej. «Hotel Chelsea, Nueva York»).
protocol PlaceGeocoding: Sendable {
    /// Devuelve nil si no se encuentra o el servicio no está disponible (p. ej. sin conexión).
    func coordinates(for place: String) async -> Coordinates?
}

/// Geocodificación con el servicio del sistema (CLGeocoder).
struct SystemPlaceGeocoder: PlaceGeocoding {
    func coordinates(for place: String) async -> Coordinates? {
        let text = place.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !text.isEmpty else { return nil }
        do {
            let placemarks = try await CLGeocoder().geocodeAddressString(text)
            guard let location = placemarks.first?.location else { return nil }
            return Coordinates(latitude: location.coordinate.latitude, longitude: location.coordinate.longitude)
        } catch {
            return nil
        }
    }
}
