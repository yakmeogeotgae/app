import SwiftUI
import YakCore
import YakDesign

/// 날짜 고르기 달력. `minimum`보다 앞인 날은 고르지 못한다(RX-12, RX-14). 시스템 달력은 쓰지 않는다(04 3절).
struct MonthCalendar: View {
    private let selected: LocalDate?
    private let minimum: LocalDate
    private let onPick: (LocalDate) -> Void
    @State private var page: Page

    private struct Page {
        let month: LocalDate
        let leadingBlanks: Int
        let days: [LocalDate]

        init(month: LocalDate) {
            self.month = month
            let calendar = FamilyCalendar.calendar
            leadingBlanks = calendar.component(.weekday, from: month.startOfDay) - 1
            let count = calendar.range(of: .day, in: .month, for: month.startOfDay)?.count ?? 30
            days = (1 ... count).map { LocalDate(year: month.year, month: month.month, day: $0) }
        }
    }

    private var month: LocalDate {
        page.month
    }

    init(selected: LocalDate?, minimum: LocalDate, onPick: @escaping (LocalDate) -> Void) {
        self.selected = selected
        self.minimum = minimum
        self.onPick = onPick
        let shown = max(selected ?? minimum, minimum)
        _page = State(initialValue: Page(month: LocalDate(year: shown.year, month: shown.month, day: 1)))
    }

    private var canGoBack: Bool {
        month > LocalDate(year: minimum.year, month: minimum.month, day: 1)
    }

    var body: some View {
        VStack(spacing: Space.s8) {
            HStack {
                arrow(.chevL, label: "rx_prev_month", step: -1)
                    .disabled(!canGoBack)
                    .opacity(canGoBack ? 1 : 0)
                Spacer()
                Text("rx_year_month \(String(month.year)) \(month.month)")
                    .appFont(AppFont.sectionTitle)
                    .foregroundStyle(AppColor.text)
                Spacer()
                arrow(.chevR, label: "rx_next_month", step: 1)
            }
            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 0), count: 7), spacing: Space.s4) {
                ForEach(Self.weekdayOrder, id: \.self) { day in
                    Text(MedicationText.weekday(day))
                        .appFont(AppFont.label)
                        .foregroundStyle(AppColor.sub)
                }
                ForEach(0 ..< page.leadingBlanks, id: \.self) { index in
                    Color.clear.frame(height: Size.touch).id("blank-\(index)")
                }
                ForEach(page.days, id: \.self) { day in
                    cell(day)
                }
            }
        }
    }

    private static let weekdayOrder: [Weekday] = [
        .sunday, .monday, .tuesday, .wednesday, .thursday, .friday, .saturday,
    ]

    private func arrow(_ icon: AppIcon, label: LocalizedStringKey, step: Int) -> some View {
        Button {
            let date = FamilyCalendar.calendar.date(byAdding: .month, value: step, to: month.startOfDay)
            page = date.map { Page(month: LocalDate($0)) } ?? page
        } label: {
            icon.image(size: Size.iconButton)
                .foregroundStyle(AppColor.text)
                .frame(width: Size.touch, height: Size.touch)
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .accessibilityLabel(Text(label))
    }

    private func cell(_ day: LocalDate) -> some View {
        let isSelected = day == selected
        let isDisabled = day < minimum
        return Button {
            onPick(day)
        } label: {
            Text(String(day.day))
                .appFont(AppFont.rowTitle)
                .foregroundStyle(isSelected ? AppColor.accent : isDisabled ? AppColor.hint : AppColor.text)
                .frame(maxWidth: .infinity, minHeight: Size.touch)
                .background(isSelected ? AppColor.tint : Color.clear, in: Circle())
                .contentShape(Rectangle())
        }
        .buttonStyle(PressScaleStyle())
        .disabled(isDisabled)
        .accessibilityLabel(MedicationText.monthDay(day))
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}

#Preview("화이트") {
    MonthCalendarPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    MonthCalendarPreview()
        .preferredColorScheme(.dark)
}

private struct MonthCalendarPreview: View {
    var body: some View {
        let today = LocalDate(MockData.designTime)
        MonthCalendar(selected: today, minimum: today) { _ in }
            .padding(Space.screen)
            .background(AppColor.page)
    }
}
