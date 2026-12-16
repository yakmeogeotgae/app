import SwiftUI
import YakCore
import YakDesign

/// B4-FamilyName. 가족 이름을 정한다(FAM-10).
struct FamilyNameScreen: View {
    @State private var viewModel: FamilyNameViewModel
    @State private var dialog: AppDialogContent?
    let onBack: () -> Void

    init(viewModel: FamilyNameViewModel, onBack: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
    }

    var body: some View {
        VStack(spacing: 0) {
            // 만드는 중에는 뒤로 가지 않는다. 끝나면 반려동물 등록으로 간다(spec #18 "AI가 정한 것").
            AppTopBar(title: "", leading: .back, onLeading: {
                if !viewModel.isSubmitting {
                    onBack()
                }
            })
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    PageTitle(String(localized: "family_name_title"), message: String(localized: "family_name_message"))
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
                    .accessibilityIdentifier("FamilyNameField")
                    SuggestionChips(suggestions: viewModel.suggestions) {
                        viewModel.choose($0)
                    }
                    .padding(.top, Space.s12)
                }
                .padding(.horizontal, Space.screen)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "family_name_submit")) { viewModel.submit() }
                    .disabled(!viewModel.canSubmit)
                    .accessibilityIdentifier("FamilyNameSubmit")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("FamilyNameScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry) : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }
}

/// 추천 칩 (B4). 누르면 칸에 그 글자가 들어간다. 글자를 넣는 버튼이라 골라진 모양이 없다(시안 B4).
private struct SuggestionChips: View {
    let suggestions: [String]
    let onChoose: (String) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: Space.s8) {
                ForEach(suggestions, id: \.self) { suggestion in
                    ChoiceChip(suggestion, isSelected: false) { onChoose(suggestion) }
                }
            }
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        FamilyNameScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        FamilyNameScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.dark)
    }

    extension FamilyNameViewModel {
        static var preview: FamilyNameViewModel {
            FamilyNameViewModel(
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore()),
                errorDelay: {},
                onCreated: { _ in }
            )
        }
    }
#endif
