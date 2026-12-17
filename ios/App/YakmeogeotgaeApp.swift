import SwiftUI
import YakDesign

@main
struct YakmeogeotgaeApp: App {
    @UIApplicationDelegateAdaptor(PushAppDelegate.self) private var pushDelegate
    private let dependencies = AppDependencies.live()

    init() {
        MascotRefresh.hideSystemIndicator()
        KakaoSetup.start()
    }

    var body: some Scene {
        WindowGroup {
            AppRootView(dependencies: dependencies)
                .onOpenURL { KakaoSetup.handle($0) }
        }
    }
}
