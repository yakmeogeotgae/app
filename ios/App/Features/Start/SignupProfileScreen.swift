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

/// 회원 아이콘 8개, 4개씩 두 줄. 고른 아이콘은 accent 링(A2).
private struct ProfileIconGrid: View {
    let icons: [String]
    @Binding var selection: String?

    private let columns = Array(repeating: GridItem(.flexible(), spacing: 0), count: 4)

    var body: some View {
        LazyVGrid(columns: columns, spacing: Space.s8) {
            ForEach(icons, id: \.self) { code in
                if let icon = MemberIcon(rawValue: code) {
                    ProfileIconButton(icon: icon, isSelected: selection == code) {
                        selection = code
                    }
                }
            }
        }
    }
}

private struct ProfileIconButton: View {
    let icon: MemberIcon
    let isSelected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            MemberAvatar(icon: icon, size: StartLayout.profileIcon)
                .padding((StartLayout.profileIconRing - StartLayout.profileIcon) / 2)
                .overlay {
                    if isSelected {
                        Circle().strokeBorder(AppColor.accent, lineWidth: Stroke.avatarRing)
                    }
                }
                .contentShape(Circle())
        }
        .buttonStyle(PressScaleStyle())
        .sensoryFeedback(Haptic.selection.feedback, trigger: isSelected)
        .accessibilityLabel(Text(icon.accessibilityName))
        .accessibilityAddTraits(isSelected ? .isSelected : [])
        .accessibilityIdentifier("ProfileIcon-\(icon.rawValue)")
    }
}

private extension MemberIcon {
    /// 읽어 주는 아이콘 이름
    var accessibilityName: LocalizedStringKey {
        switch self {
        case .sun: "member_icon_sun"
        case .flower: "member_icon_flower"
        case .leaf: "member_icon_leaf"
        case .cloud: "member_icon_cloud"
        case .star: "member_icon_star"
        case .moon: "member_icon_moon"
        case .heart: "member_icon_heart"
        case .drop: "member_icon_drop"
        }
    }
}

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
            auth: AuthRepository(api: MockApiClient(socialAccountSignedUp: false), tokenStore: InMemoryTokenStore()),
            errorDelay: {},
            onSignedUp: { _ in }
        )
    }
}
