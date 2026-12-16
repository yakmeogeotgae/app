import SwiftUI
import YakCore
import YakDesign

/// D1-MedList. 화면이 보이면 불러오고, 앱이 앞으로 오면 다시 불러온다.
struct MedicationListScreen: View {
    @Bindable var viewModel: MedicationListViewModel
    let onFamilyTap: () -> Void
    @Environment(\.scenePhase) private var scenePhase
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        VStack(spacing: 0) {
            MedicationHeader(familyName: viewModel.familyName, onFamilyTap: onFamilyTap, onAdd: viewModel.add)
            switch viewModel.phase {
            case .loading:
                SkeletonList()
                    .transition(.opacity)
            case .failed:
                FullScreenError(
                    title: TodayText.errorTitle,
                    message: String(localized: "med_load_failed_message"),
                    retryTitle: TodayText.retry
                ) {
                    Task { await viewModel.retry() } // lint-ui: allow 버튼이 다시 불러온다
                }
            case .loaded:
                MedicationListContent(viewModel: viewModel)
                    .transition(.opacity)
            }
        }
        .animation(
            Motion.resolve(Motion.enter(ComponentMotion.contentFade), reduceMotion: reduceMotion),
            value: viewModel.phase
        )
        .background(AppColor.page.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("MedicationListScreen")
        .task(id: scenePhase == .active) {
            guard scenePhase == .active else { return }
            await viewModel.load()
        }
    }
}

/// 가족 이름과 `+`
private struct MedicationHeader: View {
    let familyName: String
    let onFamilyTap: () -> Void
    let onAdd: () -> Void

    var body: some View {
        HStack(spacing: Space.s8) {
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
            .accessibilityIdentifier("MedicationFamilyName")
            Spacer(minLength: 0)
            Button(action: onAdd) {
                AppIcon.plus.image()
                    .foregroundStyle(AppColor.accent)
                    .frame(width: Size.touch, height: Size.touch)
                    .background(AppColor.tint, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityLabel(Text("med_add_title"))
            .accessibilityIdentifier("MedicationAdd")
        }
        .padding(.horizontal, Space.screen)
        .frame(minHeight: Size.topBar)
    }
}

private struct MedicationListContent: View {
    @Bindable var viewModel: MedicationListViewModel

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                Text("med_list_message")
                    .appFont(AppFont.sub13_5)
                    .foregroundStyle(AppColor.sub)
                    .padding(.top, Space.s4)
                    .padding(.bottom, Space.s8)
                if viewModel.totalCount == 0 {
                    EmptyState(
                        title: String(localized: "med_empty_title"),
                        message: String(localized: "med_empty_message"),
                        actionTitle: String(localized: "med_empty_action"),
                        action: viewModel.add
                    )
                    .padding(.top, Space.s28)
                } else {
                    Segmented(
                        items: [
                            SegmentedItem(
                                id: MedicationSegment.active,
                                title: viewModel.activeSegmentTitle
                            ),
                            SegmentedItem(
                                id: MedicationSegment.all,
                                title: viewModel.allSegmentTitle
                            ),
                        ],
                        selection: $viewModel.segment
                    )
                    ForEach(viewModel.items) { item in
                        MedicationRow(item: item) { viewModel.open(item.id) }
                    }
                }
            }
            .padding(.horizontal, Space.screen)
            .padding(.bottom, Space.s24)
        }
        .scrollBounceBehavior(.basedOnSize)
    }
}

private struct MedicationRow: View {
    let item: MedicationItem
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(alignment: .leading, spacing: Space.s10) {
                HStack(spacing: Space.s12) {
                    Text(item.name)
                        .appFont(AppFont.listTitle)
                        .foregroundStyle(AppColor.text)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    StatusBadge(item.unit, kind: .neutral)
                    AppIcon.chevR.image(size: Size.iconButton)
                        .foregroundStyle(AppColor.hint)
                        .accessibilityHidden(true)
                }
                if item.lines.isEmpty {
                    line(text: String(localized: "med_not_prescribed")) {
                        AppIcon.pill.image(size: Size.iconButton)
                            .foregroundStyle(AppColor.hint)
                    }
                }
                ForEach(item.lines) { petLine in
                    line(text: petLine.text) {
                        if let icon = PetIcon(rawValue: petLine.petIcon) {
                            PetAvatar(icon: icon, size: Size.icon)
                        }
                    }
                }
            }
            .multilineTextAlignment(.leading)
            .padding(.vertical, Space.rowVertical)
            .overlay(alignment: .bottom) {
                Rectangle().fill(AppColor.line).frame(height: Stroke.card)
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityIdentifier("MedicationRow-\(item.id)")
    }

    private func line(text: String, @ViewBuilder icon: () -> some View) -> some View {
        HStack(spacing: Space.s10) {
            icon().accessibilityHidden(true)
            Text(text)
                .appFont(AppFont.sub13_5)
                .foregroundStyle(AppColor.sub)
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        MedicationListPreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        MedicationListPreview()
            .preferredColorScheme(.dark)
    }

    private struct MedicationListPreview: View {
        @State private var viewModel = MedicationListViewModel.preview

        var body: some View {
            MedicationListScreen(viewModel: viewModel, onFamilyTap: {})
        }
    }

    extension MedicationListViewModel {
        /// 프리뷰: 시안 시각의 콩이네
        static var preview: MedicationListViewModel {
            let clock = FixedClock(MockData.designTime)
            return MedicationListViewModel(
                familyId: MockData.ID.family,
                familyName: "콩이네",
                repository: MedicationRepository(api: MockApiClient(clock: clock)),
                clock: clock
            )
        }
    }
#endif
