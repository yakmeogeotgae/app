import SwiftUI
import YakCore
import YakDesign

/// D2-MedDetail. 처방을 걸고 고치는 화면은 #26이 잇는다(spec #25 "AI가 정한 것").
struct MedicationDetailScreen: View {
    @State private var viewModel: MedicationDetailViewModel
    let list: MedicationListViewModel
    @State private var dialog: AppDialogContent?
    @Environment(\.scenePhase) private var scenePhase

    init(viewModel: MedicationDetailViewModel, list: MedicationListViewModel) {
        _viewModel = State(initialValue: viewModel)
        self.list = list
    }

    var body: some View {
        let detail = viewModel.detail
        VStack(spacing: 0) {
            AppTopBar(
                title: detail?.name ?? "",
                onLeading: viewModel.back,
                actionTitle: detail?.canDelete == true ? String(localized: "med_delete") : nil,
                actionStyle: .sub,
                onAction: viewModel.deleteTapped
            )
            if let detail {
                ScrollView {
                    MedicationDetailContent(detail: detail, onEdit: viewModel.edit)
                        .padding(.horizontal, Space.screen)
                        .padding(.vertical, Space.s8)
                }
                .scrollBounceBehavior(.basedOnSize)
            } else {
                Spacer(minLength: 0)
            }
        }
        .background(AppColor.page.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("MedicationDetailScreen")
        .task(id: scenePhase == .active) {
            guard scenePhase == .active else { return }
            await list.load()
        }
        .onChange(of: viewModel.dialog) { _, new in
            dialog = new.map(content)
        }
        .appDialog(item: $dialog)
    }

    private func content(_ kind: MedicationDetailViewModel.Dialog) -> AppDialogContent {
        switch kind {
        case let .confirmDelete(name):
            AppDialogContent(
                title: String(localized: "med_delete_confirm_title \(Josa.attach(name, .eulReul))"),
                message: String(localized: "med_delete_confirm_message"),
                actions: .pair(
                    cancel: AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
                        viewModel.closeDialog()
                    },
                    confirm: AppDialogButton(String(localized: "med_delete"), kind: .dangerSolid) {
                        viewModel.confirmDelete()
                    }
                )
            )
        case .cannotDelete:
            AppDialogContent(
                title: String(localized: "med_cannot_delete_title"),
                message: String(localized: "med_cannot_delete_message"),
                actions: .single(AppDialogButton(String(localized: "common_ok"), kind: .primary) {
                    viewModel.closeDialog()
                })
            )
        case .saveFailure:
            .saveFailure(onClose: viewModel.closeDialog, onRetry: viewModel.confirmDelete)
        }
    }
}

private struct MedicationDetailContent: View {
    let detail: MedicationDetail
    let onEdit: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            MedicationCard(detail: detail, onEdit: onEdit)
            if detail.isLocked {
                Text("med_locked_note")
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.hint)
                    .padding(.top, Space.s10)
            }
            if !detail.active.isEmpty {
                title("med_active_section")
                ForEach(detail.active) { item in
                    PrescriptionRow(item: item) {
                        AppIcon.chevR.image(size: Size.iconButton)
                            .foregroundStyle(AppColor.hint)
                            .accessibilityHidden(true)
                    }
                }
            }
            if !detail.ended.isEmpty {
                title("med_ended_section")
                ForEach(detail.ended) { item in
                    PrescriptionRow(item: item) {
                        // 다시 먹이기는 #26이 잇는다
                        AppButton(String(localized: "med_restart"), kind: .secondary, size: .small, width: .hug) {}
                    }
                }
            }
            // 처방 화면은 #26이 잇는다
            AppButton(String(localized: "med_prescribe_other"), kind: .tint, icon: .plus) {}
                .padding(.top, Space.s16)
                .accessibilityIdentifier("MedicationPrescribe")
        }
    }

    private func title(_ key: LocalizedStringKey) -> some View {
        Text(key)
            .appFont(AppFont.sectionTitle)
            .foregroundStyle(AppColor.text)
            .padding(.top, Space.s20)
            .accessibilityAddTraits(.isHeader)
    }
}

/// 이름, 단위, 메모 카드
private struct MedicationCard: View {
    let detail: MedicationDetail
    let onEdit: () -> Void

    var body: some View {
        AppCard {
            VStack(spacing: 0) {
                row("med_detail_name", value: detail.name)
                divider
                row("med_unit_label", value: detail.unit)
                divider
                HStack(spacing: Space.s12) {
                    VStack(alignment: .leading, spacing: Space.s4) {
                        Text("med_detail_memo")
                            .appFont(AppFont.rowTitle)
                            .foregroundStyle(AppColor.text)
                        if let memo = detail.memo {
                            Text(memo)
                                .appFont(AppFont.sub14)
                                .foregroundStyle(AppColor.sub)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    Button(action: onEdit) {
                        Text("med_edit")
                            .appFont(AppFont.buttonSmall)
                            .foregroundStyle(AppColor.accent)
                            .frame(minWidth: Size.touch, minHeight: Size.touch, alignment: .trailing)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(PressScaleStyle())
                    .accessibilityIdentifier("MedicationEdit")
                }
                .padding(.vertical, Space.s10)
            }
        }
    }

    private var divider: some View {
        Rectangle().fill(AppColor.line).frame(height: Stroke.card)
    }

    private func row(_ label: LocalizedStringKey, value: String) -> some View {
        HStack(spacing: Space.s8) {
            Text(label)
            Spacer(minLength: Space.s8)
            Text(value)
                .multilineTextAlignment(.trailing)
            if detail.isLocked {
                AppIcon.lock.image(size: Size.iconButton)
                    .foregroundStyle(AppColor.hint)
                    .accessibilityLabel(Text("med_locked"))
            }
        }
        .appFont(AppFont.rowTitle)
        .foregroundStyle(AppColor.text)
        .padding(.vertical, Space.s14)
        .accessibilityElement(children: .combine)
    }
}

private struct PrescriptionRow<Trailing: View>: View {
    let item: MedicationPrescriptionItem
    @ViewBuilder let trailing: Trailing

    var body: some View {
        HStack(spacing: Space.s12) {
            if let icon = PetIcon(rawValue: item.petIcon) {
                PetAvatar(icon: icon, size: Size.petAvatarRow)
                    .accessibilityHidden(true)
            }
            VStack(alignment: .leading, spacing: ComponentSize.hairlineGap) {
                Text(item.petName)
                    .appFont(AppFont.rowTitle)
                    .foregroundStyle(AppColor.text)
                Text(item.schedule)
                Text(item.period)
            }
            .appFont(AppFont.sub13_5)
            .foregroundStyle(AppColor.sub)
            .frame(maxWidth: .infinity, alignment: .leading)
            trailing
        }
        .padding(.vertical, Space.rowVertical)
        .overlay(alignment: .bottom) {
            Rectangle().fill(AppColor.line).frame(height: Stroke.card)
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        MedicationDetailPreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        MedicationDetailPreview()
            .preferredColorScheme(.dark)
    }

    private struct MedicationDetailPreview: View {
        @State private var list = MedicationListViewModel.preview

        var body: some View {
            MedicationDetailScreen(
                viewModel: MedicationDetailViewModel(medicationId: MockData.ID.heart, list: list),
                list: list
            )
        }
    }
#endif
