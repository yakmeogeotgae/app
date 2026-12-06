import SwiftUI
import YakDesign

/// 로그인한 뒤의 뿌리 화면. 켜진 탭의 화면 하나만 그린다.
struct RootView: View {
    let familyName: String
    let onFamilyTap: () -> Void
    @State private var selectedTab: AppTab = .today
    #if DEBUG
        /// 실행 인자 `-gallery <쪽>`이면 갤러리의 그 쪽을 바로 연다(스크린샷용).
        @State private var launchGalleryPage = GalleryPage.fromLaunchArguments(ProcessInfo.processInfo.arguments)
    #endif

    var body: some View {
        GeometryReader { proxy in
            TabScreen(tab: selectedTab, familyName: familyName, onFamilyTap: onFamilyTap)
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    AppTabBar(items: AppTab.items, selection: $selectedTab, bottomInset: proxy.safeAreaInsets.bottom)
                }
        }
        // 키보드 높이가 탭 바 아래 여백에 들어가지 않게 한다.
        .ignoresSafeArea(.keyboard, edges: .bottom)
        #if DEBUG
            .fullScreenCover(item: $launchGalleryPage) { page in
                ComponentGallery(initialPage: page) { launchGalleryPage = nil }
            }
        #endif
    }
}

private struct TabScreen: View {
    let tab: AppTab
    let familyName: String
    let onFamilyTap: () -> Void

    var body: some View {
        switch tab {
        case .today: TodayScreen(familyName: familyName, onFamilyTap: onFamilyTap)
        case .medication: MedicationListScreen()
        case .history: HistoryScreen()
        case .family: FamilyScreen()
        }
    }
}

#Preview("화이트") {
    RootView(familyName: "콩이네", onFamilyTap: {})
        .preferredColorScheme(.light)
}

#Preview("다크") {
    RootView(familyName: "콩이네", onFamilyTap: {})
        .preferredColorScheme(.dark)
}
