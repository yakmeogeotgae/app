// 설정 화면(G1, G4, G5, G6)에만 쓰는 값. DESIGN.md와 14-components.md에 없어 시안 PNG(2배)에서 잰 값이다.
// 모음 티켓 #68에 적는다. 화면 코드는 숫자를 직접 쓰지 않고 이 값을 쓴다.

import SwiftUI
import YakDesign

enum SettingsLayout {
    /// 설정 프로필 카드의 회원 아이콘 (G1, 96px). 14-components 9절의 회원 아바타 최대 48이다
    static let profileCardAvatar: CGFloat = 48
    /// 내 프로필의 큰 아바타 (G4, 192px)
    static let profileAvatar: CGFloat = 96
    /// 다음 가족장 줄의 회원 아이콘 (G5, 80px)
    static let leaderAvatar: CGFloat = 40
    /// 다음 가족장 줄의 위아래 (G5, 줄 높이 138px)
    static let leaderRowVertical: CGFloat = Space.s14
    /// 탈퇴 확인 카드 안 줄 사이 (G6)
    static let withdrawItemGap: CGFloat = Space.s16
    /// 설정 섹션 제목 위 (G1 카드 아래에서 `알림` 글자 위까지 28px, 줄 높이 여백을 뺀 값)
    static let sectionTop: CGFloat = Space.s12
}
