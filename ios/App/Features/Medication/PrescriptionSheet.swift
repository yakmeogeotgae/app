import SwiftUI
import YakCore
import YakDesign

/// D5·D6에서 시각, 양, 날짜를 고르는 시트 내용
struct PrescriptionSheet: View {
    let sheet: PrescriptionFormViewModel.Sheet
    let viewModel: PrescriptionFormViewModel

    var body: some View {
        switch sheet {
        case let .time(old):
            TimeContent(old: old, viewModel: viewModel)
        case let .amount(time):
            AmountContent(time: time, viewModel: viewModel)
        case .startDate:
            MonthCalendar(selected: viewModel.startDate, minimum: viewModel.today, onPick: viewModel.pickStart)
        case .endDate:
            VStack(spacing: Space.s8) {
                MonthCalendar(selected: viewModel.endDate, minimum: viewModel.endMinimum) { viewModel.pickEnd($0) }
                AppButton(String(localized: "rx_end_none"), kind: .ghost) { viewModel.pickEnd(nil) }
            }
        case .nextDate:
            VStack(alignment: .leading, spacing: Space.s8) {
                Text("rx_next_hint")
                    .appFont(AppFont.sub13_5)
                    .foregroundStyle(AppColor.sub)
                MonthCalendar(
                    selected: viewModel.nextDoseDate,
                    minimum: viewModel.today.adding(days: 1),
                    onPick: viewModel.pickNextDate
                )
            }
        }
    }
}

private struct TimeContent: View {
    let old: LocalTime?
    let viewModel: PrescriptionFormViewModel
    @State private var date: Date

    init(old: LocalTime?, viewModel: PrescriptionFormViewModel) {
        self.old = old
        self.viewModel = viewModel
        _date = State(initialValue: viewModel.today.at(old ?? viewModel.suggestedTime))
    }

    var body: some View {
        VStack(spacing: Space.s10) {
            TimeWheel(String(localized: "rx_time_label"), selection: $date, timeZone: FamilyCalendar.timeZone)
            if let duplicate = viewModel.timeError {
                Text("rx_error_same_time \(Josa.attach(MedicationText.time(duplicate, on: viewModel.today), .iGa))")
                    .appFont(AppFont.sub13)
                    .foregroundStyle(AppColor.miss)
            }
            AppButton(String(localized: "common_ok")) {
                let parts = FamilyCalendar.calendar.dateComponents([.hour, .minute], from: date)
                viewModel.confirmTime(LocalTime(hour: parts.hour ?? 0, minute: parts.minute ?? 0), editing: old)
            }
            .accessibilityIdentifier("PrescriptionTimeConfirm")
        }
    }
}

private struct AmountContent: View {
    let time: LocalTime
    let viewModel: PrescriptionFormViewModel
    @State private var text: String

    init(time: LocalTime, viewModel: PrescriptionFormViewModel) {
        self.time = time
        self.viewModel = viewModel
        let amount = viewModel.slots.first { $0.time == time }?.amount ?? 1
        _text = State(initialValue: DoseAmount.text(amount))
    }

    var body: some View {
        let result = PrescriptionRules.validate(amountText: text)
        VStack(spacing: Space.s10) {
            AppTextField(
                label: String(localized: "rx_amount_label \(MedicationText.unit(viewModel.unit))"),
                text: $text,
                error: result == .failure(.init(.notPositive)) && !text.isEmpty
                    ? String(localized: "rx_error_amount") : nil
            )
            .keyboardType(.decimalPad)
            .accessibilityIdentifier("PrescriptionAmountField")
            AppButton(String(localized: "common_ok")) {
                guard case let .success(amount) = result else { return }
                viewModel.setAmount(amount, at: time)
                viewModel.sheet = nil
            }
            .disabled((try? result.get()) == nil)
        }
    }
}

#if DEBUG
    #Preview("화이트") {
        PrescriptionSheetPreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        PrescriptionSheetPreview()
            .preferredColorScheme(.dark)
    }

    private struct PrescriptionSheetPreview: View {
        var body: some View {
            PrescriptionSheet(
                sheet: .startDate,
                viewModel: PrescriptionFormViewModel(mode: .add(medicationId: MockData.ID.joint), list: .preview)
            )
            .padding(Space.screen)
            .background(AppColor.page)
        }
    }
#endif
