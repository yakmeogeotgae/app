package app.yakmeogeotgae.core.designsystem.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.ListRow

/** 갤러리의 쪽. 이름은 실행 인자 `gallery`와 스크린샷 이름(`Gallery-<이름>`)에 쓴다. iOS `GalleryPage`와 같다. */
enum class GalleryPage(
    val title: String,
) {
    Today("오늘 (App-2-Home)"),
    DoseRow("복용 줄 상태 7개"),
    Buttons("버튼"),
    Status("배지, 배너, 칩, 세그먼트"),
    Inputs("입력 (Z5, Z5b)"),
    Dialogs("다이얼로그 (Z1)"),
    Toasts("토스트 (Z4)"),
    Frames("앱 바, 제목, 목록 줄, 카드, 시트"),
    Images("그림, 빈 상태, 오류 (Z7, Z6b)"),

    /** 앱의 상황을 일으키는 디버그 메뉴. 항목은 앱이 넘긴다 */
    Situations("상황 일으키기"),
    ;

    companion object {
        /** 실행 인자의 쪽 이름을 읽는다. 없거나 모르는 이름이면 null. */
        fun fromName(name: String?): GalleryPage? = entries.firstOrNull { it.name == name }
    }
}

/** `상황` 쪽의 한 줄 */
@Immutable
data class GallerySituation(
    val id: String,
    val title: String,
)

/**
 * 갤러리를 여는 방법 (실행 인자, spec #14 "AI가 정한 것").
 * [startsAtBottom]이면 쪽의 끝에서 열고(`Gallery-<쪽>Bottom`), [opensOverlay]이면 다이얼로그·시트·토스트·코드 오류를 띄운 채 연다.
 */
@Immutable
data class GalleryLaunch(
    val page: GalleryPage? = null,
    val startsAtBottom: Boolean = false,
    val opensOverlay: Boolean = false,
)

/**
 * 부품 갤러리 (05-prompts.md 1-Android). 디버그 빌드에만 있다(`src/debug`).
 * 모든 부품을 쪽마다 띄운다. 화이트·다크·큰 글자는 에뮬레이터 설정으로 바꾼다.
 * 시스템 뒤로 가기는 쪽 → 목록 → 닫기 순서다.
 */
@Composable
fun ComponentGallery(
    onClose: () -> Unit,
    launch: GalleryLaunch = GalleryLaunch(),
    modifier: Modifier = Modifier,
    situations: List<GallerySituation> = emptyList(),
    onSituation: (String) -> Unit = {},
) {
    var page by rememberSaveable { mutableStateOf(launch.page) }
    BackHandler { if (page != null) page = null else onClose() }
    Box(modifier = modifier.fillMaxSize().background(YakTheme.colors.page).testTag("ComponentGallery")) {
        when (val current = page) {
            null -> GalleryList(onOpen = { page = it }, onClose = onClose)
            GalleryPage.Situations ->
                GalleryScaffold(current.title, launch, onBack = { page = null }, background = YakTheme.colors.page) {
                    situations.forEach { situation ->
                        ListRow(title = situation.title, subtitle = situation.id, onClick = { onSituation(situation.id) })
                    }
                }
            else -> GalleryPageContent(current, launch, onBack = { page = null })
        }
    }
}

@Composable
private fun GalleryList(
    onOpen: (GalleryPage) -> Unit,
    onClose: () -> Unit,
) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        AppTopBar(title = "부품 갤러리", leading = AppTopBarLeading.Close, onLeading = onClose)
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = Space.screen),
        ) {
            GalleryPage.entries.forEach { page ->
                ListRow(title = page.title, subtitle = page.name, onClick = { onOpen(page) })
            }
        }
    }
}

@Composable
private fun GalleryPageContent(
    page: GalleryPage,
    launch: GalleryLaunch,
    onBack: () -> Unit,
) {
    when (page) {
        GalleryPage.Today -> GalleryTodayPage(onBack)
        GalleryPage.DoseRow -> GalleryDoseRowPage(launch, onBack)
        GalleryPage.Buttons -> GalleryButtonsPage(launch, onBack)
        GalleryPage.Status -> GalleryStatusPage(launch, onBack)
        GalleryPage.Inputs -> GalleryInputsPage(launch, onBack)
        GalleryPage.Dialogs -> GalleryDialogsPage(launch, onBack)
        GalleryPage.Toasts -> GalleryToastsPage(launch, onBack)
        GalleryPage.Frames -> GalleryFramesPage(launch, onBack)
        GalleryPage.Images -> GalleryImagesPage(launch, onBack)
        GalleryPage.Situations -> Unit
    }
}

/** 쪽의 틀: 앱 바(뒤로) + 스크롤 내용. 바탕은 시안 보드처럼 soft나 page다. */
@Composable
internal fun GalleryScaffold(
    title: String,
    launch: GalleryLaunch,
    onBack: () -> Unit,
    background: Color = YakTheme.colors.soft,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scroll = rememberScrollState()
    if (launch.startsAtBottom) {
        LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    }
    Column(Modifier.fillMaxSize().background(background).statusBarsPadding()) {
        AppTopBar(title = title, onLeading = onBack, modifier = Modifier.background(background))
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .navigationBarsPadding()
                    .padding(start = Space.screen, end = Space.screen, top = Space.s8, bottom = Space.s28),
            verticalArrangement = Arrangement.spacedBy(Space.s16),
            content = content,
        )
    }
}

/** 갤러리에서 부품 묶음 위에 다는 작은 이름 */
@Composable
internal fun GalleryCaption(text: String) {
    Text(text = text, style = AppType.label, color = YakTheme.colors.sub, modifier = Modifier.padding(top = Space.s8))
}

@Preview(name = "화이트")
@Composable
private fun ComponentGalleryLightPreview() {
    YakTheme(darkTheme = false) { ComponentGallery(onClose = {}) }
}

@Preview(name = "다크")
@Composable
private fun ComponentGalleryDarkPreview() {
    YakTheme(darkTheme = true) { ComponentGallery(onClose = {}) }
}
