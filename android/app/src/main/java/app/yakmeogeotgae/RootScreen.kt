package app.yakmeogeotgae

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppTabBar
import app.yakmeogeotgae.feature.history.HistoryScreen
import app.yakmeogeotgae.feature.medication.MedicationListScreen
import app.yakmeogeotgae.feature.today.TodayScreen

/** 로그인한 뒤의 뿌리 화면. 켜진 탭의 화면 하나만 그린다. iOS `RootView`와 같다. */
@Composable
fun RootScreen(
    familyName: String,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
    initialTab: AppTab = AppTab.Today,
    familyTab: @Composable (Modifier) -> Unit = { FamilyTabPlaceholder(it) },
) {
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }
    val items = AppTab.items()
    Scaffold(
        modifier = modifier,
        containerColor = YakTheme.colors.page,
        bottomBar = { AppTabBar(items = items, selected = selectedTab, onSelect = { selectedTab = it }) },
    ) { innerPadding ->
        val tabModifier = Modifier.padding(innerPadding)
        when (selectedTab) {
            AppTab.Today -> TodayScreen(familyName = familyName, onFamilyTap = onFamilyTap, modifier = tabModifier)
            AppTab.Medication -> MedicationListScreen(tabModifier)
            AppTab.History -> HistoryScreen(tabModifier)
            AppTab.Family -> familyTab(tabModifier)
        }
    }
}

/** 프리뷰의 가족 탭 자리. 앱에서는 `FamilyTabHost`가 가족 탭 화면을 넣는다. */
@Composable
private fun FamilyTabPlaceholder(modifier: Modifier) {
    Box(modifier.fillMaxSize().background(YakTheme.colors.page))
}

@Preview(name = "화이트")
@Composable
private fun RootScreenLightPreview() {
    YakTheme(darkTheme = false) { RootScreen(familyName = "콩이네", onFamilyTap = {}) }
}

@Preview(name = "다크")
@Composable
private fun RootScreenDarkPreview() {
    YakTheme(darkTheme = true) { RootScreen(familyName = "콩이네", onFamilyTap = {}) }
}
