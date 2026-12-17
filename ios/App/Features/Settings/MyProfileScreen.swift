import SwiftUI
import YakCore
import YakDesign

/// G4-MyProfile. 큰 아바타, 아이콘 8개, 닉네임 칸. 오른쪽 위 `저장`(MEM-10, MEM-11).
struct MyProfileScreen: View {
    @State private var viewModel: MyProfileViewModel
    @State private var dialog: AppDialogContent?
    let onBack: () -> Void

    init(viewModel: MyProfileViewModel, onBack: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(
                title: String(localized: "my_profile_title"),
                leading: .back,
                onLeading: onBack,
                actionTitle: String(localized: "my_profile_save"),
                actionStyle: viewModel.canSave ? .accent : .sub,
                isActionEnabled: viewModel.canSave,
                onAction: viewModel.save
            )
            .accessibilityIdentifier("MyProfileTopBar")
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    MemberAvatar(
                        icon: MemberIcon(rawValue: viewModel.selectedIcon),
                        size: SettingsLayout.profileAvatar
                    )
                    .frame(maxWidth: .infinity)
                    .padding(.top, Space.s16)
                    .accessibilityHidden(true)
                    FieldLabel(String(localized: "my_profile_icon_label"))
                        .padding(.top, Space.s24)
                    ProfileIconGrid(icons: viewModel.icons, selection: iconSelection)
                        .padding(.top, Space.s8)
                        .padding(.bottom, Space.s8)
                    AppTextField(
                        label: String(localized: "my_profile_nickname_label"),
                        text: $viewModel.nickname,
                        hint: String(localized: "my_profile_nickname_hint"),
                        error: viewModel.errorMessage,
                        limit: viewModel.maxLength,
                        count: viewModel.count
                    )
                    .accessibilityIdentifier("MyProfileNickname")
                }
                .padding(.horizontal, Space.screen)
                .padding(.bottom, Space.s24)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .background(AppColor.page)
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("MyProfileScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows
                ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry)
                : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }

    /// 그리드는 고르지 않은 상태를 받지만 내 프로필은 늘 하나를 골라 둔다.
    private var iconSelection: Binding<String?> {
        Binding(
            get: { viewModel.selectedIcon },
            set: { icon in
                if let icon {
                    viewModel.selectedIcon = icon
                }
            }
        )
    }
}

/// 칸 위의 작은 제목 (G4 `아이콘`). 입력 칸 라벨과 같은 글자다.
private struct FieldLabel: View {
    let text: String

    init(_ text: String) {
        self.text = text
    }

    var body: some View {
        Text(text)
            .appFont(AppFont.label)
            .foregroundStyle(AppColor.sub)
            .accessibilityAddTraits(.isHeader)
    }
}

#if DEBUG
    #Preview("화이트") {
        MyProfileScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        MyProfileScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.dark)
    }

    extension MyProfileViewModel {
        static var preview: MyProfileViewModel {
            MyProfileViewModel(
                member: Member(id: MockData.ID.taepung, nickname: "태풍", icon: "cloud"),
                account: .preview,
                errorDelay: {},
                onSaved: { _ in }
            )
        }
    }
#endif
