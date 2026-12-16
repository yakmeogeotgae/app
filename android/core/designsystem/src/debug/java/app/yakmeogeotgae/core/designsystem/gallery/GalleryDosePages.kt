package app.yakmeogeotgae.core.designsystem.gallery

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ButtonWidth
import app.yakmeogeotgae.core.designsystem.component.DoneFold
import app.yakmeogeotgae.core.designsystem.component.DoseRow
import app.yakmeogeotgae.core.designsystem.component.DoseRowItem
import app.yakmeogeotgae.core.designsystem.component.DoseRowState
import app.yakmeogeotgae.core.designsystem.component.TimeHeader
import app.yakmeogeotgae.core.designsystem.component.TodayHeader

/** App-2-Home의 탭 바 위 부분을 부품으로 다시 그린 쪽 */
@Composable
internal fun GalleryTodayPage(onBack: () -> Unit) {
    val colors = YakTheme.colors
    val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // 화이트는 coral 면 위라 상태 바 아이콘을 밝게 한다(android/CLAUDE.md). 쪽을 떠나면 되돌린다.
    val view = LocalView.current
    val coral = !colors.isDark
    DisposableEffect(view, coral) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = !coral && before == true
        onDispose { if (before != null) controller.isAppearanceLightStatusBars = before }
    }
    Box(Modifier.fillMaxSize().background(colors.page)) {
        // 화이트의 accent 면이 상태 바 뒤까지 올라간다(App-2-Home). 화면(#21의 Android 짝)도 같게 한다.
        Box(
            Modifier
                .fillMaxWidth()
                .height(statusBar + Sizes.mascotHeader)
                .background(if (colors.isDark) colors.page else colors.accent),
        )
        Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
            TodayHeader(
                familyName = "콩이네",
                dateText = "12월 4일 금요일",
                countText = "오늘 3/6",
                statusText = "챙겼어요",
                progress = 0.5f,
                mood = MascotMood.Happy,
                onFamilyTap = {},
            )
            Column(Modifier.padding(horizontal = Space.screen)) {
                DoneFold(title = "3개 모두 챙겼어요", detail = "오전 8:00 · 오후 1:00", modifier = Modifier.padding(bottom = Space.s4)) {
                    SampleRow(DoseRowState.Done(MemberIcon.Sun, "누나", "오전 8:02"))
                }
                TimeHeader("오후 7:00", note = "밤 12시까지 늦게 기록할 수 있어요", isMissed = true)
                DoseRow(DoseRowItem("miss", PetIcon.Cat1, "보리", "귀약 3방울", "오후 7:00", DoseRowState.Miss), {}, {}, {})
                TimeHeader("오후 8:00 · 지금")
                SampleRow(DoseRowState.Due)
                TimeHeader("오후 10:00")
                DoseRow(
                    DoseRowItem("wait", PetIcon.Dog1, "콩이", "신장 영양제 2ml", "오후 10:00", DoseRowState.Wait("오후 9:00")),
                    {},
                    {},
                    {},
                )
            }
        }
        AppButton(
            text = "뒤로",
            onClick = onBack,
            kind = ButtonKind.Secondary,
            size = ButtonSize.Small,
            width = ButtonWidth.Hug,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(Space.screen),
        )
    }
}

/** 복용 줄 상태 7개와 누름 확인 */
@Composable
internal fun GalleryDoseRowPage(
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    var lastEvent by remember { mutableStateOf("-") }
    GalleryScaffold("복용 줄", launch, onBack, background = YakTheme.colors.page) {
        GallerySamples.states.forEach { (name, state) ->
            Column {
                TimeHeader(name)
                DoseRow(
                    dose = GallerySamples.item(state, id = name),
                    onTap = { lastEvent = "$name tap" },
                    onGive = { lastEvent = "$name give" },
                    onNudge = { lastEvent = "$name nudge" },
                )
            }
        }
        Text(lastEvent, style = AppType.caption, color = YakTheme.colors.hint, modifier = Modifier.testTag("GalleryLastEvent"))
    }
}

@Composable
internal fun SampleRow(state: DoseRowState) {
    DoseRow(GallerySamples.item(state), {}, {}, {})
}

internal object GallerySamples {
    val states: List<Pair<String, DoseRowState>> =
        listOf(
            "wait" to DoseRowState.Wait("오후 9:00"),
            "ready" to DoseRowState.Ready,
            "due" to DoseRowState.Due,
            "miss" to DoseRowState.Miss,
            "done" to DoseRowState.Done(MemberIcon.Sun, "누나", "오후 8:09"),
            "skip" to DoseRowState.Skip(MemberIcon.Sun, "누나", "오후 8:09", "병원에서 쉬래요"),
            "closed" to DoseRowState.Closed,
        )

    fun item(
        state: DoseRowState,
        id: String = "sample",
    ) = DoseRowItem(id, PetIcon.Dog1, "콩이", "심장약 0.5정", "오후 8:00", state)
}

@Preview(name = "화이트")
@Composable
private fun GalleryTodayLightPreview() {
    YakTheme(darkTheme = false) { GalleryTodayPage {} }
}

@Preview(name = "다크")
@Composable
private fun GalleryDoseRowDarkPreview() {
    YakTheme(darkTheme = true) { GalleryDoseRowPage(GalleryLaunch()) {} }
}
