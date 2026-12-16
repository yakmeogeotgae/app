import SwiftUI
import YakCore
import YakDesign

/// G1-Settings. 앱 안의 알림 설정은 없고 휴대폰 설정을 연다(04 1절).
struct SettingsScreen: View {
    @State private var viewModel: SettingsViewModel
    @State private var dialog: AppDialogContent?
    let onBack: () -> Void
    @Environment(ToastCenter.self) private var toastCenter

    init(viewModel: SettingsViewModel, onBack: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: String(localized: "settings_title"), leading: .back, onLeading: onBack)
            switch viewModel.loadState {
            case .loading:
                Spacer()
            case .failed:
                FullScreenError(
                    title: String(localized: "load_failed_title"),
                    message: String(localized: "load_failed_message"),
                    retryTitle: String(localized: "common_retry"),
                    onRetry: viewModel.retryLoad
                )
            case .loaded:
                SettingsContent(viewModel: viewModel)
            }
        }
        .background(AppColor.page)
        .toolbar(.hidden, for: .navigationBar)
        // 내 프로필에서 돌아오면 `.task`가 다시 돌아 새 값을 보인다(AC-11).
        .task { await viewModel.load() }
        .onDisappear { viewModel.cancel() }
        .onChange(of: viewModel.showsLogoutDialog) { _, shows in
            dialog = shows ? logoutDialog : nil
        }
        .onChange(of: viewModel.toast, initial: true) { _, toast in
            guard toast != nil, let toast = viewModel.consumeToast() else { return }
            toastCenter.show(AppToastItem(
                icon: .cloudOff,
                message: toast.message,
                action: AppToastAction(title: String(localized: "common_retry")) { [viewModel] in
                    viewModel.retryLastAction()
                }
            ))
        }
        .appDialog(item: $dialog)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("SettingsScreen")
    }

    /// `로그아웃할까요?` (10-exceptions 1절)
    private var logoutDialog: AppDialogContent {
        AppDialogContent(
            title: String(localized: "logout_dialog_title"),
            message: String(localized: "logout_dialog_message"),
            actions: .pair(
                cancel: AppDialogButton(String(localized: "common_cancel"), kind: .secondary) { [viewModel] in
                    viewModel.dismissLogout()
                },
                confirm: AppDialogButton(String(localized: "logout_dialog_confirm"), kind: .dark) { [viewModel] in
                    viewModel.confirmLogout()
                }
            )
        )
    }
}

private struct SettingsContent: View {
    let viewModel: SettingsViewModel

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 0) {
                if let member = viewModel.member {
                    ProfileCard(member: member, action: viewModel.editProfile)
                        .padding(.top, Space.s4)
                }
                SettingsSection(String(localized: "settings_section_notification")) {
                    ListRow(
                        title: String(localized: "settings_notification_title"),
                        subtitle: String(localized: "settings_notification_subtitle"),
                        showsChevron: false,
                        showsDivider: false,
                        action: viewModel.openNotificationSettings,
                        leading: { RowIcon(icon: .bell, color: AppColor.sub) },
                        trailing: {
                            Text("settings_notification_open")
                                .appFont(AppFont.bodyStrong)
                                .foregroundStyle(AppColor.accent)
                        }
                    )
                    .accessibilityIdentifier("SettingsNotificationRow")
                }
                SettingsSection(String(localized: "settings_section_app")) {
                    ListRow(
                        title: String(localized: "settings_terms"),
                        action: viewModel.openTerms,
                        leading: { RowIcon(icon: .info, color: AppColor.sub) }
                    )
                    ListRow(
                        title: String(localized: "settings_privacy"),
                        action: viewModel.openPrivacy,
                        leading: { RowIcon(icon: .lock, color: AppColor.sub) }
                    )
                    VersionRow(version: viewModel.appVersion)
                }
                SettingsSection(String(localized: "settings_section_account")) {
                    ListRow(
                        title: String(localized: "settings_logout"),
                        subtitle: viewModel.providerText,
                        action: viewModel.requestLogout,
                        leading: { RowIcon(icon: .logout, color: AppColor.sub) }
                    )
                    .accessibilityIdentifier("SettingsLogoutRow")
                    ListRow(
                        title: String(localized: "settings_withdraw"),
                        titleColor: AppColor.sub,
                        showsDivider: false,
                        action: viewModel.startWithdraw,
                        leading: { RowIcon(icon: .door, color: AppColor.sub) }
                    )
                    .disabled(viewModel.isPreparingWithdraw)
                    .accessibilityIdentifier("SettingsWithdrawRow")
                }
            }
            .padding(.horizontal, Space.screen)
            .padding(.bottom, Space.s24)
        }
    }
}

/// 내 아이콘, 닉네임, `내 프로필 · 닉네임과 아이콘 바꾸기` (G1).
private struct ProfileCard: View {
    let member: Member
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: Space.s12) {
                MemberAvatar(
                    icon: member.icon.flatMap(MemberIcon.init(rawValue:)),
                    size: SettingsLayout.profileCardAvatar
                )
                .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                    Text(member.nickname ?? "")
                        .appFont(AppFont.listTitle)
                        .foregroundStyle(AppColor.text)
                    Text("settings_profile_subtitle")
                        .appFont(AppFont.sub14)
                        .foregroundStyle(AppColor.sub)
                }
                .multilineTextAlignment(.leading)
                Spacer(minLength: 0)
                AppIcon.chevR.image(size: Size.iconButton)
                    .foregroundStyle(AppColor.hint)
                    .accessibilityHidden(true)
            }
            .padding(Space.s16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityIdentifier("SettingsProfileCard")
    }
}

/// 섹션 제목과 줄들 (G1 `알림`, `약먹었개`, `계정`).
private struct SettingsSection<Rows: View>: View {
    let title: String
    @ViewBuilder let rows: Rows

    init(_ title: String, @ViewBuilder rows: () -> Rows) {
        self.title = title
        self.rows = rows()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            SectionTitle(title)
                .padding(.top, SettingsLayout.sectionTop)
                .padding(.bottom, Space.s4)
            rows
        }
    }
}

/// `앱 버전` 줄. 누르지 않는다.
private struct VersionRow: View {
    let version: String

    var body: some View {
        HStack(spacing: Space.s12) {
            RowIcon(icon: .phone, color: AppColor.sub)
            Text("settings_version")
                .appFont(AppFont.rowTitle)
                .foregroundStyle(AppColor.text)
            Spacer(minLength: Space.s8)
            Text(verbatim: version)
                .appFont(AppFont.bodyStrong)
                .foregroundStyle(AppColor.sub)
        }
        .padding(.vertical, Space.rowVertical)
        .frame(minHeight: Size.touch)
        .accessibilityElement(children: .combine)
    }
}

#if DEBUG
    #Preview("화이트") {
        SettingsScreen(viewModel: .preview, onBack: {})
            .toastHost(ToastCenter())
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        SettingsScreen(viewModel: .preview, onBack: {})
            .toastHost(ToastCenter())
            .preferredColorScheme(.dark)
    }

    extension SettingsViewModel {
        static var preview: SettingsViewModel {
            SettingsViewModel(
                account: .preview,
                appVersion: "1.0.0",
                links: LegalLinks(terms: nil, privacy: nil),
                notificationSettingsURL: nil,
                openURL: { _ in },
                onEditProfile: { _ in },
                onWithdraw: { _ in },
                onSignedOut: {}
            )
        }
    }

    extension AccountRepository {
        static var preview: AccountRepository {
            AccountRepository(
                api: MockApiClient(),
                tokenStore: InMemoryTokenStore(),
                lastFamilyStore: InMemoryLastFamilyStore(),
                providerStore: InMemoryLoginProviderStore(provider: .kakao)
            )
        }
    }
#endif
