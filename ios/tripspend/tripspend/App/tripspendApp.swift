import SwiftData
import SwiftUI

@main
struct tripspendApp: App {

    @State private var container = AppContainer()

    var body: some Scene {
        WindowGroup {
            RootView(container: container)
                .task { container.sync.start() }
        }
        .modelContainer(container.modelContainer)
    }
}
