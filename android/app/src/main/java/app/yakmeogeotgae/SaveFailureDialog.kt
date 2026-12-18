package app.yakmeogeotgae

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.R as DesignR

/** `저장하지 못했어요`의 값. 왼쪽 닫기, 오른쪽 다시 시도. */
fun saveFailureContent(
    title: String,
    message: String,
    close: String,
    retry: String,
    retryKind: ButtonKind = ButtonKind.Primary,
    onRetry: () -> Unit,
): AppDialogContent =
    AppDialogContent(
        title = title,
        message = message,
        actions =
            AppDialogActions.Pair(
                cancel = AppDialogButton(close, ButtonKind.Secondary),
                confirm = AppDialogButton(retry, retryKind) { onRetry() },
            ),
    )

/** `저장하지 못했어요`(10-exceptions 7절). 가족 화면, 약 화면, 오늘 화면이 함께 쓴다. */
@Composable
fun SaveFailureDialog(
    shows: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    retryKind: ButtonKind = ButtonKind.Primary,
) {
    val title = stringResource(R.string.save_failed_title)
    val message = stringResource(R.string.save_failed_message)
    val close = stringResource(DesignR.string.common_close)
    val retry = stringResource(R.string.common_retry)
    val currentRetry by rememberUpdatedState(onRetry)
    // 다시 시도가 같은 프레임에 다시 실패하면 [shows]가 그대로다. 누를 때마다 새로 만들어야 버튼을 다시 받는다.
    var attempt by remember { mutableIntStateOf(0) }
    val dialog =
        remember(shows, attempt, title, message, close, retry, retryKind) {
            if (!shows) {
                null
            } else {
                saveFailureContent(title, message, close, retry, retryKind) {
                    attempt++
                    currentRetry()
                }
            }
        }
    AppDialog(content = dialog, onDismiss = onDismiss)
}
