import SwiftUI
import YakCore
import YakDesign

/// App-4-History, App-4-HistoryPet. 화면이 보이면 불러오고, 앱이 앞으로 오거나 경계 시각이 되면 다시 불러온다.
struct HistoryScreen: View {
    let viewModel: HistoryViewModel
    let onFamilyTap: () -> Void
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private struct RunKey: Equatable {
        let viewModel: ObjectIdentifier
        let isActive: Bool
        let boundaries: [Date]
    }

    var body: some View {
        VStack(spacing: 0) {
            HistoryHeader(familyName: viewModel.family.name, onFamilyTap: onFamilyTap)
            switch viewModel.phase {
            case .loading:
                SkeletonList()
                    .transition(.opacity)
            case .failed:
                FullScreenError(
                    title: TodayText.errorTitle,
                    message: String(localized: "history_load_failed_message"),
                    retryTitle: TodayText.retry
                ) {
                    viewModel.retry()
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            case .loaded:
                if let content = viewModel.content {
                    HistoryLoaded(
                        content: content,
                        onPet: viewModel.selectPet,
                        onDay: viewModel.selectDay,
                        onMonth: viewModel.moveMonth,
                        onRefresh: { await viewModel.load() }
                    )
                    .transition(.opacity)
                }
            }
        }
        .animation(
            Motion.resolve(Motion.enter(ComponentMotion.contentFade), reduceMotion: reduceMotion),
            value: viewModel.phase
        )
        .background(AppColor.page.ignoresSafeArea())
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("HistoryScreen")
        .task(id: RunKey(
            viewModel: ObjectIdentifier(viewModel),
            isActive: scenePhase == .active,
            boundaries: viewModel.boundaries
        )) {
            await viewModel.run(isActive: scenePhase == .active)
        }
    }
}

private struct HistoryHeader: View {
    let familyName: String
    let onFamilyTap: () -> Void

    var body: some View {
        HStack(spacing: 0) {
            Button(action: onFamilyTap) {
                HStack(spacing: Space.s4) {
                    Text(familyName)
                        .appFont(AppFont.sheetTitle)
                    AppIcon.chevD.image(size: Size.iconButton)
                        .accessibilityHidden(true)
                }
                .foregroundStyle(AppColor.text)
                .frame(minHeight: Size.touch)
                .contentShape(Rectangle())
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityHint(Text("family_switch_open_hint"))
            .accessibilityIdentifier("HistoryFamilyName")
            Spacer(minLength: 0)
        }
        .padding(.horizontal, Space.screen)
        .frame(minHeight: Size.topBar)
    }
}

private struct HistoryLoaded: View {
    let content: HistoryContent
    let onPet: (String?) -> Void
    let onDay: (LocalDate) -> Void
    let onMonth: (Int) -> Void
    let onRefresh: @MainActor () async -> Bool

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                ChipFlow(spacing: Space.s8) {
                    ForEach(content.chips) { chip in
                        ChoiceChip(chip.name, petIcon: chip.icon, isSelected: chip.isSelected) {
                            onPet(chip.petId)
                        }
                    }
                }
                if let summary = content.summary {
                    HistorySummaryCard(summary: summary)
                        .padding(.top, Space.s10)
                }
                HistoryCalendar(content: content, onDay: onDay, onMonth: onMonth)
                    .padding(.top, Space.s10)
                if let list = content.list {
                    HistoryDayList(list: list)
                        .padding(.top, Space.s20)
                }
            }
            .padding(.horizontal, Space.screen)
            .padding(.bottom, Space.s24)
        }
        .mascotRefreshable(onRefresh)
    }
}

private struct HistorySummaryCard: View {
    let summary: HistoryContent.Summary

    var body: some View {
        HStack(spacing: Space.s14) {
            PetAvatar(icon: summary.icon)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                Text(summary.title)
                    .appFont(AppFont.sectionTitle)
                    .foregroundStyle(AppColor.text)
                Text(summary.detail)
                    .appFont(AppFont.sub13_5)
                    .foregroundStyle(AppColor.sub)
            }
            Spacer(minLength: 0)
        }
        .padding(Space.s16)
        .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("HistorySummary")
    }
}

private struct HistoryDayList: View {
    let list: HistoryContent.DayList

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(list.title)
                .appFont(AppFont.sectionTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
                .padding(.bottom, Space.s4)
            if list.rows.isEmpty {
                EmptyState(
                    mood: .sleep,
                    title: String(localized: "history_empty_title"),
                    message: String(localized: "history_empty_message")
                )
                .frame(maxWidth: .infinity)
                .padding(.top, Space.s16)
            }
            ForEach(list.rows) { row in
                VStack(spacing: 0) {
                    DoseRow(dose: row)
                    if row.id != list.rows.last?.id {
                        Rectangle()
                            .fill(AppColor.line)
                            .frame(height: Stroke.card)
                            .accessibilityHidden(true)
                    }
                }
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("HistoryDayList")
    }
}

#if DEBUG
    #Preview("화이트") {
        HistoryScreen(viewModel: .preview, onFamilyTap: {})
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        HistoryScreen(viewModel: .preview, onFamilyTap: {})
            .preferredColorScheme(.dark)
    }

    extension HistoryViewModel {
        /// 프리뷰: 시안 시각의 콩이네
        static var preview: HistoryViewModel {
            let clock = FixedClock(MockData.designTime)
            let family = Family(id: MockData.ID.family, name: "콩이네", leaderId: MockData.ID.taepung, members: [])
            return HistoryViewModel(
                family: family,
                repository: HistoryRepository(api: MockApiClient(clock: clock)),
                clock: clock
            )
        }
    }
#endif
