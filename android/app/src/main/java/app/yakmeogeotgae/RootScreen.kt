package app.yakmeogeotgae

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppTabBar
import app.yakmeogeotgae.core.designsystem.component.LocalRecordingDisabled
import app.yakmeogeotgae.core.designsystem.component.OfflineBanner

/** 로그인한 뒤의 뿌리 화면. 켜진 탭의 화면 하나만 그린다. iOS `RootView`와 같다. */
@Composable
fun RootScreen(
    today: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    initialTab: AppTab = AppTab.Today,
    familyTab: @Composable (Modifier) -> Unit = { TabPlaceholder(it) },
    medicationTab: @Composable (Modifier) -> Unit = { TabPlaceholder(it) },
    historyTab: @Composable (Modifier) -> Unit = { TabPlaceholder(it) },
    requestedTab: AppTab? = null,
    onRequestedTabShown: () -> Unit = {},
    onSelectTab: (AppTab) -> Unit = {},
    isOffline: Boolean = LocalRecordingDisabled.current,
) {
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    // 다른 탭의 화면을 열 때 그 탭을 켠다(#66: 반려동물의 먹는 약 → 약 탭)
    LaunchedEffect(requestedTab) {
        if (requestedTab != null) {
            selectedTab = requestedTab
            onRequestedTabShown()
        }
    }
    val items = AppTab.items()
    Scaffold(
        modifier = modifier,
        containerColor = YakTheme.colors.page,
        bottomBar = {
            Column {
                if (isOffline) OfflineBanner(stringResource(R.string.offline_banner))
                AppTabBar(items = items, selected = selectedTab, onSelect = {
                    selectedTab = it
                    onSelectTab(it)
                })
            }
        },
    ) { innerPadding ->
        val tabModifier = Modifier.padding(innerPadding)
        when (selectedTab) {
            // 오늘 화면은 상태 바 뒤까지 스스로 그린다. 아래만 비운다.
            AppTab.Today -> {
                val direction = LocalLayoutDirection.current
                today(
                    Modifier.padding(
                        start = innerPadding.calculateStartPadding(direction),
                        end = innerPadding.calculateEndPadding(direction),
                        bottom = innerPadding.calculateBottomPadding(),
                    ),
                )
            }
            AppTab.Medication -> medicationTab(tabModifier)
            AppTab.History -> historyTab(tabModifier)
            AppTab.Family -> familyTab(tabModifier)
        }
    }
}

/** 프리뷰의 탭 자리. 앱에서는 `FamilyTabHost`가 오늘, 약, 기록, 가족 탭 화면을 넣는다. */
@Composable
private fun TabPlaceholder(modifier: Modifier) {
    Box(modifier.fillMaxSize().background(YakTheme.colors.page))
}

@Preview(name = "화이트")
@Composable
private fun RootScreenLightPreview() {
    YakTheme(darkTheme = false) { RootScreen(today = { TabPlaceholder(it) }) }
}

@Preview(name = "다크")
@Composable
private fun RootScreenDarkPreview() {
    YakTheme(darkTheme = true) { RootScreen(today = { TabPlaceholder(it) }) }
}
