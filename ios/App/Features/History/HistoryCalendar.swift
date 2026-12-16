import SwiftUI
import YakCore
import YakDesign

/// 월 달력(App-4-History). 날짜마다 표시는 하나다(DOSE-10). 가로로 밀면 이전·다음 달이다.
struct HistoryCalendar: View {
    let content: HistoryContent
    let onDay: (LocalDate) -> Void
    let onMonth: (Int) -> Void

    private static let weekdays = ["일", "월", "화", "수", "목", "금", "토"]
    private let columns = Array(repeating: GridItem(.flexible(), spacing: 0), count: 7)

    var body: some View {
        VStack(spacing: Space.s4) {
            monthRow
            LazyVGrid(columns: columns, spacing: Space.s4) {
                ForEach(Self.weekdays, id: \.self) { weekday in
                    Text(weekday)
                        .appFont(AppFont.badge)
                        .foregroundStyle(AppColor.hint)
                        .accessibilityHidden(true)
                }
                ForEach(0 ..< content.leadingBlanks, id: \.self) { index in
                    Color.clear
                        .frame(height: ComponentSize.calendarDay)
                        .id("blank\(index)")
                        .accessibilityHidden(true)
                }
                ForEach(content.days) { day in
                    HistoryDayCell(day: day, onTap: { onDay(day.date) })
                }
            }
        }
        .contentShape(Rectangle())
        .simultaneousGesture(
            DragGesture(minimumDistance: Size.touch)
                .onEnded { value in
                    let width = value.translation.width
                    guard abs(width) > abs(value.translation.height) else { return }
                    Haptic.selection.play()
                    onMonth(width < 0 ? 1 : -1)
                }
        )
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("HistoryCalendar")
    }

    private var monthRow: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: Space.s8) {
                monthStepper
                Spacer(minLength: 0)
                legend
            }
            VStack(alignment: .leading, spacing: Space.s4) {
                monthStepper
                legend
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    private var monthStepper: some View {
        HStack(spacing: 0) {
            arrow(.chevL, label: "history_prev_month", id: "HistoryPrevMonth") { onMonth(-1) }
            Text(content.monthTitle)
                .appFont(AppFont.sheetTitle)
                .foregroundStyle(AppColor.text)
                // 한 줄에 다 들어가지 않으면 낱말을 끊지 않고 범례를 아래 줄로 보낸다.
                .fixedSize()
                .accessibilityAddTraits(.isHeader)
            arrow(.chevR, label: "history_next_month", id: "HistoryNextMonth") { onMonth(1) }
        }
    }

    private func arrow(
        _ icon: AppIcon,
        label: LocalizedStringKey,
        id: String,
        action: @escaping () -> Void
    ) -> some View {
        Button(action: action) {
            icon.image(size: Size.iconButton)
                .foregroundStyle(AppColor.sub)
                .frame(width: Size.touch, height: Size.touch)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityLabel(Text(label))
        .accessibilityIdentifier(id)
    }

    private var legend: some View {
        HStack(spacing: Space.s12) {
            legendItem("history_legend_completed", color: AppColor.done)
            legendItem("history_legend_missed", color: AppColor.miss)
        }
    }

    private func legendItem(_ title: LocalizedStringKey, color: Color) -> some View {
        HStack(spacing: Space.s4) {
            Circle()
                .fill(color)
                .frame(width: ComponentSize.legendDot, height: ComponentSize.legendDot)
                .accessibilityHidden(true)
            Text(title)
                .appFont(AppFont.note12_5)
                .foregroundStyle(AppColor.sub)
                .fixedSize()
        }
    }
}

private struct HistoryDayCell: View {
    let day: HistoryContent.Day
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(spacing: Space.s4) {
                Text(verbatim: "\(day.date.day)")
                    .appFont(AppFont.bodyStrong)
                    .foregroundStyle(numberColor)
                    .frame(minWidth: ComponentSize.calendarDay, minHeight: ComponentSize.calendarDay)
                    .background {
                        if day.isSelected {
                            Circle().fill(AppColor.text)
                        }
                    }
                mark
                    .frame(width: ComponentSize.calendarMark, height: ComponentSize.calendarMark)
            }
            .frame(maxWidth: .infinity, minHeight: Size.touch)
            .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .disabled(day.isFuture)
        .accessibilityLabel(day.accessibilityText)
        .accessibilityAddTraits(day.isSelected ? .isSelected : [])
        .accessibilityIdentifier("HistoryDay\(day.date.day)")
    }

    private var numberColor: Color {
        if day.isSelected {
            return AppColor.page
        }
        return day.isFuture ? AppColor.hint : AppColor.text
    }

    @ViewBuilder
    private var mark: some View {
        switch day.mark {
        case .completed:
            AppIcon.check.image(size: ComponentSize.badgeIcon)
                .foregroundStyle(AppColor.done)
                .frame(width: ComponentSize.calendarMark, height: ComponentSize.calendarMark)
                .background(AppColor.doneBg, in: Circle())
        case .missed:
            Text(verbatim: "!")
                .appFont(AppFont.badge)
                .foregroundStyle(AppColor.miss)
                .frame(width: ComponentSize.calendarMark, height: ComponentSize.calendarMark)
                .background(AppColor.missBg, in: Circle())
        case nil:
            Color.clear
        }
    }
}

#if DEBUG
    private struct HistoryCalendarPreview: View {
        @State private var viewModel = HistoryViewModel.preview

        var body: some View {
            // 빈 Group에 붙인 .task는 시작하지 않는다.
            VStack {
                if let content = viewModel.content {
                    HistoryCalendar(content: content, onDay: { _ in }, onMonth: { _ in })
                }
            }
            .padding(Space.s16)
            .task { await viewModel.load() }
        }
    }

    #Preview("화이트") {
        HistoryCalendarPreview()
            .preferredColorScheme(.light)
    }

    #Preview("다크") {
        HistoryCalendarPreview()
            .preferredColorScheme(.dark)
    }
#endif
