package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.R as DesignR

/** `저장하지 못했어요`(10-exceptions 7절). 왼쪽 닫기, 오른쪽 다시 시도. 가족 시작 화면들이 함께 쓴다. */
@Composable
fun SaveFailureDialog(
    shows: Boolean,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
) {
    val title = stringResource(R.string.save_failed_title)
    val message = stringResource(R.string.save_failed_message)
    val close = stringResource(DesignR.string.common_close)
    val retry = stringResource(R.string.common_retry)
    val currentRetry by rememberUpdatedState(onRetry)
    val dialog =
        remember(shows, title, message, close, retry) {
            if (!shows) {
                null
            } else {
                AppDialogContent(
                    title = title,
                    message = message,
                    actions =
                        AppDialogActions.Pair(
                            cancel = AppDialogButton(close, ButtonKind.Secondary),
                            confirm = AppDialogButton(retry, ButtonKind.Primary) { currentRetry() },
                        ),
                )
            }
        }
    AppDialog(content = dialog, onDismiss = onDismiss)
}
