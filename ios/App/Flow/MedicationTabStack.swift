import SwiftUI
import YakCore
import YakDesign

/// 약 탭과 그 위에 쌓는 화면. 지금 가족이 바뀌면 뷰모델을 새로 만든다.
struct MedicationTabStack: View {
    @Bindable var viewModel: MedicationListViewModel
    let onFamilyTap: () -> Void
    @Environment(ToastCenter.self) private var toastCenter
    @State private var dialog: AppDialogContent?

    var body: some View {
        NavigationStack(path: $viewModel.path) {
            MedicationListScreen(viewModel: viewModel, onFamilyTap: onFamilyTap)
                .navigationDestination(for: MedicationRoute.self) { route in
                    switch route {
                    case .add:
                        AddMedicationScreen(viewModel: form(.add))
                    case let .edit(id):
                        if let snapshot = viewModel.snapshot, let medication = snapshot.medication(id) {
                            AddMedicationScreen(viewModel: form(.edit(
                                medication,
                                isLocked: snapshot.isPrescribed(id)
                            )))
                        }
                    case let .prescribe(id):
                        PrescriptionScreen(viewModel: PrescriptionFormViewModel(
                            mode: .add(medicationId: id), list: viewModel
                        ))
                    case let .editPrescription(id):
                        PrescriptionScreen(viewModel: PrescriptionFormViewModel(
                            mode: .edit(prescriptionId: id), list: viewModel
                        ))
                    case let .detail(id):
                        MedicationDetailScreen(
                            viewModel: MedicationDetailViewModel(medicationId: id, list: viewModel),
                            list: viewModel
                        )
                    }
                }
        }
        .onChange(of: viewModel.notice, initial: true) { _, notice in
            guard notice != nil, let notice = viewModel.consumeNotice() else { return }
            show(notice)
        }
        .appDialog(item: $dialog)
    }

    private func form(_ mode: AddMedicationViewModel.Mode) -> AddMedicationViewModel {
        AddMedicationViewModel(
            mode: mode,
            list: viewModel,
            errorDelay: { try await Task.sleep(for: StartTiming.errorDelay) }
        )
    }

    private func show(_ notice: MedicationNotice) {
        switch notice {
        case .saveFailed:
            toastCenter.show(AppToastItem(icon: .warn, message: String(localized: "save_failed_title")))
        case .forbidden:
            toastCenter.show(AppToastItem(icon: .warn, message: String(localized: "error_forbidden_toast")))
        case .notFound:
            toastCenter.show(AppToastItem(icon: .warn, message: String(localized: "med_deleted_toast")))
        case .prescriptionSaved:
            toastCenter.show(AppToastItem(icon: .check, message: String(localized: "rx_saved_toast")))
        case let .prescriptionEnded(pet, id):
            toastCenter.show(AppToastItem(
                icon: .check,
                message: String(localized: "rx_ended_toast \(pet)"),
                action: AppToastAction(title: TodayText.undo, isUndo: true) { [weak viewModel] in
                    // lint: task-ok 되돌리기는 화면을 떠나도 끝까지 보낸다
                    Task { await viewModel?.restart(id) }
                }
            ))
        case .prescriptionNotFound:
            toastCenter.show(AppToastItem(icon: .warn, message: String(localized: "rx_deleted_toast")))
        case .petNotFound:
            toastCenter.show(AppToastItem(icon: .warn, message: String(localized: "rx_pet_deleted_toast")))
        case .stale, .prescriptionStale:
            dialog = AppDialogContent(
                title: String(localized: "dose_stale_title"),
                message: String(localized: notice == .stale ? "dose_stale_message" : "rx_stale_message"),
                actions: .single(AppDialogButton(String(localized: "common_ok"), kind: .primary))
            )
        }
    }
}
