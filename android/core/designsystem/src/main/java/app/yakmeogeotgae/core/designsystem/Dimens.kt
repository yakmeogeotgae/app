// 약먹었개 간격·모서리·크기 토큰 (14-components.md 0절)
// 단위는 dp (시안의 px와 같아요). 이 파일에 없는 값은 새로 만들지 말고 먼저 물어봐요.

package app.yakmeogeotgae.core.designsystem

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

object Space {
    val s4 = 4.dp
    val s6 = 6.dp
    val s8 = 8.dp
    val s10 = 10.dp
    val s12 = 12.dp
    val s14 = 14.dp
    val s16 = 16.dp
    val s20 = 20.dp
    val s24 = 24.dp
    val s28 = 28.dp

    /** 화면 좌우 여백 */
    val screen = 20.dp
    /** 목록 줄 위아래 */
    val rowVertical = 13.dp
}

object Radius {
    val doseButton = 12.dp   // 줄 안 먹였어요 버튼
    val field = 14.dp        // 입력, 배너, 작은 버튼, 세그먼트, 코드 칸
    val button = 16.dp       // 주요 버튼, 토스트, DoneFold
    val card = 20.dp
    val dialog = 24.dp
    val todayCard = 26.dp    // 오늘 머리 영역 시트·카드
    val sheet = 28.dp
}

object AppShapes {
    val chip: Shape = CircleShape            // 칩·배지 (끝까지 둥글게)
    val doseButton = RoundedCornerShape(Radius.doseButton)
    val field = RoundedCornerShape(Radius.field)
    val button = RoundedCornerShape(Radius.button)
    val card = RoundedCornerShape(Radius.card)
    val dialog = RoundedCornerShape(Radius.dialog)
    val todayCard = RoundedCornerShape(Radius.todayCard)
    val sheet = RoundedCornerShape(topStart = Radius.sheet, topEnd = Radius.sheet)
}

object Sizes {
    val touch = 44.dp            // 누를 곳 최소
    val buttonLarge = 54.dp
    val buttonSmall = 40.dp
    val field = 54.dp
    val fieldMultiline = 96.dp
    val codeCell = 58.dp
    val topBar = 48.dp
    val petAvatarRow = 44.dp
    val mascotHeader = 128.dp
    val mascotEmpty = 64.dp
    val mascotError = 110.dp
    val icon = 24.dp
    val iconButton = 18.dp       // 버튼 안 아이콘
    val iconTab = 23.dp
    val iconBadge = 12.dp
    val check = 22.dp            // 체크·라디오
    val progressBar = 8.dp
    val sheetHandle = DpSize(40.dp, 5.dp)
    val toastAboveTabBar = 104.dp
}

object Strokes {
    val outline = 1.5.dp         // outline 버튼, 포커스, 오류, 켜진 칩
    val card = 1.dp
    val avatarRing = 2.5.dp
    val checkOff = 2.dp
}

/** 시트·다이얼로그·토스트에만 쓰는 그림자 한 단계 */
fun Modifier.appShadow(shape: Shape, colors: AppColors): Modifier =
    this.shadow(elevation = 16.dp, shape = shape, ambientColor = colors.shadow, spotColor = colors.shadow)
