import SwiftUI
import YakCore
import YakDesign

/// App-3-AddMedication. 고칠 때도 이 화면이다(spec #25 "AI가 정한 것").
struct AddMedicationScreen: View {
    @State private var viewModel: AddMedicationViewModel
    @State private var dialog: AppDialogContent?

    init(viewModel: AddMedicationViewModel) {
        _viewModel = State(initialValue: viewModel)
    }

    var body: some View {
        VStack(spacing: 0) {
            AppTopBar(
                title: String(localized: viewModel.isEditing ? "med_edit_title" : "med_add_title"),
                leading: .close,
                onLeading: viewModel.close
            )
            ScrollView {
                MedicationForm(viewModel: viewModel)
                    .padding(.horizontal, Space.screen)
                    .padding(.top, Space.s16)
                    .padding(.bottom, Space.s24)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .background(AppColor.page)
        .safeAreaInset(edge: .bottom, spacing: 0) {
            BottomCTA {
                if viewModel.isEditing {
                    AppButton(String(localized: "my_profile_save")) { viewModel.submit(opensDetail: false) }
                        .disabled(!viewModel.canSubmit)
                        .accessibilityIdentifier("MedicationSave")
                } else {
                    AppButton(String(localized: "med_add_prescribe")) { viewModel.submit(opensDetail: true) }
                        .disabled(!viewModel.canSubmit)
                        .accessibilityIdentifier("MedicationSavePrescribe")
                    AppButton(String(localized: "med_add_only"), kind: .ghost) { viewModel.submit(opensDetail: false) }
                        .disabled(!viewModel.canSubmit)
                        .accessibilityIdentifier("MedicationSaveOnly")
                }
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("AddMedicationScreen")
        .onChange(of: viewModel.showsSaveFailure) { _, shows in
            dialog = shows ? .saveFailure(onClose: viewModel.dismissSaveFailure, onRetry: viewModel.retry) : nil
        }
        .onDisappear { viewModel.cancel() }
        .appDialog(item: $dialog)
    }
}

private struct MedicationForm: View {
    @Bindable var viewModel: AddMedicationViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            AppTextField(
                label: String(localized: "med_name_label"),
                text: $viewModel.name,
                hint: viewModel.isLocked ? nil : String(localized: "med_name_hint"),
                error: viewModel.nameError,
                limit: MedicationRules.nameMaxLength,
                count: viewModel.nameCount,
                isLocked: viewModel.isLocked
            )
            .accessibilityIdentifier("MedicationNameField")
            .padding(.bottom, Space.s20)
            Text("med_unit_label")
                .appFont(AppFont.label)
                .foregroundStyle(AppColor.sub)
                .padding(.bottom, Space.s4)
            ChipFlow(spacing: Space.s10) {
                ForEach(DoseUnit.allCases, id: \.self) { unit in
                    ChoiceChip(MedicationText.unit(unit), isSelected: viewModel.unit == unit) {
                        viewModel.unit = unit
                    }
                }
            }
            .disabled(viewModel.isLocked)
            .padding(.bottom, Space.s6)
            Text("med_unit_hint")
                .appFont(AppFont.caption)
                .foregroundStyle(AppColor.hint)
                .padding(.bottom, Space.s16)
            AppTextField(
                label: String(localized: "med_memo_label"),
                text: $viewModel.memo,
                placeholder: String(localized: "med_memo_placeholder"),
                error: viewModel.memoError,
                limit: MedicationRules.memoMaxLength,
                count: viewModel.memoCount,
                isMultiline: true
            )
            .accessibilityIdentifier("MedicationMemoField")
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        AddMedicationScreen(viewModel: .preview)
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        AddMedicationScreen(viewModel: .preview)
            .preferredColorScheme(.dark)
    }

    private extension AddMedicationViewModel {
        static var preview: AddMedicationViewModel {
            AddMedicationViewModel(mode: .add, list: .preview, errorDelay: {})
        }
    }
#endif
