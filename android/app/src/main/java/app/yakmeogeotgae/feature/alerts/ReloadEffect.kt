package app.yakmeogeotgae.feature.alerts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/** 다시 연결되거나 다시 로그인한 횟수(`AlertsUiState.reloadCount`) */
val LocalReloadCount = compositionLocalOf { 0 }

/** 보이는 탭 화면이 값을 다시 읽는다(AC-2, AC-4). 안 보이는 탭은 다시 열 때 읽는다. */
@Composable
fun ReloadEffect(onReload: () -> Unit) {
    val count = LocalReloadCount.current
    var handled by remember { mutableIntStateOf(count) }
    LaunchedEffect(count) {
        if (count == handled) return@LaunchedEffect
        handled = count
        onReload()
    }
}
