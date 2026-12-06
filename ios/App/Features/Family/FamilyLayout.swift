// 가족 시작 화면(B1~B7)에만 쓰는 값. DESIGN.md와 14-components.md에 없어 시안 PNG(2배)에서 잰 값이다.
// 모음 티켓 #46에 적었다. 화면 코드는 숫자를 직접 쓰지 않고 이 값을 쓴다.

import SwiftUI
import YakDesign

enum FamilyLayout {
    /// 반려동물 아이콘 (B3, 128px). 14-components 9절의 최대 64다
    static let petIcon: CGFloat = 64
    /// 고른 아이콘의 링과 그림 사이 틈 (B3)
    static let petIconGap: CGFloat = Stroke.avatarRing
    /// 가족 그림 칸 (B5, 112px)
    static let familyIcon: CGFloat = 56
    /// 가족 바꾸기 줄의 그림 칸 (B7, 88px). 목록 줄 아바타와 같다
    static let switchIcon: CGFloat = Size.petAvatarRow
    /// 구성원 메뉴의 회원 아이콘 (G9, 96px). 14-components 9절의 회원 아바타 최대 48이다
    static let menuAvatar: CGFloat = 48
}
