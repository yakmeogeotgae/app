package app.yakmeogeotgae.core.designsystem.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppCard
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogCard
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppDialogIcon
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.AppToast
import app.yakmeogeotgae.core.designsystem.component.AppToastAction
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ListRow
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.designsystem.component.PetAvatar
import app.yakmeogeotgae.core.designsystem.component.SectionTitle
import app.yakmeogeotgae.core.designsystem.component.StatusBadge
import app.yakmeogeotgae.core.designsystem.component.StatusBadgeKind
import app.yakmeogeotgae.core.designsystem.component.ToastHost
import app.yakmeogeotgae.core.designsystem.component.rememberToastState

/** Z1 다이얼로그를 카드로 늘어놓고, 실제 다이얼로그를 띄워 본다. */
@Composable
internal fun GalleryDialogsPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    var dialog by remember { mutableStateOf<AppDialogContent?>(null) }
    var lastEvent by remember { mutableStateOf("-") }
    val samples = remember { DialogSamples.all() }
    LaunchedEffect(Unit) { if (launch.opensOverlay) dialog = DialogSamples.cancelRecord { lastEvent = it } }
    GalleryScaffold("다이얼로그", launch, onBack) {
        AppButton("다이얼로그 열기", { dialog = DialogSamples.cancelRecord { lastEvent = it } }, kind = ButtonKind.Dark)
        Text(lastEvent, style = AppType.caption, color = YakTheme.colors.hint, modifier = Modifier.testTag("GalleryLastEvent"))
        samples.forEach { sample -> AppDialogCard(sample, onButton = {}) }
    }
    AppDialog(dialog, onDismiss = { dialog = null })
}

private object DialogSamples {
    fun cancelRecord(record: (String) -> Unit) =
        AppDialogContent(
            title = "기록을 취소할까요?",
            message = "콩이 심장약 1정 (오전 8:00) 기록을 지워요. 가족에게 기록이 취소됐다고 알려요.",
            actions =
                AppDialogActions.Pair(
                    cancel = AppDialogButton("그만두기", ButtonKind.Secondary) { record("cancel") },
                    confirm = AppDialogButton("기록 취소", ButtonKind.Dark) { record("confirm") },
                ),
        )

    fun all() =
        listOf(
            cancelRecord {},
            AppDialogContent(
                title = "취소하면 놓침이 돼요",
                message = "예정 시각에서 1시간이 지났어요. 취소한 뒤 밤 12시 전까지는 다시 기록하거나 건너뛸 수 있어요.",
                actions =
                    AppDialogActions.Pair(
                        AppDialogButton("그만두기", ButtonKind.Secondary),
                        AppDialogButton("기록 취소", ButtonKind.Dark),
                    ),
            ),
            AppDialogContent(
                title = "이미 누나가 기록했어요",
                message = "오후 8:09에 먹였다고 남겼어요. 두 번 먹이지 않게 확인해 주세요.",
                actions = AppDialogActions.Single(AppDialogButton("확인", ButtonKind.Primary)),
                icon = AppDialogIcon.Member(MemberIcon.Sun),
            ),
            AppDialogContent(
                title = "기록할 수 있는 시간이 지났어요",
                message = "어제 약은 밤 12시까지만 기록할 수 있어요. 화면을 새로 불러올게요.",
                actions = AppDialogActions.Single(AppDialogButton("확인", ButtonKind.Primary)),
                icon = AppDialogIcon.Symbol(AppIcons.clock),
            ),
            AppDialogContent(
                title = "콩이를 삭제할까요?",
                message = "잘못 등록한 반려동물을 지워요. 걸어 둔 처방도 함께 지워지고 되돌릴 수 없어요.",
                actions =
                    AppDialogActions.Pair(
                        AppDialogButton("그만두기", ButtonKind.Secondary),
                        AppDialogButton("삭제", ButtonKind.DangerSolid),
                    ),
                icon = AppDialogIcon.Pet(PetIcon.Dog1),
            ),
        )
}

/** Z4 토스트를 늘어놓고, 실제 토스트를 띄워 본다. */
@Composable
internal fun GalleryToastsPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    val toast = rememberToastState()
    var undone by remember { mutableIntStateOf(0) }
    val showUndo = {
        toast.show(
            AppToastItem(AppIcons.check, "콩이 심장약을 먹였어요. 가족에게 알렸어요", AppToastAction("되돌리기", isUndo = true) { undone++ }),
        )
    }
    val samples = remember { toastSamples() }
    LaunchedEffect(Unit) { if (launch.opensOverlay) showUndo() }
    ToastHost(toast) {
        GalleryScaffold("토스트 (Z4)", launch, onBack) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
                AppButton("되돌리기 토스트", showUndo, size = ButtonSize.Small, modifier = Modifier.weight(1f))
                AppButton(
                    "새 토스트로 바꾸기",
                    { toast.show(AppToastItem(AppIcons.copy, "초대 코드를 복사했어요")) },
                    kind = ButtonKind.Dark,
                    size = ButtonSize.Small,
                    modifier = Modifier.weight(1f),
                )
            }
            Text("undo $undone", style = AppType.caption, color = YakTheme.colors.hint, modifier = Modifier.testTag("GalleryUndoCount"))
            samples.forEach { item -> AppToast(item, onAction = {}) }
        }
    }
}

private fun toastSamples() =
    listOf(
        AppToastItem(AppIcons.copy, "초대 코드를 복사했어요"),
        AppToastItem(AppIcons.check, "콩이 심장약을 먹였어요. 가족에게 알렸어요", AppToastAction("되돌리기") {}),
        AppToastItem(AppIcons.check, "오후 7:00 약을 늦게 기록했어요"),
        AppToastItem(AppIcons.skip, "건너뛰었어요. 가족에게 알렸어요"),
        AppToastItem(AppIcons.undo, "기록을 취소했어요"),
        AppToastItem(AppIcons.send, "누나, 엄마에게 잔소리를 보냈어요"),
        AppToastItem(AppIcons.hourglass, "엄마에게 보냈어요. 아빠는 6분 뒤에 보낼 수 있어요"),
        AppToastItem(AppIcons.clock, "오후 9:00부터 기록할 수 있어요"),
        AppToastItem(AppIcons.cloudOff, "인터넷 연결을 확인해 주세요", AppToastAction("다시 시도") {}),
    )

/** 앱 바, 제목, 목록 줄, 카드, 시트, 아래 고정 행동 */
@Composable
internal fun GalleryFramesPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    var isSheetPresented by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (launch.opensOverlay) isSheetPresented = true }
    val colors = YakTheme.colors
    Box(Modifier.fillMaxSize()) {
        GalleryScaffold("틀", launch, onBack, background = colors.page) {
            AppTopBar(title = "약 등록", actionTitle = "저장")
            AppTopBar(title = "콩이 심장약", subtitle = "매일 오전 8:00", leading = AppTopBarLeading.Close)
            PageTitle("함께 돌볼 가족을 만들어요", message = "가족을 만들거나 초대 코드로 참여해요.")
            SectionTitle("반려동물", trailing = "2마리")
            Column {
                ListRow(title = "콩이", subtitle = "강아지 · 약 2개", onClick = {}, leading = { PetAvatar(PetIcon.Dog1) })
                ListRow(
                    title = "누나",
                    subtitle = "가족장",
                    onClick = {},
                    leading = { MemberAvatar(MemberIcon.Sun, Sizes.petAvatarRow) },
                    trailing = { StatusBadge("가족장", StatusBadgeKind.Accent, icon = AppIcons.crown) },
                )
                ListRow(
                    title = "로그아웃",
                    onClick = {},
                    showsChevron = false,
                    showsDivider = false,
                    leading = { Icon(painterResource(AppIcons.logout), null, tint = colors.sub, modifier = Modifier.size(Sizes.icon)) },
                )
            }
            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s8)) {
                    SectionTitle("가족을 초대해요")
                    Text("코드를 만들면 24시간 동안 여러 명이 같은 코드로 참여할 수 있어요.", style = AppType.sub13_5, color = colors.sub)
                }
            }
            // 아래 고정 행동에 가리지 않게 자리를 둔다.
            Box(Modifier.size(Sizes.buttonLarge + Space.s28))
        }
        BottomCTA(Modifier.align(Alignment.BottomCenter)) {
            AppButton("시트 열기", { isSheetPresented = true })
        }
    }
    AppSheet(isPresented = isSheetPresented, onDismiss = { isSheetPresented = false }) {
        Column(Modifier.testTag("GallerySheet"), verticalArrangement = Arrangement.spacedBy(Space.s12)) {
            Text("이번 약을 건너뛸까요?", style = AppType.sheetTitle, color = colors.text)
            Text("건너뛰면 놓침으로 보지 않고, 가족에게 알려요.", style = AppType.body, color = colors.sub)
            ListRow(title = "병원에서 쉬래요", onClick = {}, showsChevron = false)
            AppButton("건너뛰기", { isSheetPresented = false }, kind = ButtonKind.Dark)
        }
    }
}

@Preview(name = "화이트")
@Composable
private fun GalleryDialogsLightPreview() {
    YakTheme(darkTheme = false) { GalleryDialogsPage(GalleryLaunch()) {} }
}

@Preview(name = "다크")
@Composable
private fun GalleryToastsDarkPreview() {
    YakTheme(darkTheme = true) { GalleryToastsPage(GalleryLaunch()) {} }
}
