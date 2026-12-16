package app.yakmeogeotgae

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.component.AppToastAction
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.LocalToastState

/** 관리 실패 토스트(10-exceptions 7절). [id]가 새로 오면 띄우고 [onShown]으로 알린다. */
@Composable
fun OfflineRetryToast(
    id: Long?,
    onShown: (Long) -> Unit,
    onRetry: () -> Unit,
) {
    val toastState = LocalToastState.current
    val message = stringResource(R.string.error_offline_toast)
    val retry = stringResource(R.string.common_retry)
    val currentRetry by rememberUpdatedState(onRetry)
    val currentShown by rememberUpdatedState(onShown)
    LaunchedEffect(id) {
        val shown = id ?: return@LaunchedEffect
        toastState?.show(AppToastItem(AppIcons.cloudOff, message, AppToastAction(retry) { currentRetry() }))
        currentShown(shown)
    }
}
