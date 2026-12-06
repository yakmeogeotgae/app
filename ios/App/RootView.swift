import SwiftUI
import YakCore
import YakDesign

/// 로그인한 뒤의 뿌리 화면. 켜진 탭의 화면 하나만 그린다.
struct RootView<FamilyTab: View>: View {
    let today: TodayViewModel
    let onFamilyTap: () -> Void
    /// 가족 탭의 화면. 지금 가족과 흐름을 아는 쪽이 만든다
    let familyTab: FamilyTab
    /// 가족 탭에서 화면을 밀어 넣었는지. 밀어 넣은 화면에는 탭 바가 없다(G8, B3)
    let isFamilyTabPushed: Bool
    @State private var selectedTab: AppTab

    init(
        today: TodayViewModel,
        initialTab: AppTab = .today,
        isFamilyTabPushed: Bool = false,
        onFamilyTap: @escaping () -> Void,
        @ViewBuilder familyTab: () -> FamilyTab
    ) {
        self.today = today
        self.onFamilyTap = onFamilyTap
        self.familyTab = familyTab()
        self.isFamilyTabPushed = isFamilyTabPushed
        _selectedTab = State(initialValue: initialTab)
    }

    #if DEBUG
        /// 실행 인자 `-gallery <쪽>`이면 갤러리의 그 쪽을 바로 연다(스크린샷용).
        @State private var launchGalleryPage = GalleryPage.fromLaunchArguments(ProcessInfo.processInfo.arguments)
    #endif

    var body: some View {
        GeometryReader { proxy in
            TabScreen(tab: selectedTab, today: today, onFamilyTap: onFamilyTap, familyTab: familyTab)
                .safeAreaInset(edge: .bottom, spacing: 0) {
                    if !(selectedTab == .family && isFamilyTabPushed) {
                        AppTabBar(
                            items: AppTab.items,
                            selection: $selectedTab,
                            bottomInset: proxy.safeAreaInsets.bottom
                        )
                    }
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

private struct TabScreen<FamilyTab: View>: View {
    let tab: AppTab
    let today: TodayViewModel
    let onFamilyTap: () -> Void
    let familyTab: FamilyTab

    var body: some View {
        switch tab {
        case .today: TodayScreen(viewModel: today, onFamilyTap: onFamilyTap)
        case .medication: MedicationListScreen()
        case .history: HistoryScreen()
        case .family: familyTab
        }
    }
}

#Preview("화이트") {
    RootView(today: .preview, onFamilyTap: {}) { Color.clear }
        .toastHost(ToastCenter())
        .preferredColorScheme(.light)
}

#Preview("다크") {
    RootView(today: .preview, onFamilyTap: {}) { Color.clear }
        .toastHost(ToastCenter())
        .preferredColorScheme(.dark)
}

private extension TodayViewModel {
    /// 프리뷰: 시안 시각의 콩이네
    static var preview: TodayViewModel {
        let clock = FixedClock(MockData.designTime)
        let family = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])
        return TodayViewModel(
            family: family,
            repository: TodayRepository(api: MockApiClient(clock: clock)),
            clock: clock
        )
    }
}
