import SwiftUI
import YakCore
import YakDesign

/// 가족 시작 화면(B1) 위에 가족 이름, 초대 코드, 참여 확인이 쌓인다(04 6절).
struct FamilyStartStack: View {
    @Bindable var flow: AppFlow
    let dependencies: AppDependencies
    /// 설정의 관리 실패 토스트(#34). 탭 바가 없어 아래에 가깝게 띄운다
    @State private var toast = ToastCenter()

    var body: some View {
        NavigationStack(path: $flow.familyPath) {
            FamilyStartScreen(
                onCreate: { flow.startFamily(.create) },
                onJoin: { flow.startFamily(.join) },
                onSettings: flow.openSettings
            )
            .familyDestinations(flow: flow, dependencies: dependencies)
        }
        .toastHost(toast, bottomOffset: Space.s24)
    }
}

/// B7에서 덮어 연 가족 흐름. 첫 화면은 가족 이름이나 초대 코드이고, 첫 화면에서 뒤로 가면 닫힌다(#18 AC-35).
struct FamilyCoverStack: View {
    @Bindable var flow: AppFlow
    let dependencies: AppDependencies
    let entry: FamilyEntry

    var body: some View {
        if let family = flow.petSetupFamily {
            PetSetup(flow: flow, dependencies: dependencies, family: family)
        } else {
            NavigationStack(path: $flow.familyPath) {
                FamilyRouteScreen(
                    route: entry.route,
                    flow: flow,
                    dependencies: dependencies,
                    onBack: flow.closeFamilyCover
                )
                .familyDestinations(flow: flow, dependencies: dependencies)
            }
        }
    }
}

/// 가족을 만든 직후의 반려동물 등록(B3). 뒤로 가기가 없다.
struct PetSetup: View {
    let flow: AppFlow
    let dependencies: AppDependencies
    let family: Family

    var body: some View {
        PetRegisterScreen(viewModel: makeViewModel())
    }

    private func makeViewModel() -> PetRegisterViewModel {
        let viewModel = PetRegisterViewModel(
            family: family,
            pets: dependencies.pets,
            errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) },
            onFinished: { [enter = flow.familyResults().enter, family] in enter(family) }
        )
        if dependencies.launch.fillsDesignSample {
            viewModel.selectedIcon = "dog1"
            viewModel.name.text = "콩이"
        }
        return viewModel
    }
}

private extension View {
    func familyDestinations(flow: AppFlow, dependencies: AppDependencies) -> some View {
        navigationDestination(for: FamilyRoute.self) { route in
            FamilyRouteScreen(route: route, flow: flow, dependencies: dependencies, onBack: flow.popFamilyRoute)
        }
    }
}

/// 경로 하나의 화면.
private struct FamilyRouteScreen: View {
    let route: FamilyRoute
    let flow: AppFlow
    let dependencies: AppDependencies
    let onBack: () -> Void

    var body: some View {
        switch route {
        case .familyName:
            FamilyNameScreen(viewModel: makeFamilyNameViewModel(), onBack: onBack)
        case .joinCode:
            JoinCodeScreen(viewModel: makeJoinCodeViewModel(), onBack: onBack, takeRejection: flow.consumeJoinRejection)
        case let .settings(route):
            SettingsDestination(route: route, flow: flow, dependencies: dependencies)
        case let .joinConfirm(check, code):
            JoinConfirmScreen(
                viewModel: JoinConfirmViewModel(
                    check: check,
                    code: code,
                    family: dependencies.family,
                    requests: flow.familyRequests,
                    onJoined: flow.familyResults().joined,
                    onRejected: flow.familyResults().rejected
                ),
                onBack: onBack
            )
        }
    }

    private func makeFamilyNameViewModel() -> FamilyNameViewModel {
        let viewModel = FamilyNameViewModel(
            family: dependencies.family,
            errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) },
            requests: flow.familyRequests,
            onCreated: flow.familyResults().created
        )
        if dependencies.launch.fillsDesignSample {
            viewModel.choose("콩이네")
        }
        return viewModel
    }

    private func makeJoinCodeViewModel() -> JoinCodeViewModel {
        let viewModel = JoinCodeViewModel(
            family: dependencies.family,
            clock: dependencies.clock,
            tick: { try await Task.sleep(for: .seconds(1)) },
            onFound: flow.familyResults().found,
            onEnter: flow.familyResults().enter
        )
        if dependencies.launch.fillsDesignSample {
            viewModel.code = "KG4A2"
        }
        return viewModel
    }
}

/// 탭 화면과 그 위의 가족 바꾸기 시트, 덮어 연 가족 흐름, 토스트.
/// 지금 가족이 없으면 마지막으로 본 가족을 불러온다(#18 AC-36).
struct MainView: View {
    @Bindable var flow: AppFlow
    let dependencies: AppDependencies
    let alerts: AlertsViewModel
    private var pushInbox: PushInbox {
        dependencies.pushInbox
    }

    @State private var toast: ToastCenter
    @Environment(\.scenePhase) private var scenePhase
    /// 지금 가족의 가족 탭. 시트와 다이얼로그가 탭 바 위를 덮게 여기서 든다(#33)
    @State private var familyTab: FamilyTabSession?
    /// 지금 가족의 오늘 화면. 탭을 바꿔도 남아 되돌리기 토스트가 그 가족에 닿는다(#21 AC-28).
    @State private var today: TodayViewModel?
    /// 지금 가족의 약 탭. 탭을 바꿔도 목록과 화면 경로가 남는다(#25)
    @State private var medication: MedicationListViewModel?
    /// 지금 가족의 기록 탭. 탭을 바꿔도 고른 달과 날이 남는다(#31)
    @State private var history: HistoryViewModel?
    /// 마지막으로 연 복용 시트. 닫히는 동안에도 내용을 그린다
    @State private var doseSheet: DoseSheetContent?
    @State private var dialog: AppDialogContent?
    #if DEBUG
        @State private var ranSituation = false
    #endif

    init(flow: AppFlow, dependencies: AppDependencies, alerts: AlertsViewModel) {
        self.flow = flow
        self.dependencies = dependencies
        self.alerts = alerts
        _toast = State(initialValue: dependencies.launch.toastCenter())
    }

    var body: some View {
        Group {
            if let family = flow.currentFamily {
                if let today, let medication, let history, history.family.id == family.id, today.family.id == family.id,
                   medication.familyId == family.id
                {
                    RootView(
                        today: today,
                        medication: medication,
                        history: history,
                        initialTab: launchTab,
                        isFamilyTabPushed: !flow.familyTabPath.isEmpty,
                        requestedMedicationId: flow.requestedMedicationId,
                        onMedicationOpened: { flow.requestedMedicationId = nil },
                        isOffline: alerts.isOffline,
                        todayRequests: flow.todayRequests,
                        onRegisterPet: flow.showPetRegister,
                        onFamilyTap: { flow.showsFamilySwitch = true }
                    ) {
                        if let session = familyTab, session.familyId == family.id {
                            FamilyTabStack(flow: flow, dependencies: dependencies, family: family, session: session)
                                .id(family.id)
                        }
                    }
                    .familyTabModals(familyTab)
                } else {
                    AppColor.page
                        .ignoresSafeArea()
                }
            } else {
                FamilyLoading(viewModel: FamilyLoadViewModel(
                    family: dependencies.family,
                    onLoaded: flow.familyResults(opensSwitchOnLoad: dependencies.launch.screen == .familySwitch).loaded
                ))
            }
        }
        .toastHost(toast)
        .task(id: scenePhase == .active) {
            guard scenePhase == .active else { return }
            await alerts.mainBecameActive()
            #if DEBUG
                if let situation = dependencies.launch.situation, !ranSituation {
                    ranSituation = true
                    runSituation(situation.rawValue)
                }
            #endif
        }
        .onDisappear { alerts.leftMain() }
        // 누른 푸시를 연다. 지금 가족이나 그 가족의 오늘 화면이 생기면 다시 본다(#43 AC-4, AC-10).
        .task(id: PushKey(
            push: pushInbox.pending,
            familyId: flow.currentFamily?.id,
            todayId: today?.family.id,
            reloadCount: alerts.reloadCount
        )) {
            guard let push = pushInbox.pending else { return }
            await PushOpener.open(
                push, inbox: pushInbox, flow: flow, family: dependencies.family, today: today
            )
        }
        .task(id: alerts.reloadCount) {
            guard alerts.reloadCount > 0 else { return }
            await ScreenReload.run(
                today: today, medication: medication, history: history, family: familyTab?.family
            )
        }
        #if DEBUG
        .environment(\.situationRunner, SituationRunner(run: runSituation))
        #endif
        .appSheet(isPresented: $flow.showsFamilySwitch) {
            FamilySwitchSheet(
                viewModel: FamilySwitchViewModel(
                    family: dependencies.family,
                    currentFamilyId: flow.currentFamily?.id,
                    onSelect: flow.familyResults().enter
                ),
                onCreate: { flow.startFamily(.create) },
                onJoin: { flow.startFamily(.join) }
            )
        }
        .appSheet(isPresented: Binding(
            get: { TodayModals.showsSheet(today) },
            set: {
                if !$0 {
                    today?.closeSheet()
                }
            }
        ), handleSpacing: Space.s12) {
            if let today, let content = today.sheet ?? doseSheet {
                DoseSheetView(content: content, viewModel: today)
            }
        }
        .appDialog(item: $dialog)
        .onChange(of: today?.sheet) { _, sheet in
            if let sheet {
                doseSheet = sheet
            }
        }
        // 가족을 바꾸면 새 뷰모델이라 앞 가족의 시트와 다이얼로그가 닫힌다(#22 AC-23).
        .onChange(of: today?.dialog) { _, _ in
            dialog = TodayModals.dialog(of: today)
        }
        // 오늘 화면의 토스트는 오늘 탭을 떠나도 띄운다(#21 AC-14, AC-15). 다른 가족의 뷰모델은 이미 바뀌어 오지 않는다.
        .onChange(of: today?.toast) { _, request in
            guard let request, let today else { return }
            TodayToasts.show(request.toast, viewModel: today, center: toast)
        }
        .fullScreenCover(item: $flow.familyCover) { entry in
            FamilyCoverStack(flow: flow, dependencies: dependencies, entry: entry)
                .modifier(SystemDialogHost(
                    alerts: alerts, legalLinks: dependencies.legalLinks, storeURL: dependencies.storeURL
                ))
        }
        #if DEBUG
        .onChange(of: scenePhase) { _, phase in
            guard phase == .background else { return }
            Task { await dependencies.applyBackgroundSample() }
        }
        #endif
        .onChange(of: flow.currentFamily?.id, initial: true) { _, id in
            guard familyTab?.familyId != id else { return }
            familyTab = flow.currentFamily.map { FamilyTabSession.make(
                family: $0,
                dependencies: dependencies,
                flow: flow
            ) }
        }
        .onChange(of: flow.currentFamily, initial: true) { _, new in
            if let new {
                if let today, today.family.id == new.id {
                    // 같은 가족의 값(이름, 구성원)만 바뀌었다. 하던 기록과 토스트는 그대로 둔다.
                    SameFamilyUpdate.apply(
                        new,
                        today: today,
                        medication: medication,
                        history: history,
                        familyTab: familyTab
                    )
                } else {
                    // 앞 가족의 토스트와 요청 결과는 새 가족 화면에 반영하지 않는다(#21 AC-28).
                    toast.dismiss()
                    today = TodayViewModel(family: new, repository: dependencies.today, clock: dependencies.clock)
                    medication = makeMedicationViewModel(family: new)
                    history = makeHistoryViewModel(family: new)
                }
            }
            if let message = flow.consumeToast() {
                toast.show(AppToastItem(icon: .check, message: message))
            }
        }
    }

    private struct PushKey: Equatable {
        let push: PushPayload?
        let familyId: String?
        let todayId: String?
        let reloadCount: Int
    }

    private func runSituation(_ id: String) {
        #if DEBUG
            guard let situation = DebugSituation(rawValue: id),
                  let controls = dependencies.debugControls else { return }
            Task {
                await controls.run(situation, alerts: alerts, clock: dependencies.clock)
                if situation == .serverError {
                    // 처음 불러오기가 실패한 전체 화면을 보려고 뷰모델을 새로 만든다
                    today = flow.currentFamily.map {
                        TodayViewModel(family: $0, repository: dependencies.today, clock: dependencies.clock)
                    }
                }
            }
        #endif
    }

    private var launchTab: AppTab {
        if dependencies.launch.screen?.opensMedicationTab == true {
            return .medication
        }
        if dependencies.launch.screen?.opensHistoryTab == true {
            return .history
        }
        return dependencies.launch.screen?.opensFamilyTab == true ? .family : .today
    }

    private func makeHistoryViewModel(family: Family) -> HistoryViewModel {
        let viewModel = HistoryViewModel(family: family, repository: dependencies.history, clock: dependencies.clock)
        #if DEBUG
            if dependencies.launch.screen == .historyPet {
                viewModel.selectPet(MockData.ID.kongi)
                viewModel.selectDay(LocalDate(dependencies.clock.now).adding(days: -1))
            }
        #endif
        return viewModel
    }

    private func makeMedicationViewModel(family: Family) -> MedicationListViewModel {
        let viewModel = MedicationListViewModel(
            familyId: family.id,
            familyName: family.name,
            repository: dependencies.medications,
            clock: dependencies.clock
        )
        viewModel.onPrescribed = { [alerts] in
            Task { await alerts.prescriptionCreated() } // lint: task-ok 디버그 상황은 갤러리를 닫아도 끝나야 한다
        }
        switch dependencies.launch.screen {
        case .addMedication: viewModel.path = [.add]
        case .medicationDetail: viewModel.path = [.detail(MockData.ID.heart)]
        default: break
        }
        return viewModel
    }
}

/// 같은 가족의 새 값(이름, 구성원)을 네 탭의 뷰모델에 넣는다(#65 AC-3).
@MainActor
enum SameFamilyUpdate {
    static func apply(
        _ family: Family,
        today: TodayViewModel,
        medication: MedicationListViewModel?,
        history: HistoryViewModel?,
        familyTab: FamilyTabSession?
    ) {
        today.family = family
        medication?.familyName = family.name
        history?.family = family
        familyTab?.family.familyName = family.name
    }
}

/// 다시 연결되거나 다시 로그인하면 네 탭의 값을 다시 읽는다(#37 AC-2, AC-4).
@MainActor
enum ScreenReload {
    static func run(
        today: TodayViewModel?,
        medication: MedicationListViewModel?,
        history: HistoryViewModel?,
        family: FamilyViewModel?
    ) async {
        await today?.load()
        await medication?.load()
        await history?.load()
        await family?.load()
    }
}

/// 지금 가족을 불러오는 동안의 빈 화면.
private struct FamilyLoading: View {
    @State private var viewModel: FamilyLoadViewModel

    init(viewModel: FamilyLoadViewModel) {
        _viewModel = State(initialValue: viewModel)
    }

    /// `다시 시도`를 누른 횟수. 바뀌면 다시 불러온다
    @State private var retryCount = 0

    var body: some View {
        Group {
            if viewModel.error == nil {
                AppColor.page
            } else {
                FullScreenError(
                    title: String(localized: "load_failed_title"),
                    message: String(localized: "load_failed_message"),
                    retryTitle: String(localized: "common_retry")
                ) {
                    retryCount += 1
                }
            }
        }
        .ignoresSafeArea()
        .task(id: retryCount) { await viewModel.load() }
    }
}
