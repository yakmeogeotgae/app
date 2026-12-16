package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalResources
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.domain.model.BannedMember

/** Z3의 내보내기, 새 코드, 가족 삭제 (10-exceptions 2절). 그만두기는 왼쪽, 확인은 오른쪽이다. */
@Composable
fun FamilyDialogHost(
    dialog: FamilyDialog?,
    onAction: (FamilyAction) -> Unit,
) {
    val resources = LocalResources.current
    val currentOnAction by rememberUpdatedState(onAction)
    val content =
        remember(dialog, resources) {
            dialog?.let {
                val cancel =
                    AppDialogButton(resources.getString(R.string.common_cancel), ButtonKind.Secondary) {
                        currentOnAction(FamilyAction.DismissDialog)
                    }
                when (it) {
                    is FamilyDialog.Kick ->
                        AppDialogContent(
                            title = resources.getString(R.string.kick_title, it.nameObject),
                            message = resources.getString(R.string.kick_message, it.nameTopic, it.familyObject, it.nameSubject),
                            actions =
                                AppDialogActions.Pair(
                                    cancel = cancel,
                                    confirm =
                                        AppDialogButton(resources.getString(R.string.kick_confirm), ButtonKind.DangerSolid) {
                                            currentOnAction(FamilyAction.ConfirmDialog)
                                        },
                                ),
                        )
                    is FamilyDialog.NewCode ->
                        AppDialogContent(
                            title = resources.getString(R.string.family_tab_new_code_title),
                            message = resources.getString(R.string.family_tab_new_code_message, it.codeTopic),
                            actions =
                                AppDialogActions.Pair(
                                    cancel = cancel,
                                    confirm =
                                        AppDialogButton(resources.getString(R.string.family_tab_invite_new), ButtonKind.Primary) {
                                            currentOnAction(FamilyAction.ConfirmDialog)
                                        },
                                ),
                        )
                    is FamilyDialog.Delete ->
                        AppDialogContent(
                            title = resources.getString(R.string.family_delete_title, it.familyObject),
                            message = resources.getString(R.string.family_delete_message),
                            actions =
                                AppDialogActions.Pair(
                                    cancel = cancel,
                                    confirm =
                                        AppDialogButton(resources.getString(R.string.family_delete_confirm), ButtonKind.DangerSolid) {
                                            currentOnAction(FamilyAction.ConfirmDialog)
                                        },
                                ),
                        )
                    FamilyDialog.HasMembers ->
                        AppDialogContent(
                            title = resources.getString(R.string.family_delete_blocked_title),
                            message = resources.getString(R.string.family_delete_blocked_message),
                            actions =
                                AppDialogActions.Single(
                                    AppDialogButton(resources.getString(R.string.common_ok), ButtonKind.Primary) {
                                        currentOnAction(FamilyAction.DismissDialog)
                                    },
                                ),
                        )
                }
            }
        }
    // 버튼마다 뷰모델에 알리고, 뷰모델이 다이얼로그를 지우면 닫힌다. 확인보다 먼저 닫으면 확인할 다이얼로그가 사라진다.
    AppDialog(content = content, onDismiss = {})
}

/** Z3 차단 풀기 (10-exceptions 2절). */
@Composable
fun UnbanDialogHost(
    target: BannedMember?,
    onAction: (BlockedAction) -> Unit,
) {
    val resources = LocalResources.current
    val currentOnAction by rememberUpdatedState(onAction)
    val content =
        remember(target, resources) {
            target?.let {
                AppDialogContent(
                    title = resources.getString(R.string.unban_title, it.nickname.orEmpty()),
                    message = resources.getString(R.string.unban_message),
                    actions =
                        AppDialogActions.Pair(
                            cancel =
                                AppDialogButton(resources.getString(R.string.common_cancel), ButtonKind.Secondary) {
                                    currentOnAction(BlockedAction.DismissDialog)
                                },
                            confirm =
                                AppDialogButton(resources.getString(R.string.blocked_unban), ButtonKind.Primary) {
                                    currentOnAction(BlockedAction.ConfirmUnban)
                                },
                        ),
                )
            }
        }
    AppDialog(content = content, onDismiss = {})
}
