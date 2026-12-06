package app.yakmeogeotgae.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme

/**
 * 빈 상태 (14-components.md 9절, 10-exceptions-and-copy.md 8절).
 * 마스코트 64 + 제목 16/800 + 설명 13 sub + tint 작은 버튼(선택).
 */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    mood: MascotMood = MascotMood.Happy,
    message: String? = null,
    actionTitle: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = YakTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        Mascot(mood, size = Sizes.mascotEmpty, modifier = Modifier.padding(bottom = Space.s8))
        Text(text = title, style = AppType.emptyTitle, color = colors.text, textAlign = TextAlign.Center)
        if (message != null) {
            Text(text = message, style = AppType.sub13, color = colors.sub, textAlign = TextAlign.Center)
        }
        if (actionTitle != null && onAction != null) {
            AppButton(
                text = actionTitle,
                onClick = onAction,
                kind = ButtonKind.Tint,
                size = ButtonSize.Small,
                width = ButtonWidth.Hug,
                modifier = Modifier.padding(top = Space.s10),
            )
        }
    }
}

/**
 * 전체 화면 오류 (14-components.md 9절, 10-exceptions-and-copy.md 7절, Z6b).
 * 마스코트 sad 110 + 제목 22/800 + 설명 + 다시 시도.
 */
@Composable
fun FullScreenError(
    title: String,
    message: String,
    retryTitle: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.page)
                .padding(horizontal = Space.screen),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s8, Alignment.CenterVertically),
    ) {
        Mascot(MascotMood.Sad, size = Sizes.mascotError, modifier = Modifier.padding(bottom = Space.s8))
        Text(text = title, style = AppType.errorTitle, color = colors.text, textAlign = TextAlign.Center)
        Text(text = message, style = AppType.body, color = colors.sub, textAlign = TextAlign.Center)
        AppButton(
            text = retryTitle,
            onClick = onRetry,
            kind = ButtonKind.Secondary,
            size = ButtonSize.Small,
            width = ButtonWidth.Hug,
            icon = AppIcons.refresh,
            modifier = Modifier.padding(top = Space.s20),
        )
    }
}

@Composable
private fun EmptyStatePreview(darkTheme: Boolean) {
    YakTheme(darkTheme = darkTheme) {
        Column(Modifier.background(YakTheme.colors.page)) {
            EmptyState(
                title = "오늘은 먹일 약이 없어요",
                message = "약을 등록하고 반려동물에게 걸면 여기에 보여요",
                actionTitle = "약 등록하기",
                onAction = {},
            )
            FullScreenError(
                title = "잠시 문제가 생겼어요",
                message = "오늘 약을 불러오지 못했어요.\n잠시 뒤에 다시 시도해 주세요.",
                retryTitle = "다시 시도",
                onRetry = {},
            )
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun EmptyStateLightPreview() = EmptyStatePreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun EmptyStateDarkPreview() = EmptyStatePreview(darkTheme = true)
