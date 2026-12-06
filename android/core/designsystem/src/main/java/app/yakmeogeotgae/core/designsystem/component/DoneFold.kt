package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentInset
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.R
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion

/**
 * 다 챙긴 시각을 접은 줄 (14-components.md 4절). soft 면, 모서리 16, 안쪽 12×14.
 * 왼쪽 doneBg 원 26에 체크, 제목 14/700, 시각 12 sub, 오른쪽 `펼치기` + 아래 화살표.
 * 누르면 [content]를 아래에 펼친다(`AnimatedVisibility`, 12절). 동작 줄이기면 페이드만 한다.
 */
@Composable
fun DoneFold(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = YakTheme.colors
    val reduceMotion = rememberReduceMotion()
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val toggleText = stringResource(if (isExpanded) R.string.fold_collapse else R.string.fold_expand)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = Sizes.touch)
                    .pressScale(interactionSource)
                    .background(colors.soft, AppShapes.button)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = { isExpanded = !isExpanded },
                    ).semantics(mergeDescendants = true) { stateDescription = toggleText }
                    .padding(ComponentInset.fold),
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(ComponentSize.foldCheck).background(colors.doneBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(AppIcons.check), null, tint = colors.done, modifier = Modifier.size(Sizes.iconButton))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
                Text(text = title, style = AppType.timeHeader, color = colors.text)
                Text(text = detail, style = AppType.caption, color = colors.sub)
            }
            Row(
                modifier = Modifier.clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(Space.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = toggleText, style = AppType.timeHeader, color = colors.sub)
                Icon(
                    painter = painterResource(AppIcons.chevD),
                    contentDescription = null,
                    tint = colors.sub,
                    modifier = Modifier.size(Sizes.iconButton).rotate(if (isExpanded) ComponentSize.HALF_TURN else 0f),
                )
            }
        }
        val spec = Motion.resolve(Motion.enter<androidx.compose.ui.unit.IntSize>(Motion.NORMAL), reduceMotion)
        AnimatedVisibility(
            visible = isExpanded,
            enter = if (reduceMotion) fadeIn(Motion.resolve(Motion.enter(), true)) else fadeIn(Motion.enter()) + expandVertically(spec),
            exit =
                if (reduceMotion) {
                    fadeOut(Motion.resolve(Motion.exit(), true))
                } else {
                    fadeOut(Motion.exit()) +
                        shrinkVertically(Motion.exit())
                },
        ) {
            content()
        }
    }
}

@Composable
private fun DoneFoldPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Box(Modifier.background(YakTheme.colors.page).padding(Space.screen)) {
            DoneFold(title = "3개 모두 챙겼어요", detail = "오전 8:00 · 오후 1:00") {
                Text("펼친 내용", style = AppType.body, color = YakTheme.colors.text, modifier = Modifier.padding(Space.s12))
            }
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun DoneFoldLightPreview() = DoneFoldPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun DoneFoldDarkPreview() = DoneFoldPreview(darkTheme = true)
