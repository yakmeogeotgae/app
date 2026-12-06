package app.yakmeogeotgae.feature.start

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes

/**
 * 시작 화면(H1-Splash, App-1-Login, A1-Terms, A2-SignupProfile)에만 쓰는 값. iOS `StartLayout`과 같은 이름과 값이다.
 * DESIGN.md와 14-components.md에 없어서 시안 PNG(2배)에서 잰 값이다. 모음 티켓 #46에 적었다.
 */
object StartLayout {
    /**
     * 마스코트 틀 크기. 스티커 그림은 틀(viewBox 120)의 약 86%(103)를 차지한다.
     * 시안에서 보이는 너비는 스플래시 145(H1, 290px), 로그인 128(App-1, 256px)이다.
     */
    val splashMascot = 170.dp // lint-ui: allow H1 마스코트 틀
    val loginMascot = 149.dp // lint-ui: allow App-1 마스코트 틀

    /** 아래쪽 옅은 언덕 원의 반지름 (H1, App-1). 화면 너비 390에서 가장자리가 75 내려간다 */
    val hillRadius = 291.dp // lint-ui: allow H1·App-1 언덕 반지름

    /** 언덕 꼭대기가 화면 아래에서 떨어진 거리 (H1 560/844, App-1 520/844) */
    val splashHillTop = 284.dp // lint-ui: allow H1 언덕 높이
    val loginHillHeight = 324.dp // lint-ui: allow App-1 언덕 높이

    /** 언덕 색: 주색 위 흰색 20% */
    const val HILL_ALPHA = 0.2f

    /** 소개 아래 안내의 흰색 (App-1) */
    const val INTRO_NOTE_ALPHA = 0.8f

    /** 마스코트와 이름 사이 (H1, App-1) */
    val mascotToTitle = Space.s28

    /** 가입 프로필 아이콘 (A2, 116px) */
    val profileIcon = 58.dp // lint-ui: allow A2 회원 아이콘

    /** 고른 아이콘의 바깥 링 지름. 링이 원에 바로 붙는다 (A2, 126px) */
    val profileIconRing = profileIcon + Strokes.avatarRing * 2

    /** 약관 모두 동의 체크 (A1, 52px) */
    val allAgreeCheck = 26.dp // lint-ui: allow A1 모두 동의 체크

    /** 둥근 체크 안의 체크 표시 (A1, 체크 지름의 60%) */
    const val CHECK_MARK_RATIO = 0.6f

    /** 마스코트 팝 (M13): 0.6 → 1.05 → 1 */
    const val POP_FROM = 0.6f
    const val POP_OVER = 1.05f

    /** 팝 0.5초(Motion.PROGRESS)를 커지는 0.3초와 돌아오는 0.2초로 나눈다 */
    const val POP_RISE = Motion.NORMAL
    const val POP_SETTLE = Motion.FAST

    /** 이름과 소개가 올라오는 거리 (M13 페이드업) */
    val fadeUpOffset = Space.s12
}

/** 앱 이름 `약먹었개`. 스플래시 40/800 (H1), 로그인 34/800 (App-1). 소개 문구는 본문 15/600(`AppType.bodyStrong`)이다. */
object StartFont {
    val splashBrand: TextStyle = AppType.largeTitle.copy(fontSize = 40.sp) // lint-ui: allow H1 앱 이름 40/800
    val loginBrand: TextStyle = AppType.largeTitle.copy(fontSize = 34.sp) // lint-ui: allow App-1 앱 이름 34/800
}
