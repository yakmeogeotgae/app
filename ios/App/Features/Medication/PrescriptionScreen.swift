import SwiftUI
import YakCore
import YakDesign

/// D5-Prescribe, D5-PrescribeToday, D6-RxEdit.
struct PrescriptionScreen: View {
    @State private var viewModel: PrescriptionFormViewModel
    @State private var dialog: AppDialogContent?
    /// 닫는 동안에도 내용을 남긴다
    @State private var shownSheet: PrescriptionFormViewModel.Sheet?

    init(viewModel: PrescriptionFormViewModel) {
        _viewModel = State(initialValue: viewModel)
    }

    var body: some View {
        VStack(spacing: 0) {
            topBar
            ScrollView {
                PrescriptionFormContent(viewModel: viewModel)
                    .padding(.horizontal, Space.screen)
                    .padding(.top, Space.s16)
                    .padding(.bottom, Space.s24)
            }
        }
        .background(AppColor.page.ignoresSafeArea())
        .safeAreaInset(edge: .bottom, spacing: 0) {
            if !viewModel.isEditing {
                BottomCTA {
                    AppButton(submitTitle) { viewModel.submit() }
                        .disabled(!viewModel.canSubmit)
                        .accessibilityIdentifier("PrescriptionSubmit")
                }
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("PrescriptionScreen")
        .appSheet(isPresented: Binding(
            get: { viewModel.sheet != nil },
            set: { if !$0 { viewModel.sheet = nil } }
        )) {
            if let sheet = viewModel.sheet ?? shownSheet {
                PrescriptionSheet(sheet: sheet, viewModel: viewModel)
            }
        }
        .onChange(of: viewModel.sheet) { _, new in
            shownSheet = new ?? shownSheet
        }
        .onChange(of: viewModel.dialog) { _, new in
            dialog = new.map(content)
        }
        .appDialog(item: $dialog)
    }

    private var submitTitle: String {
        guard let pet = viewModel.selectedPet else { return String(localized: "rx_submit_none") }
        return String(localized: "rx_submit \(pet.name)")
    }

    private var topBar: some View {
        AppTopBar(
            title: viewModel.isEditing
                ? "\(viewModel.petName) · \(viewModel.medicationName)"
                : String(localized: "rx_add_title \(viewModel.medicationName)"),
            leading: viewModel.isEditing ? .back : .close,
            onLeading: viewModel.close,
            actionTitle: viewModel.isEditing ? String(localized: "my_profile_save") : nil,
            onAction: viewModel.submit
        )
    }

    private func content(_ kind: PrescriptionFormViewModel.Dialog) -> AppDialogContent {
        switch kind {
        case let .alreadyActive(pet, medication, id):
            .alreadyActive(pet: pet, medication: medication, onClose: viewModel.closeDialog) {
                viewModel.showPrescription(id)
            }
        case let .confirmEnd(pet, medication):
            AppDialogContent(
                title: String(localized: "rx_end_title \(pet) \(Josa.attach(medication, .eulReul))"),
                message: String(localized: "rx_end_message"),
                actions: .pair(
                    cancel: AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
                        viewModel.closeDialog()
                    },
                    confirm: AppDialogButton(String(localized: "rx_end_confirm"), kind: .dangerSolid) {
                        viewModel.confirmEnd()
                    }
                )
            )
        case .confirmDelete:
            AppDialogContent(
                title: String(localized: "rx_delete_title"),
                message: String(localized: "rx_delete_message"),
                actions: .pair(
                    cancel: AppDialogButton(String(localized: "common_cancel"), kind: .secondary) {
                        viewModel.closeDialog()
                    },
                    confirm: AppDialogButton(String(localized: "med_delete"), kind: .dangerSolid) {
                        viewModel.confirmDelete()
                    }
                )
            )
        case .saveFailure:
            .saveFailure(onClose: viewModel.closeDialog, onRetry: viewModel.retry)
        }
    }
}

extension AppDialogContent {
    /// RX-17: 진행 중인 같은 처방
    static func alreadyActive(
        pet: String,
        medication: String,
        onClose: @escaping () -> Void,
        onShow: @escaping () -> Void
    ) -> AppDialogContent {
        AppDialogContent(
            title: String(
                localized: "rx_already_title \(Josa.attach(pet, .eunNeun)) \(Josa.attach(medication, .eulReul))"
            ),
            message: String(localized: "rx_already_message"),
            actions: .pair(
                cancel: AppDialogButton(String(localized: "common_close"), kind: .secondary, action: onClose),
                confirm: AppDialogButton(String(localized: "rx_already_show"), kind: .primary, action: onShow)
            )
        )
    }
}

private struct PrescriptionFormContent: View {
    let viewModel: PrescriptionFormViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            if viewModel.isEditing {
                InfoBanner(String(localized: "rx_edit_banner"), kind: .info, icon: .info)
                    .padding(.bottom, Space.s16)
            } else {
                PetChips(viewModel: viewModel)
            }
            RepeatSection(viewModel: viewModel)
            TimeSection(viewModel: viewModel)
            DateSection(viewModel: viewModel)
            if viewModel.isEditing {
                EditActions(viewModel: viewModel)
            }
        }
    }
}

private struct SectionLabel: View {
    let key: LocalizedStringKey

    var body: some View {
        Text(key)
            .appFont(AppFont.label)
            .foregroundStyle(AppColor.sub)
            .accessibilityAddTraits(.isHeader)
    }
}

private struct PetChips: View {
    let viewModel: PrescriptionFormViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            SectionLabel(key: "rx_pet_label")
                .padding(.bottom, Space.s8)
            ChipFlow(spacing: Space.s10) {
                ForEach(viewModel.pets) { chip in
                    PetChip(chip: chip, isSelected: chip.id == viewModel.petId) {
                        viewModel.select(chip)
                    }
                }
            }
            .padding(.bottom, Space.s16)
            if let kind = viewModel.handledToday, let pet = viewModel.selectedPet {
                InfoBanner(
                    String(
                        localized: kind == .given ? "rx_handled_given \(Josa.attach(pet.name, .eunNeun)) \(Josa.attach(viewModel.medicationName, .eulReul))"
                            :
                            "rx_handled_skipped \(Josa.attach(pet.name, .eunNeun)) \(Josa.attach(viewModel.medicationName, .eulReul))"
                    ),
                    kind: .warn,
                    icon: .info
                )
                .padding(.bottom, Space.s16)
            }
        }
    }
}

private struct PetChip: View {
    let chip: PrescriptionPetChip
    let isSelected: Bool
    let action: () -> Void

    private var isTaken: Bool {
        chip.ongoingId != nil
    }

    var body: some View {
        Button {
            if !isSelected, !isTaken {
                Haptic.selection.play()
            }
            action()
        } label: {
            HStack(spacing: Space.s8) {
                if let icon = PetIcon(rawValue: chip.icon) {
                    PetAvatar(icon: icon, size: Size.petAvatarRow - Space.s16)
                        .accessibilityHidden(true)
                }
                Text(isTaken ? String(localized: "rx_pet_taken \(chip.name)") : chip.name)
                    .appFont(AppFont.banner)
                    .foregroundStyle(isSelected ? AppColor.accent : isTaken ? AppColor.hint : AppColor.text)
            }
            .padding(ComponentInset.chip)
            .background(isSelected ? AppColor.tint : AppColor.soft, in: Capsule())
            .overlay {
                if isSelected {
                    Capsule().strokeBorder(AppColor.accent, lineWidth: Stroke.outline)
                }
            }
            .frame(minHeight: Size.touch)
            .contentShape(Capsule())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

private struct RepeatSection: View {
    @Bindable var viewModel: PrescriptionFormViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s8) {
            SectionLabel(key: "rx_repeat_label")
            Segmented(
                items: PrescriptionRepeatKind.allCases.map { SegmentedItem(id: $0, title: title($0)) },
                selection: $viewModel.kind
            )
            switch viewModel.kind {
            case .daily: EmptyView()
            case .weekdays: weekdays
            case .everyNDays: interval
            case .monthly: monthDays
            }
        }
        .padding(.bottom, Space.s16)
    }

    private func title(_ kind: PrescriptionRepeatKind) -> String {
        switch kind {
        case .daily: String(localized: "med_repeat_daily")
        case .weekdays: String(localized: "rx_repeat_weekdays")
        case .everyNDays: String(localized: "rx_repeat_interval")
        case .monthly: String(localized: "rx_repeat_month")
        }
    }

    private var weekdays: some View {
        VStack(alignment: .leading, spacing: Space.s6) {
            ChipFlow(spacing: Space.s6) {
                ForEach(Weekday.allCases, id: \.self) { day in
                    ChoiceChip(MedicationText.weekday(day), isSelected: viewModel.weekdays.contains(day)) {
                        viewModel.toggle(day)
                    }
                }
            }
            if viewModel.weekdays.isEmpty {
                Text("rx_error_weekdays")
                    .appFont(AppFont.sub13)
                    .foregroundStyle(AppColor.miss)
            }
        }
    }

    private var interval: some View {
        HStack(spacing: Space.s8) {
            Text("med_repeat_days \(viewModel.interval)")
                .appFont(AppFont.button)
                .foregroundStyle(AppColor.text)
            Spacer()
            stepButton("−", label: "rx_interval_minus") { viewModel.changeInterval(by: -1) }
            stepButton("+", label: "rx_interval_plus") { viewModel.changeInterval(by: 1) }
        }
        .padding(.horizontal, Space.s20)
        .padding(.vertical, Space.s4)
        .background(AppColor.field, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
    }

    private func stepButton(_ symbol: String, label: LocalizedStringKey, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(symbol)
                .appFont(AppFont.button)
                .foregroundStyle(AppColor.sub)
                .frame(width: Size.touch, height: Size.touch)
                .background(AppColor.surface, in: RoundedRectangle(cornerRadius: Radius.field, style: .continuous))
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityLabel(Text(label))
    }

    private var monthDays: some View {
        LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 7), spacing: Space.s4) {
            ForEach(1 ... 31, id: \.self) { day in
                Button {
                    viewModel.dayOfMonth = day
                } label: {
                    Text(String(day))
                        .appFont(AppFont.banner)
                        .foregroundStyle(viewModel.dayOfMonth == day ? AppColor.accent : AppColor.text)
                        .frame(maxWidth: .infinity, minHeight: Size.touch)
                        .background(viewModel.dayOfMonth == day ? AppColor.tint : Color.clear, in: Circle())
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                .accessibilityLabel(Text("med_repeat_monthly \(day)"))
                .accessibilityAddTraits(viewModel.dayOfMonth == day ? .isSelected : [])
            }
        }
    }
}

private struct TimeSection: View {
    let viewModel: PrescriptionFormViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s8) {
            HStack {
                SectionLabel(key: "rx_time_label")
                Spacer()
                Button {
                    viewModel.openTime(nil)
                } label: {
                    Text("rx_time_add")
                        .appFont(AppFont.label)
                        .foregroundStyle(AppColor.accent)
                        .frame(minHeight: Size.touch)
                        .contentShape(Rectangle())
                }
                .buttonStyle(PressScaleStyle())
                .accessibilityIdentifier("PrescriptionAddTime")
            }
            ForEach(viewModel.rows) { item in
                row(item)
            }
        }
        .padding(.bottom, Space.s16)
    }

    private func row(_ item: PrescriptionTimeRow) -> some View {
        DoseStepper(
            timeText: item.time,
            amountText: item.amount,
            warning: item.isLate ? String(localized: "rx_warn_late") : nil,
            decrementLabel: String(localized: "rx_amount_minus"),
            incrementLabel: String(localized: "rx_amount_plus"),
            removeLabel: String(localized: "rx_time_remove \(item.time)"),
            onTimeTap: { viewModel.openTime(item.id) },
            onAmountTap: { viewModel.sheet = .amount(item.id) },
            onDecrement: { viewModel.step(item.id, up: false) },
            onIncrement: { viewModel.step(item.id, up: true) },
            onRemove: { viewModel.remove(item.id) }
        )
    }
}

private struct DateSection: View {
    let viewModel: PrescriptionFormViewModel

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s8) {
            AppCard {
                VStack(spacing: 0) {
                    row(
                        "rx_start_label",
                        value: viewModel.isEditing
                            ? MedicationText.monthDay(viewModel.originalStart)
                            : MedicationText.relativeDay(viewModel.startDate, today: viewModel.today),
                        onTap: viewModel.isEditing ? nil : { viewModel.sheet = .startDate }
                    )
                    divider
                    row("rx_end_label", value: endText, isPlaceholder: viewModel.endDate == nil) {
                        viewModel.sheet = .endDate
                    }
                    if viewModel.isEditing, viewModel.kind == .everyNDays {
                        divider
                        row(
                            "rx_next_label",
                            value: MedicationText.relativeDay(viewModel.nextDoseDate, today: viewModel.today)
                        ) {
                            viewModel.sheet = .nextDate
                        }
                    }
                }
            }
            if viewModel.showsPastDateError {
                Text("rx_error_past_date")
                    .appFont(AppFont.sub13)
                    .foregroundStyle(AppColor.miss)
            }
            if viewModel.handledToday != nil {
                Text("rx_handled_note")
                    .appFont(AppFont.caption)
                    .foregroundStyle(AppColor.hint)
            }
        }
    }

    private var endText: String {
        if let end = viewModel.endDate {
            return MedicationText.monthDay(end)
        }
        let short = viewModel.isEditing || viewModel.handledToday != nil
        return String(localized: short ? "rx_end_none" : "rx_end_none_long")
    }

    private var divider: some View {
        Rectangle().fill(AppColor.line).frame(height: Stroke.card)
    }

    private func row(
        _ label: LocalizedStringKey,
        value: String,
        isPlaceholder: Bool = false,
        onTap: (() -> Void)?
    ) -> some View {
        Button {
            onTap?()
        } label: {
            HStack(spacing: Space.s8) {
                Text(label)
                    .foregroundStyle(AppColor.text)
                Spacer(minLength: Space.s8)
                Text(value)
                    .foregroundStyle(isPlaceholder || onTap == nil ? AppColor.sub : AppColor.text)
                    .multilineTextAlignment(.trailing)
                if onTap != nil {
                    AppIcon.chevR.image(size: Size.iconButton)
                        .foregroundStyle(AppColor.hint)
                        .accessibilityHidden(true)
                }
            }
            .appFont(AppFont.rowTitle)
            .padding(.vertical, Space.s14)
            .frame(minHeight: Size.touch)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .disabled(onTap == nil)
    }
}

private struct EditActions: View {
    let viewModel: PrescriptionFormViewModel

    var body: some View {
        VStack(spacing: Space.s10) {
            AppButton(String(localized: "rx_end_button"), kind: .danger) { viewModel.endTapped() }
                .accessibilityIdentifier("PrescriptionEnd")
            if viewModel.hasRecords {
                HStack(spacing: Space.s6) {
                    AppIcon.lock.image(size: Size.iconButton)
                        .accessibilityHidden(true)
                    Text("rx_delete_locked")
                }
                .appFont(AppFont.sub13)
                .foregroundStyle(AppColor.hint)
            } else {
                AppButton(String(localized: "rx_delete_button"), kind: .ghost) { viewModel.deleteTapped() }
                    .accessibilityIdentifier("PrescriptionDelete")
            }
        }
        .padding(.top, Space.s24)
    }
}

#Preview("화이트") {
    PrescriptionScreen(viewModel: PrescriptionFormViewModel(
        mode: .add(medicationId: MockData.ID.joint),
        list: .preview
    ))
    .preferredColorScheme(.light)
}

#Preview("다크") {
    PrescriptionScreen(viewModel: PrescriptionFormViewModel(
        mode: .add(medicationId: MockData.ID.joint),
        list: .preview
    ))
    .preferredColorScheme(.dark)
}
