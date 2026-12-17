package app.yakmeogeotgae

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme

/** 약관 모두 동의 체크 (A1, 52px). iOS `StartLayout.allAgreeCheck`와 같은 값이다. */
private val roundCheckSize = 26.dp // lint-ui: allow A1 모두 동의 체크

/** 둥근 체크 안의 체크 표시 (A1, 체크 지름의 60%) */
private const val CHECK_MARK_RATIO = 0.6f

/** A1과 G6의 둥근 체크. 켜짐 accent 원 + 흰 체크, 꺼짐 line 2 테두리. 장식이라 읽지 않는다(줄이 상태를 읽는다). */
@Composable
fun RoundCheck(
    isOn: Boolean,
    size: Dp = roundCheckSize,
) {
    val colors = YakTheme.colors
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (isOn) {
            Canvas(Modifier.size(size)) { drawCircle(colors.accent) }
            Icon(
                painter = painterResource(AppIcons.check),
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(size * CHECK_MARK_RATIO),
            )
        } else {
            Canvas(Modifier.size(size)) {
                val stroke = Strokes.checkOff.toPx()
                drawCircle(colors.line, radius = (this.size.minDimension - stroke) / 2, style = Stroke(stroke))
            }
        }
    }
}
