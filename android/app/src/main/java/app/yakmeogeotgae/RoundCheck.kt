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
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.feature.start.StartLayout

/** A1과 G6의 둥근 체크. 켜짐 accent 원 + 흰 체크, 꺼짐 line 2 테두리. 장식이라 읽지 않는다(줄이 상태를 읽는다). */
@Composable
fun RoundCheck(
    isOn: Boolean,
    size: Dp,
) {
    val colors = YakTheme.colors
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (isOn) {
            Canvas(Modifier.size(size)) { drawCircle(colors.accent) }
            Icon(
                painter = painterResource(AppIcons.check),
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(size * StartLayout.CHECK_MARK_RATIO),
            )
        } else {
            Canvas(Modifier.size(size)) {
                val stroke = Strokes.checkOff.toPx()
                drawCircle(colors.line, radius = (this.size.minDimension - stroke) / 2, style = Stroke(stroke))
            }
        }
    }
}
