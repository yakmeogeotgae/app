// 시작 화면(H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile)에만 쓰는 값.
// DESIGN.md와 14-components.md에 없어서 시안 PNG(2배)에서 잰 값이다. 모음 티켓 #46에 적었다.
// 화면 코드는 숫자를 직접 쓰지 않고 이 값을 쓴다.

import SwiftUI
import YakDesign

enum StartLayout {
    /// 스플래시 마스코트 (H1, 292px)
    static let splashMascot: CGFloat = 146
    /// 로그인 마스코트 (App-1, 256px). 오늘 머리 영역의 마스코트와 같다
    static let loginMascot: CGFloat = Size.mascotHeader
    /// 아래쪽 옅은 언덕 원의 반지름 (H1, App-1). 화면 너비 390에서 가장자리가 75 내려간다
    static let hillRadius: CGFloat = 291
    /// 언덕 꼭대기가 화면 아래에서 떨어진 거리 (H1 560/844, App-1 520/844)
    static let splashHillTop: CGFloat = 284
    static let loginHillHeight: CGFloat = 324
    /// 언덕 색: 주색 위 흰색 20%
    static let hillOpacity: Double = 0.2
    /// 소개 문구의 흰색 (App-1 아래 안내 70%)
    static let introNoteOpacity: Double = 0.8
    /// 마스코트와 이름 사이 (H1, App-1)
    static let mascotToTitle: CGFloat = Space.s28
    /// 가입 프로필 아이콘 (A2, 116px)
    static let profileIcon: CGFloat = 58
    /// 고른 아이콘의 바깥 링 지름 (A2, 126px)
    static let profileIconRing: CGFloat = 64
    /// 약관 모두 동의 체크 (A1, 52px)
    static let allAgreeCheck: CGFloat = 26
    /// 둥근 체크 안의 체크 표시 (A1, 체크 지름의 60%)
    static let checkMarkRatio: CGFloat = 0.6
    /// 마스코트 팝 (M13): 0.6 → 1.05 → 1
    static let popFrom: CGFloat = 0.6
    static let popOver: CGFloat = 1.05
    /// 팝 0.5초(Motion.progress)를 커지는 0.3초와 돌아오는 0.2초로 나눈다
    static let popRise: Double = 0.3
    static let popSettle: Double = Motion.progress - popRise
    /// 이름과 소개가 올라오는 거리 (M13 페이드업)
    static let fadeUpOffset: CGFloat = Space.s12
}

enum StartFont {
    /// 앱 이름 `약먹었개` (H1, App-1)
    static let brand = AppTextStyle(36, .extrabold, tracking: -0.04, relativeTo: .largeTitle)
    /// 소개 한 줄 (H1, App-1)
    static let intro = AppTextStyle(16, .semibold, relativeTo: .body)
    /// 모두 동의해요 (A1)
    static let allAgree = AppTextStyle(17, .extrabold, relativeTo: .headline)
}
