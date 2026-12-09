import SwiftUI

/// Aspecto de cada categoría. Siempre se muestra icono + texto (o etiqueta accesible),
/// nunca solo el color. Los colores tienen contraste suficiente con el icono blanco.
extension Category {

    var title: String {
        switch self {
        case .food: String(localized: "Food")
        case .transport: String(localized: "Transport")
        case .lodging: String(localized: "Lodging")
        case .leisure: String(localized: "Leisure")
        case .shopping: String(localized: "Shopping")
        }
    }

    var systemImage: String {
        switch self {
        case .food: "fork.knife"
        case .transport: "bus.fill"
        case .lodging: "bed.double.fill"
        case .leisure: "theatermasks.fill"
        case .shopping: "bag.fill"
        }
    }

    var color: Color {
        switch self {
        case .food: Color(red: 0.77, green: 0.24, blue: 0.0)
        case .transport: Color(red: 0.08, green: 0.40, blue: 0.75)
        case .lodging: Color(red: 0.42, green: 0.11, blue: 0.60)
        case .leisure: Color(red: 0.68, green: 0.08, blue: 0.34)
        case .shopping: Color(red: 0.18, green: 0.49, blue: 0.20)
        }
    }
}

/// Icono circular de la categoría con su etiqueta accesible.
struct CategoryBadge: View {
    let category: Category
    var size: CGFloat = 40

    var body: some View {
        Image(systemName: category.systemImage)
            .font(.system(size: size * 0.45, weight: .semibold))
            .foregroundStyle(.white)
            .frame(width: size, height: size)
            .background(category.color, in: Circle())
            .accessibilityElement()
            .accessibilityLabel(Text("Category: \(category.title)"))
    }
}
