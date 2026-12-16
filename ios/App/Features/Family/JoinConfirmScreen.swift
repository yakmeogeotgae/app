import SwiftUI
import YakCore
import YakDesign

/// B5-JoinConfirm. 가족 이름을 보여 주고 확인받는다(FAM-13). 참여하면 지난 기록도 본다(FAM-18).
struct JoinConfirmScreen: View {
    @State private var viewModel: JoinConfirmViewModel
    @State private var dialog: AppDialogContent?
    let onBack: () -> Void

    init(viewModel: JoinConfirmViewModel, onBack: @escaping () -> Void) {
        _viewModel = State(initialValue: viewModel)
        self.onBack = onBack
    }

    var body: some View {
        VStack(spacing: 0) {
            // 참여하는 중에는 뒤로 가지 않는다. 끝나면 그 결과로 간다(spec #18 "AI가 정한 것").
            AppTopBar(title: "", leading: .back, onLeading: {
                if !viewModel.isJoining {
                    onBack()
                }
            })
            ScrollView {
                VStack(alignment: .leading, spacing: Space.s12) {
                    PageTitle(String(localized: "join_confirm_title"))
                        .padding(.top, Space.s16)
                        .padding(.bottom, Space.s12)
                    AppCard {
                        HStack(spacing: Space.s16) {
                            FamilyIconTile(size: FamilyLayout.familyIcon, isAccent: true)
                            VStack(alignment: .leading, spacing: Space.s4) {
                                Text(viewModel.check.familyName)
                                    .appFont(AppFont.errorTitle)
                                    .foregroundStyle(AppColor.text)
                                Text("join_confirm_code \(viewModel.code)")
                                    .appFont(AppFont.sub14)
                                    .foregroundStyle(AppColor.sub)
                            }
                        }
                    }
                    .accessibilityElement(children: .combine)
                    InfoBanner(String(localized: "join_confirm_info"), kind: .neutral, icon: .info)
                }
                .padding(.horizontal, Space.screen)
            }
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "join_confirm_submit")) { viewModel.join() }
                    .disabled(!viewModel.canJoin)
                    .accessibilityIdentifier("JoinConfirmSubmit")
                AppButton(String(localized: "join_confirm_other"), kind: .ghost, action: onBack)
                    .disabled(viewModel.isJoining)
                    .accessibilityIdentifier("JoinConfirmOther")
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("JoinConfirmScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry) : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }
}

#if DEBUG
    #Preview("화이트") {
        JoinConfirmScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        JoinConfirmScreen(viewModel: .preview, onBack: {})
            .preferredColorScheme(.dark)
    }

    extension JoinConfirmViewModel {
        static var preview: JoinConfirmViewModel {
            JoinConfirmViewModel(
                check: InviteCheck(familyId: MockData.ID.parents, familyName: "콩이네", joined: false),
                code: MockData.Code.parents,
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore()),
                onJoined: { _ in },
                onRejected: { _ in }
            )
        }
    }
#endif
