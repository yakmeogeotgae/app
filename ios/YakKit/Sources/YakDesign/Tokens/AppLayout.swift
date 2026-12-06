// 약먹었개 간격·모서리·크기 토큰 (14-components.md 0절)
// 단위는 pt (시안의 px와 같아요). 이 파일에 없는 값은 새로 만들지 말고 먼저 물어봐요.

import SwiftUI

public enum Space {
    public static let s4: CGFloat = 4
    public static let s6: CGFloat = 6
    public static let s8: CGFloat = 8
    public static let s10: CGFloat = 10
    public static let s12: CGFloat = 12
    public static let s14: CGFloat = 14
    public static let s16: CGFloat = 16
    public static let s20: CGFloat = 20
    public static let s24: CGFloat = 24
    public static let s28: CGFloat = 28

    /// 화면 좌우 여백
    public static let screen: CGFloat = 20
    /// 목록 줄 위아래
    public static let rowVertical: CGFloat = 13
}

public enum Radius {
    public static let doseButton: CGFloat = 12   // 줄 안 먹였어요 버튼
    public static let field: CGFloat = 14        // 입력, 배너, 작은 버튼, 세그먼트, 코드 칸
    public static let button: CGFloat = 16       // 주요 버튼, 토스트, DoneFold
    public static let card: CGFloat = 20
    public static let dialog: CGFloat = 24
    public static let todayCard: CGFloat = 26    // 오늘 머리 영역 시트·카드
    public static let sheet: CGFloat = 28
    // 칩·배지는 Capsule()을 써요
}

public enum Size {
    public static let touch: CGFloat = 44         // 누를 곳 최소
    public static let buttonLarge: CGFloat = 54
    public static let buttonSmall: CGFloat = 40
    public static let field: CGFloat = 54
    public static let fieldMultiline: CGFloat = 96
    public static let codeCell: CGFloat = 58
    public static let topBar: CGFloat = 48
    public static let petAvatarRow: CGFloat = 44
    public static let mascotHeader: CGFloat = 128
    public static let mascotEmpty: CGFloat = 64
    public static let mascotError: CGFloat = 110
    public static let icon: CGFloat = 24
    public static let iconButton: CGFloat = 18    // 버튼 안 아이콘
    public static let iconTab: CGFloat = 23
    public static let iconBadge: CGFloat = 12
    public static let check: CGFloat = 22         // 체크·라디오
    public static let progressBar: CGFloat = 8
    public static let sheetHandle = CGSize(width: 40, height: 5)
    public static let toastAboveTabBar: CGFloat = 104
}

public enum Stroke {
    public static let outline: CGFloat = 1.5      // outline 버튼, 포커스, 오류, 켜진 칩
    public static let card: CGFloat = 1
    public static let avatarRing: CGFloat = 2.5
    public static let checkOff: CGFloat = 2
}

public extension View {
    /// 시트·다이얼로그·토스트에만 쓰는 그림자 한 단계
    func appShadow() -> some View {
        shadow(color: AppColor.shadow, radius: 15, x: 0, y: 10)
    }
}
