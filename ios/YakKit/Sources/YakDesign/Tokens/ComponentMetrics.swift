// 부품 하나에만 쓰는 값 (14-components.md 1~9절, 12-motion-and-interactions.md)
// DESIGN.md의 기본 토큰(AppLayout.swift, Motion.swift)에 없는 값을 둔다. 대부분 부품 명세에 적힌 값이고,
// 명세에 없는 값(hairlineGap, softShadowY, softShadowOpacity, halfTurn)은 모음 티켓 #46에 적었다.
// 화면 코드는 이 값을 직접 쓰지 않는다. 부품이 쓴다.

import SwiftUI

/// 마스코트 바닥 그림자. 크기는 그림 틀에 대한 비율이다(B1, H1-Splash 시안에서 잼, #62)
public enum ComponentMascot {
    public static let shadowWidth: CGFloat = 0.6       // 틀 120에 72
    public static let shadowHeight: CGFloat = 8.0 / 120
    public static let shadowOffset: CGFloat = 0.375    // 틀 가운데에서 45/120 아래
    public static let shadow = Color.black.opacity(0.07)
}

public enum ComponentSize {
    public static let refreshMascot: CGFloat = 32      // 12-motion M10 (영상)
    public static let refreshGap: CGFloat = 56         // 시스템 새로고침이 목록을 내려 둔 자리
    public static let skeletonAvatar: CGFloat = 44     // M11 (영상) 줄 아바타 자리
    public static let skeletonTitle = CGSize(width: 120, height: 14)
    public static let skeletonSubtitle = CGSize(width: 76, height: 12)
    public static let skeletonButton = CGSize(width: 76, height: 40)
    public static let splashDot: CGFloat = 7           // M13 (영상) 점 지름
    public static let badgeIcon: CGFloat = 12          // 5절 배지 아이콘
    public static let fieldErrorIcon: CGFloat = 14     // 6절 입력 오류 경고 아이콘
    public static let memberInline: CGFloat = 16       // 2절 done 줄의 회원 아이콘
    public static let waitingOpacity: Double = 0.5     // C2 대기 중인 사람의 아바타
    public static let planeFlight = CGSize(width: 96, height: -96) // 12-motion M6 종이비행기가 가는 거리
    public static let nudgeIcon: CGFloat = 19          // 2절 잔소리 종 아이콘
    public static let foldCheck: CGFloat = 26          // 4절 DoneFold 체크 원
    public static let toastUndoBar: CGFloat = 3        // 12-motion M1 ⑤ 토스트 아래 줄어드는 막대
    public static let todayCard: CGFloat = 154         // 3절 다크 accent 카드 높이
    public static let dialogIcon: CGFloat = 40         // Z1 다이얼로그의 회원·반려동물 아이콘
    public static let dialogProminentIcon: CGFloat = 44 // App-6 동시 기록의 회원 아이콘
    public static let sheetActionBox: CGFloat = 40     // R0 행의 아이콘 칸
    public static let dialogSymbolBox: CGFloat = 44    // Z1 다이얼로그의 soft 칸 아이콘(시계 등)
    public static let iconButtonGap: CGFloat = 7       // 1절 버튼 앞 아이콘과 글자 사이
    public static let pawSize: CGFloat = 28            // 3절 발도장 (12-motion 3절 M3b)
    public static let segmentedInset: CGFloat = 4      // 5절 세그먼트 안쪽
    public static let softShadowRadius: CGFloat = 2    // 5절 세그먼트 고른 칸의 옅은 그림자
    public static let softShadowY: CGFloat = 1
    public static let softShadowOpacity: Double = 0.5  // AppColor.shadow의 반
    public static let hairlineGap: CGFloat = 2         // 제목과 보조 줄 사이, 점선 둘레 (Space에 2가 없다)
    public static let progressTrackOpacity: Double = 0.3 // App-2-Home 진행바 바탕(흰색 30%)
    public static let halfTurn: Double = 180           // 접기 화살표 회전 각도
    public static let chipAvatar: CGFloat = 20         // App-4-History 반려동물 칩의 아바타
    public static let calendarDay: CGFloat = 32        // App-4-History 날짜 원
    public static let calendarMark: CGFloat = 16       // App-4-History 날짜의 표시
    public static let legendDot: CGFloat = 10          // App-4-History 범례의 점
    public static let finishedTop: CGFloat = 52        // H4-AllDone 접힌 줄과 `오늘 약은 끝났어요` 사이
}

public enum ComponentInset {
    public static let badge = EdgeInsets(top: 4, leading: 9, bottom: 4, trailing: 9)          // 5절
    public static let chip = EdgeInsets(top: 9, leading: 13, bottom: 9, trailing: 13)        // 5절
    public static let doseGive = EdgeInsets(top: 11, leading: 16, bottom: 11, trailing: 16)  // 2절 줄 안 먹였어요
    public static let banner = EdgeInsets(top: 12, leading: 14, bottom: 12, trailing: 14)    // 5절
    public static let fold = EdgeInsets(top: 12, leading: 14, bottom: 12, trailing: 14)      // 4절
    public static let toast = EdgeInsets(top: 14, leading: 16, bottom: 14, trailing: 16)     // 7절
    public static let dialog = EdgeInsets(top: 24, leading: 20, bottom: 18, trailing: 20)    // 7절
    public static let sheet = EdgeInsets(top: 14, leading: 20, bottom: 34, trailing: 20)     // 7절
}

public enum ComponentMotion {
    public static let toastDuration: Double = 3        // 10-exceptions 0절 토스트 3초 (되돌리기 있으면 Motion.undoWindow)
    public static let dialogScale: CGFloat = 0.95      // 12-motion 다이얼로그 0.95→1배
    public static let pawStagger: Double = 0.1         // 12-motion 3절 발도장 두 개 차이
    public static let pawFade: Double = 0.6            // 12-motion 3절 발도장이 사라지는 시간
    public static let pawStartScale: CGFloat = 0.6     // 발도장이 찍힐 때의 시작 배율 (12-motion M13 팝의 시작 배율과 같게)
    public static let donePop: Double = 0.6            // 12-motion 3절 완료 효과 0.5~0.6초: 마지막 약 마스코트(M3c)가 튀어나왔다 내려가는 시간
    public static let allDoneFade: Double = 0.4        // 12-motion M7 머리 영역 크로스페이드
    public static let planeFlight: Double = 0.4       // 12-motion M6 종이비행기
    public static let rowSwap: Double = 0.25           // 12-motion M2 되돌리기, M8 놓침 전환의 크로스페이드
    public static let rowFlashOpacity: Double = 0.6    // 12-motion M1 줄이 초록으로 한 번 옅게 반짝
    public static let checkDraw: Double = 0.3          // 12-motion M1 ③ 체크 선 그리기
    public static let codePopScale: CGFloat = 0.8      // 12-motion M12 글자가 0.8→1배
    public static let codePop: Double = 0.12           // 12-motion M12
    public static let codeErrorHold: Double = 0.6      // 12-motion M12 틀린 코드를 보이는 시간
    public static let refreshDone: Double = 1          // 12-motion M10 `방금 새로 불러왔어요`
    public static let refreshSway: Double = 8          // 12-motion M10 마스코트 ±8°
    public static let skeletonPulse: Double = 1.2      // 12-motion M11 깜빡임 주기
    public static let skeletonDim: Double = 0.4        // 12-motion M11 옅어진 뼈대의 불투명도
    public static let contentFade: Double = 0.25       // 12-motion M11 내용이 오면 페이드
    public static let splashDotPeriod: Double = 0.9    // 12-motion M13 점 세 개가 한 바퀴 도는 시간(영상)
    public static let splashDotDim: Double = 0.4       // M13 영상의 옅은 점
}

extension View {
    /// 보이는 크기는 그대로 두고 누를 곳만 44×44까지 넓힌다(14-components 0절). 둘레 배치에는 영향이 없다.
    /// - Parameters:
    ///   - visibleHeight: 보이는 높이. 44보다 작으면 모자란 만큼 위아래로 넓힌다.
    public func touchArea(visibleHeight: CGFloat) -> some View {
        let outset = max((Size.touch - visibleHeight) / 2, 0)
        return frame(minWidth: Size.touch)
            .padding(.vertical, outset)
            .contentShape(Rectangle())
            .padding(.vertical, -outset)
    }

    /// 세그먼트의 고른 칸에만 쓰는 옅은 그림자 (14-components.md 5절 "옅은 그림자").
    /// 시트·다이얼로그·토스트의 `appShadow()`보다 한 단계 옅다.
    func appShadowSoft() -> some View {
        shadow(color: AppColor.shadow.opacity(ComponentSize.softShadowOpacity), radius: ComponentSize.softShadowRadius, x: 0, y: ComponentSize.softShadowY)
    }
}

