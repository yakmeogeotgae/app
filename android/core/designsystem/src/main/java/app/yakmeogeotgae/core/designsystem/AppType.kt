// 약먹었개 글자 토큰 (DESIGN.md v1.1 글자 표, 14-components.md)
// 글꼴: Pretendard 500·600·700·800. dev-kit/fonts 의 파일을 res/font 에 이름을 바꿔 넣어요.
//   Pretendard-Medium.otf    -> pretendard_medium.otf
//   Pretendard-SemiBold.otf  -> pretendard_semibold.otf
//   Pretendard-Bold.otf      -> pretendard_bold.otf
//   Pretendard-ExtraBold.otf -> pretendard_extrabold.otf
// 숫자는 늘 고정폭(tnum). 크기는 sp라 휴대폰 글자 크기를 따라 커져요. 커졌을 때 자르지 말고 줄을 바꿔요.

package app.yakmeogeotgae.core.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

val Pretendard = FontFamily(
    Font(R.font.pretendard_medium, FontWeight.Medium),       // 500
    Font(R.font.pretendard_semibold, FontWeight.SemiBold),   // 600
    Font(R.font.pretendard_bold, FontWeight.Bold),           // 700
    Font(R.font.pretendard_extrabold, FontWeight.ExtraBold), // 800 (900은 쓰지 않아요)
)

/**
 * 자간: 기본 -1%, 800 제목 -3%, 큰 제목 -4%
 * 한글은 띄어쓰기에서 줄을 바꾼다(iOS와 시안처럼). 구 단위 줄바꿈은 Android 13 이상에서 동작하고, 그 아래는 글자 단위다.
 * (#14에서 앱 사본에 더함. dev-kit 원본에는 없어 모음 티켓에 적었다)
 */
private fun style(size: TextUnit, weight: FontWeight, tracking: Float = -0.01f) = TextStyle(
    fontFamily = Pretendard,
    fontWeight = weight,
    fontSize = size,
    letterSpacing = tracking.em,
    fontFeatureSettings = "tnum",
    lineBreak = LineBreak.Paragraph.copy(wordBreak = LineBreak.WordBreak.Phrase),
    // 구 단위 줄바꿈은 글자의 언어가 한국어일 때만 듣는다. 앱 글자는 모두 한국어라 기기 언어와 상관없이 정한다.
    localeList = LocaleList("ko-KR"),
)

object AppType {
    // 제목
    val largeTitle = style(26.sp, FontWeight.ExtraBold, -0.04f)        // PageTitle
    val todayHeadline = style(28.sp, FontWeight.ExtraBold, -0.03f)     // 오늘 3/6 챙겼어요
    val todayHeadlineCard = style(26.sp, FontWeight.ExtraBold, -0.03f) // 다크 카드 안
    val errorTitle = style(22.sp, FontWeight.ExtraBold, -0.03f)
    val sheetTitle = style(19.sp, FontWeight.ExtraBold, -0.03f)        // 시트·다이얼로그 제목, 오늘 가족 이름
    val sectionTitle = style(17.sp, FontWeight.ExtraBold, -0.03f)
    val emptyTitle = style(16.sp, FontWeight.ExtraBold, -0.03f)
    val topBarTitle = style(16.5.sp, FontWeight.Bold)

    // 목록
    val listTitle = style(17.sp, FontWeight.Bold)        // DoseRow 약 이름
    val rowTitle = style(16.sp, FontWeight.Bold)         // ListRow 제목
    val timeHeader = style(14.sp, FontWeight.Bold)

    // 본문
    val body = style(15.sp, FontWeight.Medium)
    val bodyStrong = style(15.sp, FontWeight.SemiBold)
    val dialogBody = style(14.5.sp, FontWeight.Medium)
    val sub14 = style(14.sp, FontWeight.Medium)          // DoseRow 보조 줄
    val sub13_5 = style(13.5.sp, FontWeight.Medium)      // ListRow 보조, 칩
    val banner = style(13.5.sp, FontWeight.SemiBold)
    val sub13 = style(13.sp, FontWeight.Medium)
    val label = style(13.sp, FontWeight.Bold)            // 입력 칸 위 라벨
    val waitNote = style(13.sp, FontWeight.SemiBold)     // `오후 9:00부터 기록할 수 있어요`
    val note12_5 = style(12.5.sp, FontWeight.SemiBold)   // 시각 머리글 오른쪽 안내
    val caption = style(12.sp, FontWeight.Medium)        // 글자 수, 시각
    val badge = style(12.sp, FontWeight.Bold)
    val topBarSub = style(11.5.sp, FontWeight.Medium)
    val tabOn = style(11.sp, FontWeight.Bold)
    val tabOff = style(11.sp, FontWeight.Medium)

    // 버튼·입력
    val button = style(16.sp, FontWeight.Bold)           // large
    val buttonInline = style(15.sp, FontWeight.Bold)     // 줄 안 먹였어요
    val buttonSmall = style(14.sp, FontWeight.Bold)
    val toast = style(14.sp, FontWeight.Bold)
    val field = style(16.sp, FontWeight.SemiBold)
    val code = style(24.sp, FontWeight.ExtraBold, 0f)
}
