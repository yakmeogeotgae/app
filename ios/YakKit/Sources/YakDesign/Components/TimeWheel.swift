import SwiftUI

/// 시각 고르기 (14-components.md 6절, 12절 `DatePicker(.wheel)` + 스타일).
/// 오전/오후 · 시 · 분 휠. 고를 수 있는 범위는 화면이 정한다(R1, #22).
/// 시각은 기기가 아니라 가족 시간대(`timeZone`)로 보여 주고 고른다.
public struct TimeWheel: View {
    private let label: String
    @Binding private var selection: Date
    private let range: ClosedRange<Date>?
    private let timeZone: TimeZone

    public init(_ label: String, selection: Binding<Date>, in range: ClosedRange<Date>? = nil, timeZone: TimeZone) {
        self.label = label
        _selection = selection
        self.range = range
        self.timeZone = timeZone
    }

    private var calendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        return calendar
    }

    public var body: some View {
        Group {
            if let range {
                DatePicker(label, selection: $selection, in: range, displayedComponents: .hourAndMinute)
            } else {
                DatePicker(label, selection: $selection, displayedComponents: .hourAndMinute)
            }
        }
        .datePickerStyle(.wheel)
        .labelsHidden()
        .tint(AppColor.accent)
        .environment(\.locale, Locale(identifier: "ko_KR"))
        .environment(\.timeZone, timeZone)
        .environment(\.calendar, calendar)
        .sensoryFeedback(Haptic.selection.feedback, trigger: selection)
        .frame(maxWidth: .infinity)
    }
}

#Preview("화이트") {
    TimeWheel(
        "먹인 시각",
        selection: .constant(Date(timeIntervalSince1970: 0)),
        timeZone: TimeZone(identifier: "Asia/Seoul") ?? .gmt
    )
    .background(AppColor.page)
    .preferredColorScheme(.light)
}

#Preview("다크") {
    TimeWheel(
        "먹인 시각",
        selection: .constant(Date(timeIntervalSince1970: 0)),
        timeZone: TimeZone(identifier: "Asia/Seoul") ?? .gmt
    )
    .background(AppColor.page)
    .preferredColorScheme(.dark)
}
