package app.yakmeogeotgae.core.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ButtonWidth
import app.yakmeogeotgae.core.designsystem.component.ChoiceChip
import app.yakmeogeotgae.core.designsystem.component.InfoBanner
import app.yakmeogeotgae.core.designsystem.component.InfoBannerKind
import app.yakmeogeotgae.core.designsystem.component.Segmented
import app.yakmeogeotgae.core.designsystem.component.SegmentedItem
import app.yakmeogeotgae.core.designsystem.component.StatusBadge
import app.yakmeogeotgae.core.designsystem.component.StatusBadgeKind

@Composable
internal fun GalleryButtonsPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    GalleryScaffold("버튼", launch, onBack, background = YakTheme.colors.page) {
        GalleryCaption("large · fill")
        ButtonKind.entries.forEach { kind ->
            AppButton(text = buttonTitle(kind), onClick = {}, kind = kind, icon = buttonIcon(kind))
        }
        GalleryCaption("small · hug · icon · disabled")
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
            AppButton("다시 시도", {}, kind = ButtonKind.Secondary, size = ButtonSize.Small, width = ButtonWidth.Hug, icon = AppIcons.refresh)
            AppButton("약 등록하기", {}, kind = ButtonKind.Tint, size = ButtonSize.Small, width = ButtonWidth.Hug)
            AppButton("꺼짐", {}, size = ButtonSize.Small, width = ButtonWidth.Hug, enabled = false)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
            AppButton("그만두기", {}, kind = ButtonKind.Secondary, size = ButtonSize.Small, modifier = Modifier.weight(1f))
            AppButton("기록 취소", {}, kind = ButtonKind.Dark, size = ButtonSize.Small, modifier = Modifier.weight(1f))
        }
        AppButton("동의하고 계속하기", {}, enabled = false)
    }
}

private fun buttonTitle(kind: ButtonKind): String =
    when (kind) {
        ButtonKind.Primary -> "먹였어요"
        ButtonKind.Secondary -> "그만두기"
        ButtonKind.Tint -> "약 등록하기"
        ButtonKind.Dark -> "건너뛰기"
        ButtonKind.Danger -> "처방 끝내기"
        ButtonKind.DangerSolid -> "내보내기"
        ButtonKind.Outline -> "다른 코드 입력하기"
        ButtonKind.Ghost -> "나중에 할게요"
        ButtonKind.Kakao -> "카카오로 시작하기"
        ButtonKind.Apple -> "Apple로 시작하기"
    }

private fun buttonIcon(kind: ButtonKind): Int? =
    when (kind) {
        ButtonKind.Kakao -> AppIcons.kakao
        ButtonKind.Apple -> AppIcons.apple
        else -> null
    }

@Composable
internal fun GalleryStatusPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    var chip by remember { mutableIntStateOf(1) }
    var segment by remember { mutableIntStateOf(0) }
    val segments = remember { listOf(SegmentedItem(0, "매일"), SegmentedItem(1, "요일마다"), SegmentedItem(2, "며칠마다")) }
    GalleryScaffold("상태", launch, onBack, background = YakTheme.colors.page) {
        GalleryCaption("StatusBadge")
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s6)) {
            StatusBadge("먹임", StatusBadgeKind.Done, icon = AppIcons.check)
            StatusBadge("놓침", StatusBadgeKind.Miss)
            StatusBadge("건너뜀", StatusBadgeKind.Skip, icon = AppIcons.skip)
            StatusBadge("탈퇴", StatusBadgeKind.Neutral)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s6)) {
            StatusBadge("가족장", StatusBadgeKind.Accent, icon = AppIcons.crown)
            StatusBadge("안내", StatusBadgeKind.Info, icon = AppIcons.info)
            StatusBadge("12분 남았어요", StatusBadgeKind.Warn, icon = AppIcons.hourglass)
        }
        GalleryCaption("InfoBanner")
        InfoBanner("시각과 반복을 바꾸면 내일부터 적용돼요.", InfoBannerKind.Info, AppIcons.info)
        InfoBanner(
            "고른 사람이 모두 10분 안에 이미 잔소리를 받았어요. 아빠는 6분 뒤, 누나는 4분 뒤에 보낼 수 있어요.",
            InfoBannerKind.Warn,
            AppIcons.hourglass,
        )
        InfoBanner("오후 7:00 약 1개를 놓쳤어요. 먹였다면 밤 12시 전까지 기록해 주세요.", InfoBannerKind.Miss, AppIcons.warn)
        InfoBanner("콩이는 오늘 심장약을 이미 먹였어요.", InfoBannerKind.Accent, AppIcons.pill, actionTitle = "보기", onAction = {})
        InfoBanner("기록이 있어서 처방을 삭제할 수는 없어요", InfoBannerKind.Neutral, AppIcons.lock)
        GalleryCaption("ChoiceChip")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s8)) {
            listOf("지금 (오후 8:10)", "예정 시각 (오후 7:00)").forEachIndexed { index, title ->
                ChoiceChip(title, chip == index, { chip = index }, Modifier.testTag("GalleryChip$index"))
            }
        }
        GalleryCaption("Segmented")
        Segmented(segments, segment, { segment = it })
    }
}

@Preview(name = "화이트")
@Composable
private fun GalleryButtonsLightPreview() {
    YakTheme(darkTheme = false) { GalleryButtonsPage(GalleryLaunch()) {} }
}

@Preview(name = "다크")
@Composable
private fun GalleryStatusDarkPreview() {
    YakTheme(darkTheme = true) { GalleryStatusPage(GalleryLaunch()) {} }
}
