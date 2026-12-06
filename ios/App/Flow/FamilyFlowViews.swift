import SwiftUI
import YakCore
import YakDesign

/// 가족 시작 화면(B1) 위에 가족 이름, 초대 코드, 참여 확인이 쌓인다(04 6절).
struct FamilyStartStack: View {
    @Bindable var flow: AppFlow
    let dependencies: AppDependencies

    var body: some View {
        NavigationStack(path: $flow.familyPath) {
            FamilyStartScreen(
                onCreate: { flow.startFamily(.create) },
                onJoin: { flow.startFamily(.join) },
                onSettings: {}
            )
            .familyDestinations(flow: flow, dependencies: dependencies)
        }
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
            onFinished: { [flow, family] in flow.enterFamily(family) }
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
        case let .joinConfirm(check, code):
            JoinConfirmScreen(
                viewModel: JoinConfirmViewModel(
                    check: check,
                    code: code,
                    family: dependencies.family,
                    requests: flow.familyRequests,
                    onJoined: { [flow] in flow.joined($0) },
                    onRejected: { [flow] in flow.rejectJoin($0) }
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
            onCreated: { [flow] in flow.familyCreated($0) }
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
            onFound: { [flow] in flow.showJoinConfirm($0, code: $1) },
            onEnter: { [flow] in flow.enterFamily($0) }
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
    @State private var toast = ToastCenter()
    /// 지금 가족의 가족 탭. 시트와 다이얼로그가 탭 바 위를 덮게 여기서 든다(#33)
    @State private var familyTab: FamilyTabSession?
    #if DEBUG
        @Environment(\.scenePhase) private var scenePhase
    #endif
    /// 지금 가족의 오늘 화면. 탭을 바꿔도 남아 되돌리기 토스트가 그 가족에 닿는다(#21 AC-28).
    @State private var today: TodayViewModel?

    var body: some View {
        Group {
            if let family = flow.currentFamily {
                if let today, today.family.id == family.id {
                    RootView(
                        today: today,
                        initialTab: dependencies.launch.screen?.opensFamilyTab == true ? .family : .today,
                        isFamilyTabPushed: !flow.familyTabPath.isEmpty,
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
                    onLoaded: { [flow] family in
                        if let family {
                            flow.enterFamily(family)
                            flow.showsFamilySwitch = dependencies.launch.screen == .familySwitch
                        } else {
                            flow.go(to: .familyStart)
                        }
                    }
                ))
            }
        }
        .toastHost(toast)
        .appSheet(isPresented: $flow.showsFamilySwitch) {
            FamilySwitchSheet(
                viewModel: FamilySwitchViewModel(
                    family: dependencies.family,
                    currentFamilyId: flow.currentFamily?.id,
                    onSelect: { [flow] in flow.enterFamily($0) }
                ),
                onCreate: { flow.startFamily(.create) },
                onJoin: { flow.startFamily(.join) }
            )
        }
        // 오늘 화면의 토스트는 오늘 탭을 떠나도 띄운다(#21 AC-14, AC-15). 다른 가족의 뷰모델은 이미 바뀌어 오지 않는다.
        .onChange(of: today?.toast) { _, request in
            guard let request, let today else { return }
            TodayToasts.show(request.toast, viewModel: today, center: toast)
        }
        .fullScreenCover(item: $flow.familyCover) { entry in
            FamilyCoverStack(flow: flow, dependencies: dependencies, entry: entry)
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
                    today.family = new
                } else {
                    // 앞 가족의 토스트와 요청 결과는 새 가족 화면에 반영하지 않는다(#21 AC-28).
                    toast.dismiss()
                    today = TodayViewModel(family: new, repository: dependencies.today, clock: dependencies.clock)
                }
            }
            if let message = flow.consumeToast() {
                toast.show(AppToastItem(icon: .check, message: message))
            }
        }
    }
}

/// 지금 가족을 불러오는 동안의 빈 화면.
private struct FamilyLoading: View {
    @State private var viewModel: FamilyLoadViewModel

    init(viewModel: FamilyLoadViewModel) {
        _viewModel = State(initialValue: viewModel)
    }

    var body: some View {
        AppColor.page
            .ignoresSafeArea()
            .task { await viewModel.load() }
    }
}
