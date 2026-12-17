package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.R
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/** 앱 바 왼쪽 버튼 */
enum class AppTopBarLeading(
    val icon: Int,
    val label: Int,
) {
    Back(AppIcons.chevL, R.string.common_back),
    Close(AppIcons.x, R.string.common_close),
}

/** 앱 바 오른쪽 글자 행동의 색. 건너뛰기처럼 약한 행동은 sub다(B3-PetRegister `나중에 할게요`). iOS와 같다. */
enum class AppTopBarActionStyle {
    Accent,
    Sub,
}

/**
 * 앱 바 (14-components.md 8절). 기본 `TopAppBar` 대신 직접 그린다.
 * 높이 48, 왼쪽 뒤로·닫기 아이콘 24, 가운데 제목 16.5/700(+부제 11.5), 오른쪽 accent 글자 행동.
 */
@Composable
fun AppTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: AppTopBarLeading? = AppTopBarLeading.Back,
    onLeading: () -> Unit = {},
    actionTitle: String? = null,
    actionStyle: AppTopBarActionStyle = AppTopBarActionStyle.Accent,
    onAction: () -> Unit = {},
    isActionEnabled: Boolean = true,
) {
    val colors = YakTheme.colors
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = Sizes.topBar)
                .background(colors.page)
                .padding(horizontal = Space.s8),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Sizes.touch + Space.s16).semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = title, style = AppType.topBarTitle, color = colors.text, textAlign = TextAlign.Center)
            if (subtitle != null) {
                Text(text = subtitle, style = AppType.topBarSub, color = colors.sub, textAlign = TextAlign.Center)
            }
        }
        if (leading != null) {
            Box(Modifier.align(Alignment.CenterStart)) {
                IconTapTarget(stringResource(leading.label), onLeading) {
                    Icon(painterResource(leading.icon), null, tint = colors.text, modifier = Modifier.size(Sizes.icon))
                }
            }
        }
        if (actionTitle != null) {
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier =
                    Modifier
                        .align(Alignment.CenterEnd)
                        .defaultMinSize(minWidth = Sizes.touch, minHeight = Sizes.touch)
                        .pressScale(interactionSource)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            enabled = isActionEnabled,
                            role = Role.Button,
                            onClick = onAction,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = actionTitle,
                    style = AppType.buttonInline,
                    color =
                        when {
                            // 약한 행동은 꺼져도 색이 같다(G4-MyProfile의 바꾸기 전 `저장`).
                            actionStyle == AppTopBarActionStyle.Sub -> colors.sub
                            !isActionEnabled -> colors.hint
                            else -> colors.accent
                        },
                    // 글자 끝을 화면 여백 20에 맞춘다(바의 안쪽 8 + 12). 시안 B3
                    modifier = Modifier.padding(horizontal = Space.s12),
                )
            }
        }
    }
}

@Composable
private fun AppTopBarPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.background(YakTheme.colors.page)) {
            AppTopBar(title = "약 등록", actionTitle = "저장")
            AppTopBar(title = "콩이 심장약", subtitle = "매일 오전 8:00", leading = AppTopBarLeading.Close)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppTopBarLightPreview() = AppTopBarPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppTopBarDarkPreview() = AppTopBarPreview(darkTheme = true)
