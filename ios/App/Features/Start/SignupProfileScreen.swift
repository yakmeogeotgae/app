import SwiftUI
import YakCore
import YakDesign

/// A2-SignupProfile. 아이콘 8개 중 하나를 고르고 닉네임을 정한다(MEM-7, MEM-8, MEM-11).
struct SignupProfileScreen: View {
    @State private var viewModel: SignupProfileViewModel
    @State private var dialog: AppDialogContent?
    @Environment(\.dismiss) private var dismiss

    init(viewModel: SignupProfileViewModel) {
        _viewModel = State(initialValue: viewModel)
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: "", leading: .back, onLeading: { dismiss() })
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    PageTitle(String(localized: "signup_title"), message: String(localized: "signup_message"))
                        .padding(.top, Space.s16)
                    ProfileIconGrid(icons: viewModel.icons, selection: $viewModel.selectedIcon)
                        .padding(.top, Space.s20)
                        .padding(.bottom, Space.s16)
                    AppTextField(
                        label: String(localized: "signup_nickname_label"),
                        text: $viewModel.nickname,
                        hint: String(localized: "signup_nickname_hint"),
                        error: viewModel.errorMessage,
                        limit: viewModel.maxLength,
                        count: viewModel.count
                    )
                    .accessibilityIdentifier("SignupNickname")
                }
                .padding(.horizontal, Space.screen)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "signup_start")) { viewModel.submit() }
                    .disabled(!viewModel.canSubmit)
                    .accessibilityIdentifier("SignupStart")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("SignupProfileScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? saveFailureDialog : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }

    private var saveFailureDialog: AppDialogContent {
        AppDialogContent(
            title: String(localized: "save_failed_title"),
            message: String(localized: "save_failed_message"),
            actions: .pair(
                cancel: AppDialogButton(String(localized: "common_close"), kind: .secondary) { [viewModel] in
                    viewModel.dismissSaveFailure()
                },
                confirm: AppDialogButton(String(localized: "common_retry"), kind: .dark) { [viewModel] in
                    viewModel.retry()
                }
            )
        )
    }
}

#if DEBUG
    #Preview("화이트") {
        SignupProfileScreen(viewModel: .preview)
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        SignupProfileScreen(viewModel: .preview)
            .preferredColorScheme(.dark)
    }

    extension SignupProfileViewModel {
        static var preview: SignupProfileViewModel {
            SignupProfileViewModel(
                draft: SignupDraft(provider: .kakao, providerToken: "preview"),
                auth: AuthRepository(
                    api: MockApiClient(socialAccountSignedUp: false),
                    tokenStore: InMemoryTokenStore()
                ),
                errorDelay: {},
                onSignedUp: { _ in }
            )
        }
    }
#endif
