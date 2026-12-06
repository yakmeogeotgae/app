package app.yakmeogeotgae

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
import app.yakmeogeotgae.feature.family.FamilyScreen
import app.yakmeogeotgae.feature.history.HistoryScreen
import app.yakmeogeotgae.feature.medication.MedicationListScreen
import app.yakmeogeotgae.feature.today.TodayScreen

/** 로그인한 뒤의 뿌리 화면. 켜진 탭의 화면 하나만 그린다. iOS `RootView`와 같다. */
@Composable
fun RootScreen(
    familyName: String,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Today) }
    val items = AppTab.items()
    Scaffold(
        modifier = modifier,
        containerColor = YakTheme.colors.page,
        bottomBar = { AppTabBar(items = items, selected = selectedTab, onSelect = { selectedTab = it }) },
    ) { innerPadding ->
        TabScreen(tab = selectedTab, familyName = familyName, onFamilyTap = onFamilyTap, modifier = Modifier.padding(innerPadding))
    }
}

@Composable
private fun TabScreen(
    tab: AppTab,
    familyName: String,
    onFamilyTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (tab) {
        AppTab.Today -> TodayScreen(familyName = familyName, onFamilyTap = onFamilyTap, modifier = modifier)
        AppTab.Medication -> MedicationListScreen(modifier)
        AppTab.History -> HistoryScreen(modifier)
        AppTab.Family -> FamilyScreen(modifier)
    }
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
