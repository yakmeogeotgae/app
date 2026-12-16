package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentMotion
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.Radius
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion

/**
 * 오늘 머리 영역 (14-components.md 3절, App-2-Home).
 * 화이트: 위쪽 accent 면 + 그 아래 page 면이 모서리 26으로 겹쳐 올라온다.
 * 다크: page 배경 + 좌우 16 여백의 accent 카드(모서리 26, 높이 154). `YakTheme.colors.isDark`로 나눈다(12절).
 * 머리글은 두 줄(`오늘 3/6` / `챙겼어요`)이고, 문장과 진행률은 화면의 뷰모델이 정한다.
 * accent 면을 상태 바 뒤까지 올리는 일은 화면이 맡는다.
 */
@Composable
fun TodayHeader(
    familyName: String,
    dateText: String,
    countText: String,
    statusText: String,
    progress: Float,
    mood: MascotMood,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
    familyHint: String? = null,
) {
    val colors = YakTheme.colors
    val clamped = progress.coerceIn(0f, 1f)
    if (colors.isDark) {
        Column(
            modifier = modifier.fillMaxWidth().background(colors.page).padding(bottom = Space.s28),
            verticalArrangement = Arrangement.spacedBy(Space.s12),
        ) {
            FamilyButton(familyName, colors.text, familyHint, onFamilyTap, Modifier.padding(horizontal = Space.screen))
            Box(
                modifier =
                    Modifier
                        .padding(horizontal = Space.s16)
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = ComponentSize.todayCard)
                        .background(colors.accent, AppShapes.todayCard)
                        .padding(horizontal = Space.screen),
                contentAlignment = Alignment.CenterStart,
            ) {
                Summary(dateText, countText, statusText, clamped, mood, AppType.todayHeadlineCard)
            }
        }
    } else {
        val page = colors.page
        Column(
            modifier =
                modifier
                    .fillMaxWidth()
                    .background(colors.accent)
                    .drawBehind {
                        // 아래 page 면이 모서리 26으로 겹쳐 올라온다.
                        val radius = Radius.todayCard.toPx()
                        drawRoundRect(
                            color = page,
                            topLeft =
                                androidx.compose.ui.geometry
                                    .Offset(0f, size.height - radius),
                            size = Size(size.width, radius * 2),
                            cornerRadius = CornerRadius(radius, radius),
                        )
                    }.padding(start = Space.screen, end = Space.screen, bottom = Space.s24 + Radius.todayCard),
            verticalArrangement = Arrangement.spacedBy(Space.s12),
        ) {
            FamilyButton(familyName, colors.onAccent, familyHint, onFamilyTap)
            Summary(dateText, countText, statusText, clamped, mood, AppType.todayHeadline)
        }
    }
}

@Composable
private fun FamilyButton(
    familyName: String,
    color: Color,
    hint: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier =
            modifier
                .defaultMinSize(minHeight = Sizes.touch)
                .pressScale(interactionSource)
                .clickable(interactionSource = interactionSource, indication = null, role = Role.Button, onClick = onClick)
                // 읽어 주는 행동 이름으로 무엇이 열리는지 알린다(iOS accessibilityHint)
                .semantics(mergeDescendants = true) {
                    if (hint != null) {
                        onClick(label = hint) {
                            onClick()
                            true
                        }
                    }
                }.testTag("TodayFamilyName"),
        horizontalArrangement = Arrangement.spacedBy(Space.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = familyName, style = AppType.sheetTitle, color = color)
        Icon(painterResource(AppIcons.chevD), null, tint = color, modifier = Modifier.size(Sizes.iconButton))
    }
}

@Composable
private fun Summary(
    dateText: String,
    countText: String,
    statusText: String,
    progress: Float,
    mood: MascotMood,
    headline: TextStyle,
) {
    val onAccent = YakTheme.colors.onAccent
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Space.s28),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(Space.s4),
        ) {
            Text(text = dateText, style = AppType.timeHeader, color = onAccent)
            Column {
                Swapping(countText, Motion.PROGRESS) { Text(text = it, style = headline, color = onAccent) }
                Swapping(statusText, ComponentMotion.ALL_DONE_FADE) { Text(text = it, style = headline, color = onAccent) }
            }
            ProgressTrack(progress, Modifier.padding(top = Space.s16))
        }
        Swapping(mood, ComponentMotion.ALL_DONE_FADE) { Mascot(it, size = Sizes.mascotHeader, sticker = true) }
    }
}

/** 값이 바뀌면 크로스페이드한다(M1 숫자, M7 다 챙김). */
@Composable
private fun <T> Swapping(
    value: T,
    durationMillis: Int,
    content: @Composable (T) -> Unit,
) {
    Crossfade(
        targetState = value,
        animationSpec = Motion.resolve(Motion.enter(durationMillis), rememberReduceMotion()),
        label = "todayHeader",
    ) { content(it) }
}

/** 진행바. 높이 8, 흰색 30% 바탕. 바뀌면 0.5초에 늘어난다(동작 줄이기면 페이드 길이). */
@Composable
private fun ProgressTrack(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val onAccent = YakTheme.colors.onAccent
    val reduceMotion = rememberReduceMotion()
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = Motion.resolve(Motion.enter(Motion.PROGRESS), reduceMotion),
        label = "progress",
    )
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(Sizes.progressBar)
                .background(onAccent.copy(alpha = ComponentSize.PROGRESS_TRACK_ALPHA), CircleShape)
                .clearAndSetSemantics {}
                .drawBehind {
                    val radius = size.height / 2
                    drawRoundRect(
                        color = onAccent,
                        size = Size(size.width * animated, size.height),
                        cornerRadius = CornerRadius(radius, radius),
                    )
                },
    )
}

@Composable
private fun TodayHeaderPreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.fillMaxSize().background(YakTheme.colors.page)) {
            TodayHeader(
                familyName = "콩이네",
                dateText = "12월 4일 금요일",
                countText = "오늘 3/6",
                statusText = "챙겼어요",
                progress = 0.5f,
                mood = MascotMood.Happy,
                onFamilyTap = {},
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun TodayHeaderLightPreview() = TodayHeaderPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun TodayHeaderDarkPreview() = TodayHeaderPreview(darkTheme = true)
