import SwiftUI
import YakCore
import YakDesign

/// B2-JoinCode. 6칸에 코드를 넣으면 바로 확인한다(FAM-11). 오류와 잠금은 FAM-21이다.
struct JoinCodeScreen: View {
    @State private var viewModel: JoinCodeViewModel
    @State private var dialog: AppDialogContent?
    let onBack: () -> Void
    /// 참여 확인에서 거절돼 돌아왔을 때 가져올 거절
    let takeRejection: () -> JoinRejection?

    init(viewModel: JoinCodeViewModel, onBack: @escaping () -> Void, takeRejection: @escaping () -> JoinRejection?) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
        self.takeRejection = takeRejection
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(title: "", leading: .back, onLeading: onBack)
            ScrollView {
                VStack(alignment: .leading, spacing: 0) {
                    PageTitle(String(localized: "join_code_title"), message: String(localized: "join_code_message"))
                        .padding(.top, Space.s16)
                        .padding(.bottom, Space.s24)
                    CodeInput(
                        label: String(localized: "join_code_label"),
                        code: $viewModel.code,
                        // 잠금은 오류(miss)가 아니라 꺼진 칸으로 그린다(14-components 6절 잠김)
                        isError: viewModel.isError && !viewModel.isLocked,
                        // 다이얼로그가 떠 있는 동안에도 키보드를 내린다
                        isLocked: viewModel.isLocked || dialog != nil,
                        focusesOnAppear: true
                    ) { viewModel.submit($0) }
                        .accessibilityIdentifier("JoinCodeInput")
                    JoinCodeMessage(viewModel: viewModel)
                        .padding(.top, Space.s12)
                }
                .padding(.horizontal, Space.screen)
            }
        }
        .background(AppColor.page)
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("JoinCodeScreen")
        .onAppear {
            if let rejection = takeRejection() {
                viewModel.apply(rejection)
            }
        }
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry) : nil
        }
        .onChange(of: viewModel.alreadyJoined) { _, joined in
            dialog = joined.map(alreadyJoinedDialog)
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }

    /// `이미 참여한 가족이에요` (10-exceptions 2절)
    private func alreadyJoinedDialog(_ family: Family) -> AppDialogContent {
        AppDialogContent(
            title: String(localized: "join_already_title"),
            message: String(localized: "join_already_message \(family.name)"),
            actions: .single(AppDialogButton(String(localized: "common_ok"), kind: .primary) { [viewModel] in
                viewModel.confirmAlreadyJoined()
            })
        )
    }
}

/// 칸 아래 줄: 안내, 오류, 잠금 (10-exceptions 2절)
private struct JoinCodeMessage: View {
    let viewModel: JoinCodeViewModel

    var body: some View {
        Group {
            if viewModel.isLocked {
                VStack(alignment: .leading, spacing: Space.s4) {
                    ErrorLine(text: String(localized: "join_locked_title"))
                    // 잠김: 자물쇠 아이콘 + sub 글자(14-components 6절)
                    HStack(alignment: .firstTextBaseline, spacing: Space.s4) {
                        AppIcon.lock.image(size: ComponentSize.fieldErrorIcon)
                            .foregroundStyle(AppColor.sub)
                            .accessibilityHidden(true)
                        Text(viewModel.lockMessage)
                            .appFont(AppFont.sub13)
                            .foregroundStyle(AppColor.sub)
                            .monospacedDigit()
                    }
                }
            } else if let error = viewModel.errorMessage {
                ErrorLine(text: error)
            } else {
                Text("join_code_hint")
                    .appFont(AppFont.sub13)
                    .foregroundStyle(AppColor.hint)
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityIdentifier("JoinCodeMessage")
    }
}

/// 입력 오류 줄: 경고 아이콘 14 + 13 miss. `AppTextField`의 오류 줄과 같다(14-components 6절)
private struct ErrorLine: View {
    let text: String

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: Space.s4) {
            AppIcon.warn.image(size: ComponentSize.fieldErrorIcon)
                .foregroundStyle(AppColor.miss)
                .accessibilityHidden(true)
            Text(text)
                .appFont(AppFont.waitNote)
                .foregroundStyle(AppColor.miss)
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        JoinCodeScreen(viewModel: .preview, onBack: {}, takeRejection: { nil })
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        JoinCodeScreen(viewModel: .preview, onBack: {}, takeRejection: { nil })
            .preferredColorScheme(.dark)
    }

    extension JoinCodeViewModel {
        static var preview: JoinCodeViewModel {
            JoinCodeViewModel(
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore()),
                clock: SystemClock(),
                tick: { try await Task.sleep(for: .seconds(1)) },
                onFound: { _, _ in },
                onEnter: { _ in }
            )
        }
    }
#endif
