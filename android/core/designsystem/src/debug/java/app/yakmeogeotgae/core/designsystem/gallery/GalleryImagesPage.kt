package app.yakmeogeotgae.core.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppCard
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ButtonWidth
import app.yakmeogeotgae.core.designsystem.component.EmptyState
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.Mascot
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.component.PawBurst
import app.yakmeogeotgae.core.designsystem.component.PetAvatar

/** 아바타, 마스코트, 빈 상태(Z7), 전체 화면 오류(Z6b), 발도장 */
@Composable
internal fun GalleryImagesPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    var pawCount by remember { mutableIntStateOf(0) }
    val avatar = Sizes.icon + Space.s12
    GalleryScaffold("그림", launch, onBack) {
        GalleryCaption("PetAvatar")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s6)) {
            PetIcon.entries.forEach { PetAvatar(it, size = avatar, selected = it == PetIcon.Cat1) }
        }
        GalleryCaption("MemberAvatar")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s6)) {
            MemberIcon.entries.forEach { MemberAvatar(it, avatar) }
            MemberAvatar(null, avatar)
        }
        GalleryCaption("Mascot")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s6)) {
            MascotMood.entries.forEach { Mascot(it) }
        }
        GalleryCaption("PawBurst")
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box {
                AppButton("먹였어요", { pawCount++ }, size = ButtonSize.Small, width = ButtonWidth.Hug)
                PawBurst(pawCount)
            }
        }

        GalleryCaption("EmptyState")
        AppCard {
            EmptyState(
                title = "오늘은 먹일 약이 없어요",
                message = "약을 등록하고 반려동물에게 걸면 여기에 보여요",
                actionTitle = "약 등록하기",
                onAction = {},
                modifier = Modifier.padding(vertical = Space.s20),
            )
        }
        AppCard {
            EmptyState(
                title = "가족을 초대해 보세요",
                message = "함께 챙기면 놓치는 약이 줄어요",
                actionTitle = "초대 코드 만들기",
                onAction = {},
                modifier = Modifier.padding(vertical = Space.s20),
            )
        }
        AppCard {
            EmptyState("이날은 기록이 없어요", Modifier.padding(vertical = Space.s20), MascotMood.Sleep, "먹일 약이 없던 날이에요")
        }
        AppCard {
            EmptyState("별이 된 아이가 없어요", Modifier.padding(vertical = Space.s20), MascotMood.Sleep)
        }

        GalleryCaption("FullScreenError")
        FullScreenError(
            title = "잠시 문제가 생겼어요",
            message = "오늘 약을 불러오지 못했어요.\n잠시 뒤에 다시 시도해 주세요.",
            retryTitle = "다시 시도",
            onRetry = {},
            modifier = Modifier.clip(AppShapes.card).padding(vertical = Space.s28),
        )
    }
}

@Preview(name = "화이트")
@Composable
private fun GalleryImagesLightPreview() {
    YakTheme(darkTheme = false) { GalleryImagesPage(GalleryLaunch()) {} }
}

@Preview(name = "다크")
@Composable
private fun GalleryImagesDarkPreview() {
    YakTheme(darkTheme = true) { GalleryImagesPage(GalleryLaunch()) {} }
}
