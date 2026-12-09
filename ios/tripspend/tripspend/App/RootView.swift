import SwiftUI

/// Tres pestañas: Gastos, Mapa y Ajustes. Cada una tiene su propia pila de navegación.
struct RootView: View {

    enum Tab: String { case expenses, map, settings }

    let container: AppContainer
    @SceneStorage("selectedTab") private var selectedTab: Tab = .expenses

    var body: some View {
        TabView(selection: $selectedTab) {
            ExpenseListView(container: container)
                .tabItem { Label("Expenses", systemImage: "list.bullet.rectangle") }
                .tag(Tab.expenses)

            ExpenseMapView(container: container)
                .tabItem { Label("Map", systemImage: "map") }
                .tag(Tab.map)

            SettingsView(container: container)
                .tabItem { Label("Settings", systemImage: "gearshape") }
                .tag(Tab.settings)
        }
    }
}
