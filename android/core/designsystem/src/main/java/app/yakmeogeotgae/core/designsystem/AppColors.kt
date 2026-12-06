// 약먹었개 색 토큰 (DESIGN.md v1.1)
// 화면에서는 색 값을 직접 쓰지 말고 YakTheme.colors.xxx 만 써요.
// 화이트·다크는 시스템 모드를 따라 YakTheme가 골라 줘요.

package app.yakmeogeotgae.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColors(
    // 면
    val page: Color,
    val surface: Color,
    val soft: Color,
    val field: Color,
    val line: Color,
    val sheet: Color,
    val tab: Color,
    // 글자
    val text: Color,
    val sub: Color,
    val hint: Color,
    // 주색
    val accent: Color,
    val tint: Color,
    val onAccent: Color,
    // 상태 (색만으로 구분하지 말고 아이콘·글자와 함께)
    val done: Color,
    val doneBg: Color,
    val miss: Color,
    val missBg: Color,
    val skip: Color,
    val skipBg: Color,
    val info: Color,
    val infoBg: Color,
    val warn: Color,
    val warnBg: Color,
    // 꺼짐
    val disabled: Color,
    val disabledText: Color,
    // 겹침
    val overlay: Color,
    val toast: Color,
    val toastText: Color,
    // 로그인 버튼
    val kakao: Color,
    val kakaoText: Color,
    val apple: Color,
    val appleText: Color,
    // 시트·다이얼로그·토스트 그림자
    val shadow: Color,
    val isDark: Boolean,
)

val LightAppColors = AppColors(
    page = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    soft = Color(0xFFF5F6F8),
    field = Color(0xFFF5F6F8),
    line = Color(0xFFEDEEF1),
    sheet = Color(0xFFFFFFFF),
    tab = Color(0xFFFFFFFF),
    text = Color(0xFF191B22),
    sub = Color(0xFF7A808C),
    hint = Color(0xFFA3A8B3),
    accent = Color(0xFFFF6B57),
    tint = Color(0xFFFFF0ED),
    onAccent = Color(0xFFFFFFFF),
    done = Color(0xFF14804F),
    doneBg = Color(0xFFE6F6EE),
    miss = Color(0xFFD9402B),
    missBg = Color(0xFFFFE9E5),
    skip = Color(0xFF5E6472),
    skipBg = Color(0xFFEEF0F3),
    info = Color(0xFF3B6FD8),
    infoBg = Color(0xFFEEF3FF),
    warn = Color(0xFFA26100),
    warnBg = Color(0xFFFFF5DF),
    disabled = Color(0xFFE4E6EA),
    disabledText = Color(0xFFA3A8B3),
    overlay = Color(0x80191B22),     // rgba(25,27,34,.5)
    toast = Color(0xFF191B22),
    toastText = Color(0xFFFFFFFF),
    kakao = Color(0xFFFEE500),
    kakaoText = Color(0xFF191600),
    apple = Color(0xFF000000),
    appleText = Color(0xFFFFFFFF),
    shadow = Color(0x24191B22),      // .14
    isDark = false,
)

val DarkAppColors = AppColors(
    page = Color(0xFF17181D),
    surface = Color(0xFF23242B),
    soft = Color(0xFF2E3038),
    field = Color(0xFF2E3038),
    line = Color(0xFF34363F),
    sheet = Color(0xFF23242B),
    tab = Color(0xFF1C1D22),
    text = Color(0xFFF3F4F7),
    sub = Color(0xFFA0A4B2),
    hint = Color(0xFF737889),
    accent = Color(0xFFFF6B57),
    tint = Color(0xFF3A2622),
    onAccent = Color(0xFFFFFFFF),
    done = Color(0xFF4CD08C),
    doneBg = Color(0xFF173A2B),
    miss = Color(0xFFFF7F6B),
    missBg = Color(0xFF40231F),
    skip = Color(0xFFB4B8C4),
    skipBg = Color(0xFF2E3038),
    info = Color(0xFF8DB0FF),
    infoBg = Color(0xFF1F2A44),
    warn = Color(0xFFF2C46B),
    warnBg = Color(0xFF3A3020),
    disabled = Color(0xFF34363F),
    disabledText = Color(0xFF6B7080),
    overlay = Color(0x9E000000),     // rgba(0,0,0,.62)
    toast = Color(0xFFF3F4F7),
    toastText = Color(0xFF191B22),
    kakao = Color(0xFFFEE500),
    kakaoText = Color(0xFF191600),
    apple = Color(0xFFFFFFFF),
    appleText = Color(0xFF000000),
    shadow = Color(0x73000000),      // .45
    isDark = true,
)

/** 회원 아이콘 색 (아이콘 그림 안에 이미 들어 있어요. 따로 그릴 때만 써요) */
object MemberColors {
    val sun = Color(0xFFFFB020)
    val flower = Color(0xFFFF7FA3)
    val leaf = Color(0xFF3DBB7C)
    val cloud = Color(0xFF5B8DEF)
    val star = Color(0xFF9C7CF2)
    val moon = Color(0xFF5A5F73)
    val heart = Color(0xFFFF6B57)
    val drop = Color(0xFF2BB3C0)
}

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
