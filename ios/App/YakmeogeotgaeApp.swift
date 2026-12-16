import SwiftUI
import YakDesign

@main
struct YakmeogeotgaeApp: App {
    private let dependencies = AppDependencies.live()

    init() {
        MascotRefresh.hideSystemIndicator()
    }

    var body: some Scene {
        WindowGroup {
            AppRootView(dependencies: dependencies)
        }
    }
}
