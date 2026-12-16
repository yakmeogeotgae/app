package app.yakmeogeotgae.feature.settings

import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.core.designsystem.Space

/**
 * 설정 화면(G1, G4, G5, G6)에만 쓰는 값. DESIGN.md와 14-components.md에 없어 시안 PNG(2배)에서 잰 값이고
 * iOS `SettingsLayout`과 같다. 모음 티켓 #68에 있다.
 */
internal object SettingsLayout {
    /** 설정 프로필 카드의 회원 아이콘 (G1, 96px) */
    val profileCardAvatar = 48.dp // lint-ui: allow G1 프로필 카드 아이콘

    /** 내 프로필의 큰 아바타 (G4, 192px) */
    val profileAvatar = 96.dp // lint-ui: allow G4 큰 아바타

    /** 다음 가족장 줄의 회원 아이콘 (G5, 80px) */
    val leaderAvatar = 40.dp // lint-ui: allow G5 회원 아이콘

    /** 다음 가족장 줄의 위아래 (G5) */
    val leaderRowVertical = Space.s14

    /** 탈퇴 확인 카드 안 줄 사이 (G6) */
    val withdrawItemGap = Space.s16

    /** 설정 섹션 제목 위 (G1) */
    val sectionTop = Space.s12
}
