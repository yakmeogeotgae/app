package app.yakmeogeotgae.core.designsystem.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import app.yakmeogeotgae.core.designsystem.AppColors
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale

/** 버튼 종류 (14-components.md 1절, DESIGN.md 버튼 종류) */
enum class ButtonKind {
    Primary,
    Secondary,
    Tint,
    Dark,
    Danger,
    DangerSolid,
    Outline,
    Ghost,
    Kakao,
    Apple,
    ;

    fun background(c: AppColors): Color =
        when (this) {
            Primary -> c.accent
            Secondary -> c.soft
            Tint -> c.tint
            Dark -> c.text
            Danger -> c.missBg
            DangerSolid -> c.miss
            Outline, Ghost -> Color.Transparent
            Kakao -> c.kakao
            Apple -> c.apple
        }

    fun foreground(c: AppColors): Color =
        when (this) {
            Primary -> c.onAccent
            Secondary, Outline -> c.text
            Tint -> c.accent
            Dark -> c.page
            Danger -> c.miss
            DangerSolid -> c.onAccent
            Ghost -> c.sub
            Kakao -> c.kakaoText
            Apple -> c.appleText
        }

    fun border(c: AppColors): Color? = if (this == Outline) c.line else null
}

enum class ButtonSize(
    val height: Dp,
    val style: TextStyle,
) {
    /** 높이 54, 모서리 16, 16/700 */
    Large(Sizes.buttonLarge, AppType.button),

    /** 높이 40, 모서리 14, 14/700 */
    Small(Sizes.buttonSmall, AppType.buttonSmall),
    ;

    val shape get() = if (this == Large) AppShapes.button else AppShapes.field
}

enum class ButtonWidth {
    /** 꽉 참 (기본) */
    Fill,

    /** 글자에 맞춤 (좌우 16) */
    Hug,
}

/**
 * 버튼 (14-components.md 1절). 누름은 0.96배(`pressScale`)이고 물결은 없다.
 * 보이는 높이가 44보다 낮은 small도 Compose가 누를 곳을 최소 터치 크기까지 넓힌다.
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ButtonKind = ButtonKind.Primary,
    size: ButtonSize = ButtonSize.Large,
    width: ButtonWidth = ButtonWidth.Fill,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val foreground = if (enabled) kind.foreground(colors) else colors.disabledText
    val background = if (enabled) kind.background(colors) else colors.disabled
    val border = kind.border(colors)?.takeIf { enabled }
    Row(
        modifier =
            modifier
                .pressScale(interactionSource)
                .then(if (width == ButtonWidth.Fill) Modifier.fillMaxWidth() else Modifier)
                .defaultMinSize(minHeight = size.height)
                .background(background, size.shape)
                .then(if (border != null) Modifier.border(Strokes.outline, border, size.shape) else Modifier)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClick = onClick,
                ).padding(horizontal = horizontalPadding(size, width), vertical = Space.s8),
        horizontalArrangement = Arrangement.spacedBy(ComponentSize.iconButtonGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = foreground,
                modifier = Modifier.size(Sizes.iconButton),
            )
        }
        Text(text = text, style = size.style, color = foreground, textAlign = TextAlign.Center)
    }
}

@Composable
private fun AppButtonPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(
            modifier =
                Modifier
                    .background(YakTheme.colors.page)
                    .verticalScroll(rememberScrollState())
                    .padding(Space.screen),
            verticalArrangement = Arrangement.spacedBy(Space.s10),
        ) {
            ButtonKind.entries.forEach { AppButton(text = "먹였어요", onClick = {}, kind = it) }
            AppButton(
                text = "다시 시도",
                onClick = {},
                kind = ButtonKind.Secondary,
                size = ButtonSize.Small,
                width = ButtonWidth.Hug,
                icon = AppIcons.refresh,
            )
            AppButton(text = "꺼짐", onClick = {}, enabled = false)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun AppButtonLightPreview() = AppButtonPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun AppButtonDarkPreview() = AppButtonPreview(darkTheme = true)

/**
 * 좌우 여백. 16은 버튼의 값이다(14-components 1절). 꽉 찬 작은 버튼은 둘이 나란히 놓이므로
 * 긴 글자가 줄을 덜 바꾸게 8만 둔다(App-5-Family의 `카카오톡으로 보내기`, iOS와 같다).
 */
private fun horizontalPadding(
    size: ButtonSize,
    width: ButtonWidth,
) = if (size == ButtonSize.Small && width == ButtonWidth.Fill) Space.s8 else Space.s16
