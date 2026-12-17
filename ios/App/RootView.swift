import SwiftUI
import YakCore
import YakDesign

/// 로그인한 뒤의 뿌리 화면. 켜진 탭의 화면 하나만 그린다.
struct RootView<FamilyTab: View>: View {
    let today: TodayViewModel
    let medication: MedicationListViewModel
    let history: HistoryViewModel
    let onFamilyTap: () -> Void
    /// 가족 탭의 화면. 지금 가족과 흐름을 아는 쪽이 만든다
    let familyTab: FamilyTab
    /// 가족 탭에서 화면을 밀어 넣었는지. 밀어 넣은 화면에는 탭 바가 없다(G8, B3)
    let isFamilyTabPushed: Bool
    /// 약 탭에 열 약 상세. 열고 `onMedicationOpened`를 부른다(#64 AC-6)
    let requestedMedicationId: String?
    let onMedicationOpened: () -> Void
    let isOffline: Bool
    /// 푸시가 오늘 탭을 열라고 한 횟수. 바뀌면 오늘 탭을 고른다(#43 AC-4)
    let todayRequests: Int
    /// 가족 탭에 반려동물 등록을 쌓는다
    let onRegisterPet: () -> Void
    @State private var selectedTab: AppTab

    init(
        today: TodayViewModel,
        medication: MedicationListViewModel,
        history: HistoryViewModel,
        initialTab: AppTab = .today,
        isFamilyTabPushed: Bool = false,
        requestedMedicationId: String? = nil,
        onMedicationOpened: @escaping () -> Void = {},
        isOffline: Bool = false,
        todayRequests: Int = 0,
        onRegisterPet: @escaping () -> Void = {},
        onFamilyTap: @escaping () -> Void,
        @ViewBuilder familyTab: () -> FamilyTab
    ) {
        self.today = today
        self.medication = medication
        self.history = history
        self.onFamilyTap = onFamilyTap
        self.familyTab = familyTab()
        self.isFamilyTabPushed = isFamilyTabPushed
        self.requestedMedicationId = requestedMedicationId
        self.onMedicationOpened = onMedicationOpened
        self.isOffline = isOffline
        self.todayRequests = todayRequests
        self.onRegisterPet = onRegisterPet
        _selectedTab = State(initialValue: initialTab)
    }

    #if DEBUG
        /// 실행 인자 `-gallery <쪽>`이면 갤러리의 그 쪽을 바로 연다(스크린샷용).
        @Environment(\.situationRunner) private var situationRunner
        @State private var launchGalleryPage = GalleryPage.fromLaunchArguments(ProcessInfo.processInfo.arguments)
    #endif

    private var hidesTabBar: Bool {
        (selectedTab == .family && isFamilyTabPushed) || (selectedTab == .medication && !medication.path.isEmpty)
    }

    var body: some View {
        GeometryReader { proxy in
            TabScreen(
                tab: selectedTab,
                today: today,
                medication: medication,
                history: history,
                onFamilyTap: onFamilyTap,
                onAddMedication: {
                    selectedTab = .medication
                    medication.path = [.add]
                },
                onRegisterPet: {
                    selectedTab = .family
                    onRegisterPet()
                },
                familyTab: familyTab
            )
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if !hidesTabBar {
                    VStack(spacing: 0) {
                        if isOffline {
                            OfflineBanner(String(localized: "offline_banner"))
                        }
                        AppTabBar(
                            items: AppTab.items,
                            selection: $selectedTab,
                            bottomInset: proxy.safeAreaInsets.bottom
                        )
                    }
                }
            }
        }
        // 키보드 높이가 탭 바 아래 여백에 들어가지 않게 한다. 탭 바가 없는 입력 화면은 키보드를 피한다(#25 AC-17).
        .ignoresSafeArea(hidesTabBar ? [] : .keyboard, edges: .bottom)
        .onChange(of: requestedMedicationId) { _, id in
            guard let id else { return }
            medication.path = [.detail(id)]
            selectedTab = .medication
            onMedicationOpened()
        }
        .onChange(of: todayRequests) {
            medication.path = []
            selectedTab = .today
        }
        #if DEBUG
        .fullScreenCover(item: $launchGalleryPage) { page in
            ComponentGallery(
                initialPage: page,
                situations: DebugSituation.allCases.map(\.gallery),
                onSituation: situationRunner.run
            ) { launchGalleryPage = nil }
        }
        #endif
    }
}

private struct TabScreen<FamilyTab: View>: View {
    let tab: AppTab
    let today: TodayViewModel
    let medication: MedicationListViewModel
    let history: HistoryViewModel
    let onFamilyTap: () -> Void
    let onAddMedication: () -> Void
    let onRegisterPet: () -> Void
    let familyTab: FamilyTab

    var body: some View {
        switch tab {
        case .today:
            TodayScreen(
                viewModel: today,
                onFamilyTap: onFamilyTap,
                onAddMedication: onAddMedication,
                onRegisterPet: onRegisterPet
            )
        case .medication: MedicationTabStack(viewModel: medication, onFamilyTap: onFamilyTap)
        case .history: HistoryScreen(viewModel: history, onFamilyTap: onFamilyTap)
        case .family: familyTab
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        RootView(today: .preview, medication: .preview, history: .preview, onFamilyTap: {}) { Color.clear }
            .toastHost(ToastCenter())
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        RootView(today: .preview, medication: .preview, history: .preview, onFamilyTap: {}) { Color.clear }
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
#endif
