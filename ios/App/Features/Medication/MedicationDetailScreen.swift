import SwiftUI
import YakCore
import YakDesign

/// D2-MedDetail. 처방 줄은 D6, `다른 반려동물에게 걸기`는 D5를 연다.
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
                    MedicationDetailContent(detail: detail, viewModel: viewModel)
                        .padding(.horizontal, Space.screen)
                        .padding(.vertical, Space.s8)
                }
                .scrollBounceBehavior(.basedOnSize)
            } else {
                switch viewModel.phase {
                case .loading:
                    SkeletonList()
                case .failed:
                    FullScreenError(
                        title: TodayText.errorTitle,
                        message: String(localized: "med_load_failed_message"),
                        retryTitle: TodayText.retry
                    ) {
                        Task { await viewModel.retryLoad() } // lint-ui: allow 버튼이 다시 불러온다
                    }
                case .loaded:
                    Spacer(minLength: 0)
                }
            }
        }
        .background(AppColor.page.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("MedicationDetailScreen")
        .task(id: scenePhase == .active) {
            guard scenePhase == .active else { return }
            await list.run()
        }
        .onChange(of: viewModel.dialog) { _, new in
            dialog = new.map(content)
        }
        .appSheet(isPresented: Binding(
            get: { viewModel.restart != nil },
            set: { if !$0 { viewModel.restart = nil } }
        )) {
            if viewModel.restart != nil || viewModel.hadRestart {
                RestartSheet(viewModel: viewModel)
            }
        }
        .appDialog(item: $dialog)
    }

    private func content(_ kind: MedicationDetailViewModel.Dialog) -> AppDialogContent {
        switch kind {
        case let .alreadyActive(pet, medication, id):
            .alreadyActive(pet: pet, medication: medication, onClose: viewModel.closeDialog) {
                viewModel.showPrescription(id)
            }
        case .restartFailure:
            .saveFailure(onClose: viewModel.closeDialog, onRetry: viewModel.confirmRestart)
        case let .confirmDelete(name):
            AppDialogContent(
                title: MedicationText.deleteTitle(medication: name),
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
    let viewModel: MedicationDetailViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            MedicationCard(detail: detail, onEdit: viewModel.edit)
            if detail.isLocked {
                Text("med_locked_note")
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.hint)
                    .padding(.top, Space.s10)
            }
            if !detail.active.isEmpty {
                title("med_active_section")
                ForEach(detail.active) { item in
                    Button {
                        viewModel.prescriptionTapped(item.id)
                    } label: {
                        PrescriptionRow(item: item) {
                            AppIcon.chevR.image(size: Size.iconButton)
                                .foregroundStyle(AppColor.hint)
                                .accessibilityHidden(true)
                        }
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(PressScaleStyle())
                    .accessibilityIdentifier("PrescriptionRow")
                }
            }
            if !detail.ended.isEmpty {
                title("med_ended_section")
                ForEach(detail.ended) { item in
                    PrescriptionRow(item: item) {
                        AppButton(String(localized: "med_restart"), kind: .secondary, size: .small, width: .hug) {
                            viewModel.restartTapped(item.id)
                        }
                    }
                }
            }
            AppButton(String(localized: "med_prescribe_other"), kind: .tint, icon: .plus) {
                viewModel.prescribeTapped()
            }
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

/// 다시 먹이기 시트(RX-8)
private struct RestartSheet: View {
    let viewModel: MedicationDetailViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s12) {
            Text("med_restart")
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
            Text(viewModel.restart?.clearedEnd == true ? "rx_restart_message_cleared" : "rx_restart_message")
                .appFont(AppFont.dialogBody)
                .foregroundStyle(AppColor.sub)
            if viewModel.restart?.isPickingEnd == true {
                MonthCalendar(
                    selected: viewModel.restart?.endDate,
                    minimum: viewModel.today.adding(days: 1)
                ) { day in
                    viewModel.restart?.endDate = day
                    viewModel.restart?.isPickingEnd = false
                }
                AppButton(String(localized: "rx_end_none"), kind: .ghost) {
                    viewModel.restart?.endDate = nil
                    viewModel.restart?.isPickingEnd = false
                }
            } else {
                Button {
                    viewModel.restart?.isPickingEnd = true
                } label: {
                    HStack(spacing: Space.s8) {
                        Text("rx_end_label")
                        Spacer()
                        Text(
                            viewModel.restart?.endDate
                                .map(MedicationText.monthDay) ?? String(localized: "rx_end_none")
                        )
                        .foregroundStyle(AppColor.sub)
                        AppIcon.chevR.image(size: Size.iconButton)
                            .foregroundStyle(AppColor.hint)
                            .accessibilityHidden(true)
                    }
                    .appFont(AppFont.rowTitle)
                    .foregroundStyle(AppColor.text)
                    .frame(minHeight: Size.touch)
                    .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                AppButton(String(localized: "med_restart")) { viewModel.confirmRestart() }
                    .accessibilityIdentifier("PrescriptionRestartConfirm")
            }
        }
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
