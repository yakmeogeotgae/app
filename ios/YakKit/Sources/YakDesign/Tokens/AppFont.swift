// 약먹었개 글자 토큰 (DESIGN.md v1.1 글자 표, 14-components.md)
// 글꼴: Pretendard 500·600·700·800 (dev-kit/fonts). Info.plist의 UIAppFonts(Fonts provided by application)에 4개 파일을 넣어요.
// 숫자는 늘 고정폭이에요. .appFont()가 monospacedDigit()까지 붙여 줘요.
// 휴대폰 글자 크기(Dynamic Type)를 따라 커져요. 커졌을 때 자르지 말고 줄을 바꿔요.

import SwiftUI

public enum PretendardWeight: String, Sendable {
    case medium = "Pretendard-Medium"       // 500
    case semibold = "Pretendard-SemiBold"   // 600
    case bold = "Pretendard-Bold"           // 700
    case extrabold = "Pretendard-ExtraBold" // 800 (900은 쓰지 않아요)
}

public struct AppTextStyle: Sendable {
    public let size: CGFloat
    public let weight: PretendardWeight
    /// 자간 (em). 기본 -1%, 800 제목 -3%, 큰 제목 -4%
    public let trackingEm: CGFloat
    /// Dynamic Type 기준
    public let relativeTo: Font.TextStyle

    public init(_ size: CGFloat, _ weight: PretendardWeight, tracking: CGFloat = -0.01, relativeTo: Font.TextStyle = .body) {
        self.size = size
        self.weight = weight
        self.trackingEm = tracking
        self.relativeTo = relativeTo
    }

    public var font: Font { .custom(weight.rawValue, size: size, relativeTo: relativeTo) }
    public var tracking: CGFloat { size * trackingEm }
}

public enum AppFont {
    // 제목
    public static let largeTitle    = AppTextStyle(26, .extrabold, tracking: -0.04, relativeTo: .largeTitle) // PageTitle
    public static let todayHeadline = AppTextStyle(28, .extrabold, tracking: -0.03, relativeTo: .largeTitle) // 오늘 3/6 챙겼어요 (다크 카드 안은 todayHeadlineCard)
    public static let todayHeadlineCard = AppTextStyle(26, .extrabold, tracking: -0.03, relativeTo: .largeTitle)
    public static let errorTitle    = AppTextStyle(22, .extrabold, tracking: -0.03, relativeTo: .title2)
    public static let sheetTitle    = AppTextStyle(19, .extrabold, tracking: -0.03, relativeTo: .title3)     // 시트·다이얼로그 제목, 오늘 가족 이름
    public static let sectionTitle  = AppTextStyle(17, .extrabold, tracking: -0.03, relativeTo: .headline)
    public static let emptyTitle    = AppTextStyle(16, .extrabold, tracking: -0.03, relativeTo: .headline)
    public static let topBarTitle   = AppTextStyle(16.5, .bold, relativeTo: .headline)

    // 목록
    public static let listTitle     = AppTextStyle(17, .bold, relativeTo: .body)          // DoseRow 약 이름
    public static let rowTitle      = AppTextStyle(16, .bold, relativeTo: .body)          // ListRow 제목
    public static let timeHeader    = AppTextStyle(14, .bold, relativeTo: .subheadline)

    // 본문
    public static let body          = AppTextStyle(15, .medium, relativeTo: .body)
    public static let bodyStrong    = AppTextStyle(15, .semibold, relativeTo: .body)
    public static let dialogBody    = AppTextStyle(14.5, .medium, relativeTo: .callout)
    public static let sub14         = AppTextStyle(14, .medium, relativeTo: .subheadline) // DoseRow 보조 줄
    public static let sub13_5       = AppTextStyle(13.5, .medium, relativeTo: .footnote)  // ListRow 보조, 칩
    public static let banner        = AppTextStyle(13.5, .semibold, relativeTo: .footnote)
    public static let sub13         = AppTextStyle(13, .medium, relativeTo: .footnote)
    public static let label         = AppTextStyle(13, .bold, relativeTo: .footnote)      // 입력 칸 위 라벨
    public static let waitNote      = AppTextStyle(13, .semibold, relativeTo: .footnote)  // `오후 9:00부터 기록할 수 있어요`
    public static let note12_5      = AppTextStyle(12.5, .semibold, relativeTo: .caption) // 시각 머리글 오른쪽 안내
    public static let caption       = AppTextStyle(12, .medium, relativeTo: .caption)     // 글자 수, 시각
    public static let badge         = AppTextStyle(12, .bold, relativeTo: .caption)
    public static let topBarSub     = AppTextStyle(11.5, .medium, relativeTo: .caption2)
    public static let tabOn         = AppTextStyle(11, .bold, relativeTo: .caption2)
    public static let tabOff        = AppTextStyle(11, .medium, relativeTo: .caption2)

    // 버튼·입력
    public static let button        = AppTextStyle(16, .bold, relativeTo: .body)          // large
    public static let buttonInline  = AppTextStyle(15, .bold, relativeTo: .body)          // 줄 안 먹였어요
    public static let buttonSmall   = AppTextStyle(14, .bold, relativeTo: .subheadline)
    public static let toast         = AppTextStyle(14, .bold, relativeTo: .subheadline)
    public static let field         = AppTextStyle(16, .semibold, relativeTo: .body)
    public static let code          = AppTextStyle(24, .extrabold, tracking: 0, relativeTo: .title)
}

public extension View {
    /// 글자 스타일 + 자간 + 고정폭 숫자를 한 번에
    func appFont(_ style: AppTextStyle) -> some View {
        self.font(style.font)
            .tracking(style.tracking)
            .monospacedDigit()
    }
}
