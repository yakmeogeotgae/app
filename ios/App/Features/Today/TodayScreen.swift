import SwiftUI
import YakCore
import YakDesign

/// 오늘 탭의 화면(App-2-Home, C1, H2, H4, H5). 머리 영역 아래에 놓침 배너, 접힌 줄, 시각 묶음, 내일 새벽 구역이 있다.
/// 화면이 보이면 불러오고, 앱이 앞으로 오거나 경계 시각이 되면 다시 불러온다(04 7절).
/// 토스트는 뷰모델과 함께 MainView가 넘긴다(`TodayToasts`). 오늘 탭을 떠나도 기록 결과의 토스트가 나온다.
struct TodayScreen: View {
    let viewModel: TodayViewModel
    let onFamilyTap: () -> Void
    var onAddMedication: () -> Void = {}
    var onRegisterPet: () -> Void = {}
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    /// 뷰모델(가족)과 앱 상태가 바뀌면 화면의 작업을 다시 시작한다
    private struct RunKey: Equatable {
        let viewModel: ObjectIdentifier
        let isActive: Bool
    }

    var body: some View {
        Group {
            switch viewModel.phase {
            case .loading:
                TodayLoading(familyName: viewModel.family.name, onFamilyTap: onFamilyTap)
                    .transition(.opacity)
            case .failed:
                FullScreenError(
                    title: TodayText.errorTitle,
                    message: TodayText.errorMessage,
                    retryTitle: TodayText.retry
                ) {
                    viewModel.retryLoad()
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(AppColor.page)
            case .loaded:
                if let content = viewModel.content {
                    TodayLoaded(
                        familyName: viewModel.family.name,
                        content: content,
                        celebration: viewModel.celebration,
                        onFamilyTap: onFamilyTap,
                        onGive: viewModel.give,
                        onRowTap: viewModel.rowTapped,
                        onNudge: viewModel.openNudge,
                        onAddMedication: onAddMedication,
                        onRegisterPet: onRegisterPet,
                        onRefresh: { await viewModel.load() },
                        scrollTarget: viewModel.scrollTarget,
                        onScrolled: viewModel.scrolled
                    )
                    .transition(.opacity)
                    // 가족을 바꾸면 접힌 줄의 펼침 같은 화면 상태를 처음으로 돌린다(spec "AI가 정한 것").
                    .id(viewModel.family.id)
                }
            }
        }
        // M11: 뼈대에서 내용으로 0.25초 페이드
        .animation(
            Motion.resolve(Motion.enter(ComponentMotion.contentFade), reduceMotion: reduceMotion),
            value: viewModel.phase
        )
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("TodayScreen")
        // 가족을 바꾸면 새 뷰모델이 오고, 앱이 앞으로 오면 다시 불러온다. 앞의 작업은 취소된다(AC-22, AC-23, AC-28).
        .task(id: RunKey(viewModel: ObjectIdentifier(viewModel), isActive: scenePhase == .active)) {
            await viewModel.run(isActive: scenePhase == .active)
        }
        // 먹였어요를 누른 순간 한 번 울린다. 마지막 약이어도 다시 울리지 않는다(12-motion 3절).
        .sensoryFeedback(Haptic.success.feedback, trigger: viewModel.celebration?.id)
    }
}

/// 오늘 화면 뷰모델의 토스트 요청을 앱의 `ToastCenter`에 띄운다. 뷰모델과 토스트를 함께 가진 MainView가 부른다.
@MainActor
enum TodayToasts {
    static func show(_ toast: TodayViewModel.Toast, viewModel: TodayViewModel, center: ToastCenter) {
        switch toast {
        case let .given(message, doseId):
            center.show(AppToastItem(
                icon: .check,
                message: message,
                action: AppToastAction(title: TodayText.undo, isUndo: true) { [weak viewModel] in
                    viewModel?.undoTapped(doseId)
                }
            ))
        case .deleted:
            center.show(AppToastItem(icon: .warn, message: String(localized: "rx_deleted_toast")))
        case .skipped:
            center.show(AppToastItem(icon: .skip, message: String(localized: "today_skipped_toast")))
        case .canceled:
            center.show(AppToastItem(icon: .undo, message: TodayText.canceledToast))
        case let .failed(retry):
            center.show(AppToastItem(
                icon: .cloudOff,
                message: TodayText.recordFailedToast,
                action: AppToastAction(title: TodayText.retry) { [weak viewModel] in
                    viewModel?.retryTapped(retry)
                }
            ))
        case let .alreadyRecorded(nickname):
            center.show(AppToastItem(icon: .check, message: TodayText.alreadyGivenTitle(nickname)))
        case let .nudged(message):
            center.show(AppToastItem(icon: .send, message: message))
        case .dismiss:
            center.dismiss()
        }
    }
}

/// 처음 불러오는 화면(M11). 머리 영역은 가족 이름만 두고 아래에 뼈대를 보인다.
private struct TodayLoading: View {
    let familyName: String
    let onFamilyTap: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            TodayHeader(
                familyName: familyName,
                dateText: " ",
                countText: " ",
                statusText: " ",
                progress: 0,
                mood: .happy,
                familyHint: String(localized: "family_switch_open_hint"),
                onFamilyTap: onFamilyTap
            )
            SkeletonList()
        }
        .background(AppColor.page)
    }
}

/// 불러온 뒤의 화면. 머리 영역은 그대로 두고 아래 목록이 스크롤된다.
private struct TodayLoaded: View {
    let familyName: String
    let content: TodayContent
    let celebration: TodayViewModel.Celebration?
    let onFamilyTap: () -> Void
    let onGive: (String) -> Void
    let onRowTap: (String) -> Void
    let onNudge: (String) -> Void
    let onAddMedication: () -> Void
    let onRegisterPet: () -> Void
    let onRefresh: @MainActor () async -> Bool
    let scrollTarget: Date?
    let onScrolled: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            TodayHeader(
                familyName: familyName,
                dateText: content.header.dateText,
                countText: content.header.countText,
                statusText: content.header.statusText,
                progress: content.header.progress,
                mood: content.header.mood,
                familyHint: String(localized: "family_switch_open_hint"),
                onFamilyTap: onFamilyTap
            )
            ScrollViewReader { proxy in
                ScrollView {
                    TodayList(
                        content: content,
                        celebration: celebration,
                        onGive: onGive,
                        onRowTap: onRowTap,
                        onNudge: onNudge,
                        onAddMedication: onAddMedication,
                        onRegisterPet: onRegisterPet
                    )
                    .padding(.horizontal, Space.screen)
                    .padding(.bottom, Space.s24)
                }
                .mascotRefreshable(onRefresh)
                // 누른 푸시의 시각 묶음으로 간다(#43 AC-5). 접힌 묶음과 없는 시각은 그대로다
                .onChange(of: scrollTarget, initial: true) { _, target in
                    guard let target else { return }
                    proxy.scrollTo(target, anchor: .top)
                    onScrolled()
                }
            }
        }
        .background(AppColor.page)
    }
}

/// 배너, 접힌 줄, 시각 묶음, 내일 새벽, 끝 안내나 빈 상태
struct TodayList: View {
    let content: TodayContent
    let celebration: TodayViewModel.Celebration?
    let onGive: (String) -> Void
    let onRowTap: (String) -> Void
    let onNudge: (String) -> Void
    let onAddMedication: () -> Void
    let onRegisterPet: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        LazyVStack(alignment: .leading, spacing: 0) {
            if let banner = content.missedBanner {
                MissedBanner(text: banner)
            }
            if let fold = content.fold {
                DoneFold(title: fold.title, detail: fold.detail) {
                    groups(fold.groups)
                }
                .padding(.bottom, Space.s8)
                .accessibilityIdentifier("TodayDoneFold")
                .transition(fade)
            }
            groups(content.groups)
            if let dawn = content.dawn {
                TodayDawnSection(dawn: dawn, rows: { rows($0) })
                    .transition(fade)
            }
            if let finished = content.finished {
                TodayFinished(finished: finished)
                    .transition(fade)
            }
            if let empty = content.empty {
                EmptyState(
                    mood: .happy,
                    title: empty == .noPet ? TodayText.emptyNoPetTitle : TodayText.emptyTitle,
                    message: empty == .noPet ? TodayText.emptyNoPetMessage : TodayText.emptyMessage,
                    actionTitle: empty == .noPet ? TodayText.emptyNoPetAction : TodayText.emptyAction,
                    action: empty == .noPet ? onRegisterPet : onAddMedication
                )
                .padding(.top, Space.s28)
                .transition(fade)
            }
        }
        // 놓침 배너가 높이를 펼치며 나오고(M8), 다 챙긴 묶음이 접힌 줄로 모인다(M7).
        // 동작 줄이기면 곡선을 두지 않아 남은 줄이 바로 옮겨 간다. 페이드는 배너와 각 구역의 전환이 가진다(#154).
        .animation(reduceMotion ? nil : Motion.enter(Motion.normal), value: content)
    }

    private var fade: AnyTransition {
        .opacity.animation(Motion.resolve(Motion.enter(Motion.normal), reduceMotion: reduceMotion))
    }

    private func groups(_ groups: [TodayContent.Group]) -> some View {
        ForEach(groups) { group in
            VStack(alignment: .leading, spacing: 0) {
                TimeHeader(group.title, note: group.missedNote, isMissed: group.missedNote != nil)
                rows(group.rows)
            }
            .transition(fade)
        }
    }

    private func rows(_ rows: [DoseRowItem]) -> some View {
        ForEach(rows) { row in
            VStack(spacing: 0) {
                DoseRow(
                    dose: row,
                    effect: effect(for: row.id),
                    onTap: { onRowTap(row.id) },
                    onGive: { onGive(row.id) },
                    onNudge: { onNudge(row.id) }
                )
                if row.id != rows.last?.id {
                    Rectangle()
                        .fill(AppColor.line)
                        .frame(height: Stroke.card)
                        .accessibilityHidden(true)
                }
            }
        }
    }

    private func effect(for doseId: String) -> DoseRowEffect? {
        guard let celebration, celebration.doseId == doseId else { return nil }
        return DoseRowEffect(id: celebration.id, kind: celebration.kind == .mascot ? .mascot : .paw)
    }
}

/// M8: 놓침 배너는 위에서 높이를 펼치며 나온다. 동작 줄이기면 페이드만 한다(AC-21, AC-22).
struct MissedBanner: View {
    let text: String
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        InfoBanner(text, kind: .miss, icon: .warn)
            .padding(.bottom, Space.s8)
            .transition(.asymmetric(
                // 동작 줄이기면 목록에 곡선이 없어 전환이 페이드를 가진다(#154)
                insertion: reduceMotion
                    ? BannerEntrance.fade.transition.animation(Motion.resolve(Motion.enter(), reduceMotion: true))
                    : BannerEntrance.slide.transition,
                // 접힐 때는 0.2초(12-motion "배너")
                removal: BannerEntrance.of(reduceMotion: reduceMotion).transition
                    .animation(Motion.resolve(Motion.exit(Motion.fast), reduceMotion: reduceMotion))
            ))
            .accessibilityIdentifier("TodayMissedBanner")
    }
}

/// 놓침 배너가 나오는 모양(M8). 동작 줄이기면 페이드만 한다(AC-21).
enum BannerEntrance: Equatable {
    case slide
    case fade

    static func of(reduceMotion: Bool) -> BannerEntrance {
        reduceMotion ? .fade : .slide
    }

    var transition: AnyTransition {
        switch self {
        case .slide: .move(edge: .top).combined(with: .opacity)
        case .fade: .opacity
        }
    }
}

/// 밤 11시 뒤의 `내일 새벽` 구역(H5-LateNight)
private struct TodayDawnSection<Rows: View>: View {
    let dawn: TodayContent.Dawn
    @ViewBuilder let rows: ([DoseRowItem]) -> Rows

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: Space.s10) {
                Text(TodayText.dawnTitle)
                    .appFont(AppFont.sectionTitle)
                    .foregroundStyle(AppColor.text)
                    .accessibilityAddTraits(.isHeader)
                StatusBadge(dawn.dateText, kind: .neutral)
            }
            .padding(.top, Space.s10)
            rows(dawn.rows)
            Text(TodayText.dawnNote)
                .appFont(AppFont.waitNote)
                .foregroundStyle(AppColor.hint)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, Space.s4)
        }
        .accessibilityIdentifier("TodayDawn")
    }
}

/// 다 챙긴 날의 끝 안내(H4-AllDone)
private struct TodayFinished: View {
    let finished: TodayContent.Finished

    var body: some View {
        VStack(spacing: Space.s6) {
            Text(finished.title)
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
            if let detail = finished.detail {
                Text(detail)
                    .appFont(AppFont.sub14)
                    .foregroundStyle(AppColor.sub)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity)
        .padding(.top, ComponentSize.finishedTop)
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("TodayFinished")
    }
}

#if DEBUG
    #Preview("화이트") {
        TodayScreenPreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        TodayScreenPreview()
            .preferredColorScheme(.dark)
    }

    private struct TodayScreenPreview: View {
        @State private var toast = ToastCenter()
        @State private var viewModel: TodayViewModel = {
            let clock = FixedClock(MockData.designTime)
            let api = MockApiClient(clock: clock)
            let family = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])
            return TodayViewModel(family: family, repository: TodayRepository(api: api), clock: clock)
        }()

        var body: some View {
            TodayScreen(viewModel: viewModel, onFamilyTap: {})
                .toastHost(toast)
        }
    }
#endif
