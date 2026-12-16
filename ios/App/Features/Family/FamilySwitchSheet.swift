import SwiftUI
import YakCore
import YakDesign

/// B7-FamilySwitch. 오늘 화면의 가족 이름을 누르면 열린다(FAM-3). 가족 목록, 새 가족, 코드로 참여가 있다.
struct FamilySwitchSheet: View {
    @State private var viewModel: FamilySwitchViewModel
    let onCreate: () -> Void
    let onJoin: () -> Void

    init(viewModel: FamilySwitchViewModel, onCreate: @escaping () -> Void, onJoin: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onCreate = onCreate
        self.onJoin = onJoin
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("family_switch_title")
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
                .accessibilityAddTraits(.isHeader)
                .padding(.bottom, Space.s12)
            LazyVStack(spacing: 0) {
                ForEach(viewModel.summaries) { summary in
                    let isCurrent = summary.id == viewModel.currentFamilyId
                    ListRow(
                        title: summary.family.name,
                        subtitle: viewModel.subtitle(for: summary),
                        showsChevron: false,
                        action: { viewModel.select(summary) },
                        leading: { FamilyIconTile(size: FamilyLayout.switchIcon, isAccent: isCurrent) },
                        trailing: {
                            if isCurrent {
                                AppIcon.check.image()
                                    .foregroundStyle(AppColor.accent)
                                    .accessibilityHidden(true)
                            }
                        }
                    )
                    .accessibilityAddTraits(isCurrent ? .isSelected : [])
                    .accessibilityIdentifier("FamilySwitchRow-\(summary.id)")
                }
            }
            Text("family_switch_note")
                .appFont(AppFont.sub13)
                .foregroundStyle(AppColor.hint)
                .padding(.top, Space.s16)
                .padding(.bottom, Space.s20)
            HStack(spacing: Space.s10) {
                AppButton(
                    String(localized: "family_switch_create"),
                    kind: .secondary,
                    size: .small,
                    icon: .plus,
                    action: onCreate
                )
                .accessibilityIdentifier("FamilySwitchCreate")
                AppButton(
                    String(localized: "family_switch_join"),
                    kind: .secondary,
                    size: .small,
                    icon: .users,
                    action: onJoin
                )
                .accessibilityIdentifier("FamilySwitchJoin")
            }
        }
        .task { await viewModel.load() }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("FamilySwitchSheet")
    }
}

#if DEBUG
    #Preview("화이트") {
        Color.clear
            .appSheet(isPresented: .constant(true)) {
                FamilySwitchSheet(viewModel: .preview, onCreate: {}, onJoin: {})
            }
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        Color.clear
            .appSheet(isPresented: .constant(true)) {
                FamilySwitchSheet(viewModel: .preview, onCreate: {}, onJoin: {})
            }
            .preferredColorScheme(.dark)
    }

    extension FamilySwitchViewModel {
        static var preview: FamilySwitchViewModel {
            FamilySwitchViewModel(
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore()),
                currentFamilyId: MockData.ID.family,
                onSelect: { _ in }
            )
        }
    }
#endif
