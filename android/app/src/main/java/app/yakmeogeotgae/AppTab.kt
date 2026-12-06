package app.yakmeogeotgae

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalResources
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.component.AppTabBarItem

/** 하단 탭 4개 (docs/04-native-spec.md 6절). 순서는 왼쪽부터다. 이름과 순서는 iOS `AppTab`과 같다. */
enum class AppTab(
    @param:StringRes val titleRes: Int,
    @param:DrawableRes val icon: Int,
) {
    Today(R.string.tab_today, AppIcons.clock),
    Medication(R.string.tab_medication, AppIcons.pill),
    History(R.string.tab_history, AppIcons.cal),
    Family(R.string.tab_family, AppIcons.users),
    ;

    companion object {
        /** 탭 바에 넘길 값. iOS `AppTab.items`와 같다. 언어가 바뀌면 다시 만든다. */
        @Composable
        fun items(): List<AppTabBarItem<AppTab>> {
            val resources = LocalResources.current
            return remember(resources) {
                entries.map { AppTabBarItem(id = it, title = resources.getString(it.titleRes), icon = it.icon) }
            }
        }
    }
}
