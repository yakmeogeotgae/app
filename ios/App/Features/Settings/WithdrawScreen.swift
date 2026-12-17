import SwiftUI
import YakCore
import YakDesign

/// G6-Withdraw. 세 가지를 확인하고 체크한 뒤 탈퇴한다(MEM-14, MEM-15, MEM-16).
struct WithdrawScreen: View {
    @State private var viewModel: WithdrawViewModel
    let onBack: () -> Void
    let onCancel: () -> Void
    @Environment(ToastCenter.self) private var toastCenter

    init(viewModel: WithdrawViewModel, onBack: @escaping () -> Void, onCancel: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
        self.onCancel = onCancel
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: "", leading: .back, onLeading: onBack)
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    PageTitle(String(localized: "withdraw_title"))
                        .padding(.top, Space.s16)
                    WithdrawNotice()
                        .padding(.top, Space.s16)
                    ConfirmCheck(isOn: $viewModel.confirmed)
                        .padding(.top, Space.s8)
                }
                .padding(.horizontal, Space.screen)
                .padding(.bottom, Space.s24)
            }
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "withdraw_button"), kind: .dangerSolid, action: viewModel.withdraw)
                    .disabled(!viewModel.canWithdraw)
                    .accessibilityIdentifier("WithdrawButton")
                AppButton(String(localized: "common_cancel"), kind: .ghost, action: onCancel)
                    .accessibilityIdentifier("WithdrawCancel")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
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
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("WithdrawScreen")
    }
}

/// soft 카드 안의 세 줄. 줄마다 miss 색 정보 아이콘(G6, 10-exceptions 1절 `탈퇴 확인`).
private struct WithdrawNotice: View {
    var body: some View {
        VStack(alignment: .leading, spacing: SettingsLayout.withdrawItemGap) {
            NoticeItem(text: Text("withdraw_item_delete"))
            NoticeItem(text: Text("withdraw_item_records"))
            NoticeItem(text: Text("withdraw_item_final"))
        }
        .padding(Space.s16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(AppColor.soft, in: RoundedRectangle(cornerRadius: Radius.card, style: .continuous))
    }
}

private struct NoticeItem: View {
    let text: Text

    var body: some View {
        HStack(alignment: .top, spacing: Space.s10) {
            // 아이콘을 첫 줄 높이의 가운데에 둔다(G6). 한 줄 높이는 같은 글자의 빈 줄로 잰다.
            ZStack {
                Text(verbatim: " ").appFont(AppFont.body).hidden()
                AppIcon.info.image(size: Size.iconButton)
                    .foregroundStyle(AppColor.miss)
            }
            .accessibilityHidden(true)
            text
                .appFont(AppFont.body)
                .foregroundStyle(AppColor.text)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .accessibilityElement(children: .combine)
    }
}

/// `위 내용을 확인했어요` 둥근 체크(G6).
private struct ConfirmCheck: View {
    @Binding var isOn: Bool

    var body: some View {
        Button {
            isOn.toggle()
        } label: {
            HStack(spacing: Space.s12) {
                RoundCheck(isOn: isOn, size: StartLayout.allAgreeCheck)
                Text("withdraw_check")
                    .appFont(AppFont.bodyStrong)
                    .foregroundStyle(AppColor.text)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .frame(minHeight: Size.touch)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .sensoryFeedback(Haptic.selection.feedback, trigger: isOn)
        .accessibilityAddTraits(isOn ? .isSelected : [])
        .accessibilityIdentifier("WithdrawConfirm")
    }
}

#if DEBUG
    #Preview("화이트") {
        WithdrawScreen(viewModel: .preview, onBack: {}, onCancel: {})
            .toastHost(ToastCenter())
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        WithdrawScreen(viewModel: .preview, onBack: {}, onCancel: {})
            .toastHost(ToastCenter())
            .preferredColorScheme(.dark)
    }

    extension WithdrawViewModel {
        static var preview: WithdrawViewModel {
            WithdrawViewModel(
                draft: WithdrawDraft(plan: WithdrawalPlan(choices: [])),
                account: .preview,
                apple: MockAppleAuthorizer(),
                onWithdrawn: { _ in },
                onRestart: { _ in }
            )
        }
    }
#endif
