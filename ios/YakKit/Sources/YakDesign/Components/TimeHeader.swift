import SwiftUI

/// 시각 머리글 (14-components.md 4절). 왼쪽 `오후 8:00 · 지금` 14/700 sub,
/// 오른쪽 안내 12.5/600 hint(놓침이면 miss). 위 여백 10.
public struct TimeHeader: View {
    private let title: String
    private let note: String?
    private let isMissed: Bool

    public init(_ title: String, note: String? = nil, isMissed: Bool = false) {
        self.title = title
        self.note = note
        self.isMissed = isMissed
    }

    public var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: Space.s8) {
            Text(title)
                .appFont(AppFont.timeHeader)
                .foregroundStyle(AppColor.sub)
                .accessibilityAddTraits(.isHeader)
            Spacer(minLength: 0)
            if let note {
                Text(note)
                    .appFont(AppFont.note12_5)
                    .foregroundStyle(isMissed ? AppColor.miss : AppColor.hint)
                    .multilineTextAlignment(.trailing)
            }
        }
        .padding(.top, Space.s10)
    }
}

#Preview("화이트") {
    TimeHeaderPreview()
        .preferredColorScheme(.light)
}

#Preview("다크") {
    TimeHeaderPreview()
        .preferredColorScheme(.dark)
}

private struct TimeHeaderPreview: View {
    var body: some View {
        VStack {
            TimeHeader("오후 7:00", note: "밤 12시까지 늦게 기록할 수 있어요", isMissed: true)
            TimeHeader("오후 8:00 · 지금")
        }
        .padding(Space.screen)
        .background(AppColor.page)
    }
}
