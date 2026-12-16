// 부품 하나에만 쓰는 값 (14-components.md 1~9절, 12-motion-and-interactions.md)
// DESIGN.md의 기본 토큰(Dimens.kt, Motion.kt)에 없는 값을 둔다. 이름과 값은 iOS ComponentMetrics.swift와 같다.
// 명세에 없는 값(hairlineGap, softShadow, halfTurn)은 모음 티켓 #46에 적었다(#12).
// 화면 코드는 이 값을 직접 쓰지 않는다. 부품이 쓴다.

package app.yakmeogeotgae.core.designsystem

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

object ComponentSize {
    val badgeIcon = 12.dp // lint-ui: allow 5절 배지 아이콘
    val fieldErrorIcon = 14.dp // lint-ui: allow 6절 입력 오류 경고 아이콘
    val memberInline = 16.dp // lint-ui: allow 2절 done 줄의 회원 아이콘
    val nudgeIcon = 19.dp // lint-ui: allow 2절 잔소리 종 아이콘
    val foldCheck = 26.dp // lint-ui: allow 4절 DoneFold 체크 원
    val toastUndoBar = 3.dp // lint-ui: allow 12-motion M1 ⑤ 토스트 아래 줄어드는 막대
    val todayCard = 154.dp // lint-ui: allow 3절 다크 accent 카드 높이
    val dialogIcon = 40.dp // lint-ui: allow Z1 다이얼로그의 회원·반려동물 아이콘
    val dialogSymbolBox = 44.dp // lint-ui: allow Z1 다이얼로그의 soft 칸 아이콘(시계 등)
    val dialogProminentIcon = 44.dp // lint-ui: allow App-6 동시 기록의 회원 아이콘
    val sheetActionBox = 40.dp // lint-ui: allow R0 행의 아이콘 칸
    val sheetAvatarRecord = 48.dp // lint-ui: allow R3 기록 시트의 아바타
    val iconButtonGap = 7.dp // lint-ui: allow 1절 버튼 앞 아이콘과 글자 사이
    val pawSize = 28.dp // lint-ui: allow 3절 발도장 (12-motion 3절 M3b)
    val segmentedInset = 4.dp // lint-ui: allow 5절 세그먼트 안쪽
    val softShadow = 2.dp // lint-ui: allow 5절 세그먼트 고른 칸의 옅은 그림자
    val chipAvatar = 20.dp // lint-ui: allow App-4-History 반려동물 칩의 아바타
    val calendarDay = 32.dp // lint-ui: allow App-4-History 날짜 원
    val calendarMark = 16.dp // lint-ui: allow App-4-History 날짜의 표시
    val legendDot = 10.dp // lint-ui: allow App-4-History 범례의 점
    val finishedTop = 52.dp // lint-ui: allow H4-AllDone 접힌 줄과 `오늘 약은 끝났어요` 사이
    val bottomCTA = 34.dp // lint-ui: allow 8절 BottomCTA 아래 (제스처 막대 자리 포함)
    val planeFlight = 96.dp // lint-ui: allow 12-motion M6 종이비행기가 가는 거리
    const val WAITING_ALPHA = 0.5f // C2 대기 중인 사람의 아바타
    val hairlineGap = 2.dp // lint-ui: allow 제목과 보조 줄 사이, 점선 둘레 (Space에 2가 없다)
    const val PROGRESS_TRACK_ALPHA = 0.3f // App-2-Home 진행바 바탕(흰색 30%)
    const val HALF_TURN = 180f // 접기 화살표 회전 각도
    const val WHEEL_VISIBLE_ROWS = 5 // 시각 고르기 휠에 보이는 줄 수 (가운데 줄 + 위아래 2줄)
}

object ComponentInset {
    val badge = PaddingValues(horizontal = 9.dp, vertical = 4.dp) // lint-ui: allow 5절
    val chip = PaddingValues(horizontal = 13.dp, vertical = 9.dp) // lint-ui: allow 5절
    val doseGive = PaddingValues(horizontal = 16.dp, vertical = 11.dp) // lint-ui: allow 2절 줄 안 먹였어요
    val banner = PaddingValues(horizontal = 14.dp, vertical = 12.dp) // lint-ui: allow 5절
    val fold = PaddingValues(horizontal = 14.dp, vertical = 12.dp) // lint-ui: allow 4절
    val toast = PaddingValues(horizontal = 16.dp, vertical = 14.dp) // lint-ui: allow 7절
    val dialog = PaddingValues(start = 20.dp, top = 24.dp, end = 20.dp, bottom = 18.dp) // lint-ui: allow 7절
    val sheet = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 34.dp) // lint-ui: allow 7절
}

object ComponentMotion {
    const val DONE_POP = 600 // 12-motion 3절 M3c 마지막 약 마스코트가 튀어나왔다 내려가는 시간 (ms)
    const val ALL_DONE_FADE = 400 // 12-motion M7 머리 영역 크로스페이드 (ms)
    const val ROW_SWAP = 250 // 12-motion M2 되돌리기, M8 놓침 전환의 크로스페이드 (ms)
    const val ROW_FLASH_ALPHA = 0.6f // 12-motion M1 줄이 초록으로 한 번 옅게 반짝
    const val TOAST_DURATION = 3_000L // 10-exceptions 0절 토스트 3초 (되돌리기 있으면 Motion.UNDO_WINDOW)
    const val DIALOG_SCALE = 0.95f // 12-motion 다이얼로그 0.95→1배
    const val PLANE_FLIGHT = 400 // 12-motion M6 종이비행기 (ms)
    const val PAW_STAGGER = 100 // 12-motion 3절 발도장 두 개 차이 (ms)
    const val PAW_FADE = 600 // 12-motion 3절 발도장이 사라지는 시간 (ms)
    const val PAW_START_SCALE = 0.6f // 발도장이 찍힐 때의 시작 배율 (12-motion M13 팝의 시작 배율과 같게)
}
