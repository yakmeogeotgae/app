import SwiftUI
import YakCore
import YakDesign

/// 가족 이름 바꾸기(FAM-10). B4-FamilyName의 배치에서 추천 칩을 뺀다(spec #65).
struct FamilyRenameScreen: View {
    @State private var viewModel: FamilyRenameViewModel
    @State private var dialog: AppDialogContent?
    let onBack: () -> Void

    init(viewModel: FamilyRenameViewModel, onBack: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: "", leading: .back, onLeading: onBack)
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    PageTitle(String(localized: "family_tab_rename"), message: String(localized: "family_name_message"))
                        .padding(.top, Space.s16)
                        .padding(.bottom, Space.s24)
                    AppTextField(
                        label: String(localized: "family_name_label"),
                        text: Binding(get: { viewModel.name.text }, set: { viewModel.name.text = $0 }),
                        hint: String(localized: "name_hint"),
                        error: viewModel.name.errorMessage,
                        limit: viewModel.name.maxLength,
                        count: viewModel.name.count
                    )
                    .accessibilityIdentifier("FamilyRenameField")
                }
                .padding(.horizontal, Space.screen)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "my_profile_save")) { viewModel.submit() }
                    .disabled(!viewModel.canSubmit)
                    .accessibilityIdentifier("FamilyRenameSubmit")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("FamilyRenameScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry) : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }
}

#if DEBUG
    #Preview("화이트") {
        FamilyRenameScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        FamilyRenameScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.dark)
    }

    extension FamilyRenameViewModel {
        static var preview: FamilyRenameViewModel {
            FamilyRenameViewModel(
                familyId: MockData.ID.family,
                familyName: "콩이네",
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore()),
                errorDelay: {},
                onRenamed: { _ in },
                onForbidden: {},
                onNotFound: {}
            )
        }
    }
#endif
