// 약먹었개 색 토큰 (DESIGN.md v1.1)
// 화면에서는 색 값을 직접 쓰지 말고 AppColor.xxx 만 써요.
// 화이트·다크는 시스템 모드를 따라 자동으로 바뀌어요.

import SwiftUI
#if canImport(UIKit)
import UIKit
#endif

public enum AppColor {
    // 면
    public static let page      = Color(light: 0xFFFFFF, dark: 0x17181D)
    public static let surface   = Color(light: 0xFFFFFF, dark: 0x23242B)
    public static let soft      = Color(light: 0xF5F6F8, dark: 0x2E3038)
    public static let field     = Color(light: 0xF5F6F8, dark: 0x2E3038)
    public static let line      = Color(light: 0xEDEEF1, dark: 0x34363F)
    public static let sheet     = Color(light: 0xFFFFFF, dark: 0x23242B)
    public static let tab       = Color(light: 0xFFFFFF, dark: 0x1C1D22)

    // 글자
    public static let text      = Color(light: 0x191B22, dark: 0xF3F4F7)
    public static let sub       = Color(light: 0x7A808C, dark: 0xA0A4B2)
    public static let hint      = Color(light: 0xA3A8B3, dark: 0x737889)

    // 주색
    public static let accent    = Color(light: 0xFF6B57, dark: 0xFF6B57)
    public static let tint      = Color(light: 0xFFF0ED, dark: 0x3A2622)
    public static let onAccent  = Color(light: 0xFFFFFF, dark: 0xFFFFFF)

    // 상태 (색만으로 구분하지 말고 아이콘·글자와 함께)
    public static let done      = Color(light: 0x14804F, dark: 0x4CD08C)
    public static let doneBg    = Color(light: 0xE6F6EE, dark: 0x173A2B)
    public static let miss      = Color(light: 0xD9402B, dark: 0xFF7F6B)
    public static let missBg    = Color(light: 0xFFE9E5, dark: 0x40231F)
    public static let skip      = Color(light: 0x5E6472, dark: 0xB4B8C4)
    public static let skipBg    = Color(light: 0xEEF0F3, dark: 0x2E3038)
    public static let info      = Color(light: 0x3B6FD8, dark: 0x8DB0FF)
    public static let infoBg    = Color(light: 0xEEF3FF, dark: 0x1F2A44)
    public static let warn      = Color(light: 0xA26100, dark: 0xF2C46B)
    public static let warnBg    = Color(light: 0xFFF5DF, dark: 0x3A3020)

    // 꺼짐
    public static let disabled     = Color(light: 0xE4E6EA, dark: 0x34363F)
    public static let disabledText = Color(light: 0xA3A8B3, dark: 0x6B7080)

    // 겹침
    public static let overlay   = Color(light: 0x191B22, dark: 0x000000, lightAlpha: 0.5, darkAlpha: 0.62)
    public static let toast     = Color(light: 0x191B22, dark: 0xF3F4F7)
    public static let toastText = Color(light: 0xFFFFFF, dark: 0x191B22)

    // 로그인 버튼
    public static let kakao     = Color(light: 0xFEE500, dark: 0xFEE500)
    public static let kakaoText = Color(light: 0x191600, dark: 0x191600)
    public static let apple     = Color(light: 0x000000, dark: 0xFFFFFF)
    public static let appleText = Color(light: 0xFFFFFF, dark: 0x000000)

    // 시트·다이얼로그·토스트 그림자 (CSS 0 10px 30px)
    public static let shadow    = Color(light: 0x191B22, dark: 0x000000, lightAlpha: 0.14, darkAlpha: 0.45)

    // 회원 아이콘 색 (아이콘 SVG 안에 이미 들어 있어요. 따로 그릴 때만 써요)
    public enum Member {
        public static let sun    = Color(hex: 0xFFB020)
        public static let flower = Color(hex: 0xFF7FA3)
        public static let leaf   = Color(hex: 0x3DBB7C)
        public static let cloud  = Color(hex: 0x5B8DEF)
        public static let star   = Color(hex: 0x9C7CF2)
        public static let moon   = Color(hex: 0x5A5F73)
        public static let heart  = Color(hex: 0xFF6B57)
        public static let drop   = Color(hex: 0x2BB3C0)
    }
}

// MARK: - 도우미

extension Color {
    /// 0xRRGGBB 로 색 만들기
    init(hex: UInt32, alpha: Double = 1) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: alpha
        )
    }

    /// 화이트·다크 두 값을 가진 색. watchOS는 늘 다크 값을 써요.
    init(light: UInt32, dark: UInt32, lightAlpha: Double = 1, darkAlpha: Double = 1) {
        #if os(watchOS)
        self.init(hex: dark, alpha: darkAlpha)
        #elseif canImport(UIKit)
        self.init(uiColor: UIColor { trait in
            trait.userInterfaceStyle == .dark
                ? UIColor(hex: dark, alpha: darkAlpha)
                : UIColor(hex: light, alpha: lightAlpha)
        })
        #else
        self.init(hex: light, alpha: lightAlpha)
        #endif
    }
}

#if canImport(UIKit) && !os(watchOS)
extension UIColor {
    convenience init(hex: UInt32, alpha: Double = 1) {
        self.init(
            red: CGFloat((hex >> 16) & 0xFF) / 255,
            green: CGFloat((hex >> 8) & 0xFF) / 255,
            blue: CGFloat(hex & 0xFF) / 255,
            alpha: CGFloat(alpha)
        )
    }
}
#endif
