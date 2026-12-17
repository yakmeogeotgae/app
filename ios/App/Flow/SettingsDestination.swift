import SwiftUI
import UIKit
import YakCore

/// 설정 경로 하나의 화면. 가족 탭과 가족 시작의 스택이 함께 쓴다(#34).
struct SettingsDestination: View {
    let route: SettingsRoute
    let flow: AppFlow
    let dependencies: AppDependencies
    @Environment(\.openURL) private var openURL

    var body: some View {
        switch route {
        case .settings:
            SettingsScreen(viewModel: makeSettingsViewModel(), onBack: flow.popSettings)
        case let .myProfile(member):
            MyProfileScreen(
                viewModel: MyProfileViewModel(
                    member: member,
                    account: dependencies.account,
                    errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) },
                    onSaved: { [flow] _ in flow.finishMyProfile() }
                ),
                onBack: flow.popSettings
            )
        case let .nextLeader(draft):
            NextLeaderScreen(
                viewModel: NextLeaderViewModel(draft: draft, onContinue: { [flow] in flow.continueWithdraw($0) }),
                onBack: flow.popSettings
            )
        case let .withdraw(draft):
            WithdrawScreen(
                viewModel: makeWithdrawViewModel(draft),
                onBack: flow.popSettings,
                onCancel: flow.closeWithdraw
            )
        }
    }

    private func makeSettingsViewModel() -> SettingsViewModel {
        let viewModel = SettingsViewModel(
            account: dependencies.account,
            appVersion: Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "",
            links: dependencies.legalLinks,
            notificationSettingsURL: URL(string: UIApplication.openNotificationSettingsURLString),
            openURL: { [openURL] in openURL($0) },
            onEditProfile: { [flow] in flow.showMyProfile($0) },
            onWithdraw: { [flow] in flow.startWithdraw($0) },
            onSignedOut: { [flow] in flow.signOut(toast: nil) }
        )
        switch dependencies.launch.screen {
        case .myProfile: viewModel.launchAction = .editProfile
        case .nextLeader, .withdraw: viewModel.launchAction = .withdraw
        default: break
        }
        return viewModel
    }

    private func makeWithdrawViewModel(_ draft: WithdrawDraft) -> WithdrawViewModel {
        let viewModel = WithdrawViewModel(
            draft: draft,
            account: dependencies.account,
            apple: dependencies.apple,
            onWithdrawn: { [flow] showsToast in
                flow.signOut(toast: showsToast ? String(localized: "withdraw_done_toast") : nil)
            },
            onRestart: { [flow] in flow.restartWithdraw($0) }
        )
        if dependencies.launch.screen == .withdraw, dependencies.launch.fillsDesignSample {
            viewModel.confirmed = true
        }
        return viewModel
    }
}
