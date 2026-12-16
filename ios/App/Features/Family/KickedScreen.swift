import SwiftUI
import YakCore
import YakDesign

/// B6-Kicked. 내보내진 사람이 앱을 열면 보여 준다(NOTI-6). 전체 화면: 마스코트, 설명, 버튼 하나(10-exceptions 0절).
struct KickedScreen: View {
    @State private var viewModel: KickedViewModel
    @State private var dialog: AppDialogContent?

    init(viewModel: KickedViewModel) {
        _viewModel = State(initialValue: viewModel)
    }

    var body: some View {
        FamilyMessage(mood: .sad, title: "kicked_title") {
            if let notice = viewModel.notice {
                Text("kicked_message \(notice.familyName)")
            }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                AppButton(String(localized: "common_ok")) { viewModel.confirm() }
                    .disabled(viewModel.isWorking)
                    .accessibilityIdentifier("KickedConfirm")
            }
        }
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("KickedScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry) : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }
}

#if DEBUG
    #Preview("화이트") {
        KickedScreen(viewModel: .preview)
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        KickedScreen(viewModel: .preview)
            .preferredColorScheme(.dark)
    }

    extension KickedViewModel {
        static var preview: KickedViewModel {
            KickedViewModel(
                notices: [RemovalNotice(familyId: MockData.ID.family, familyName: "콩이네")],
                family: FamilyRepository(api: MockApiClient(), lastFamilyStore: InMemoryLastFamilyStore()),
                onFinished: { _ in }
            )
        }
    }
#endif
