package app.yakmeogeotgae.feature.alerts

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppDialogIcon
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.LocalRecordingDisabled
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.platform.LegalLinks

/** `AlertsViewModel`을 앱의 뿌리에 단다. 오프라인 값, 알림 권한 시트, 다이얼로그다. iOS `SystemAlertsHost`와 같다. */
@Composable
fun SystemAlertsHost(
    viewModel: AlertsViewModel,
    links: LegalLinks,
    storeUrl: String?,
    content: @Composable () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(AlertsAction.CheckNotice)
        onStopOrDispose {}
    }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            viewModel.onAction(AlertsAction.PermissionAnswered)
        }
    LaunchedEffect(state.requestsPermission) {
        if (!state.requestsPermission) return@LaunchedEffect
        viewModel.onAction(AlertsAction.PermissionRequestOpened)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    CompositionLocalProvider(
        LocalRecordingDisabled provides state.isOffline,
        LocalReloadCount provides state.reloadCount,
    ) { content() }
    AppSheet(isPresented = state.showsPermissionSheet, onDismiss = { viewModel.onAction(AlertsAction.ClosePermissionSheet) }) {
        NotificationPermissionSheet(
            onAllow = { viewModel.onAction(AlertsAction.AllowNotifications) },
            onLater = { viewModel.onAction(AlertsAction.ClosePermissionSheet) },
        )
    }
    // 다이얼로그는 따로 뜨는 창이라 덮어 연 화면 위에도 보인다.
    AlertsDialog(state.dialog, links, storeUrl, viewModel::onAction)
}

@Composable
private fun AlertsDialog(
    request: AlertDialogRequest?,
    links: LegalLinks,
    storeUrl: String?,
    onAction: (AlertsAction) -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val open: (String?) -> Unit = { url ->
        if (url != null) {
            try {
                uriHandler.openUri(url)
            } catch (_: IllegalArgumentException) {
                // 열 앱이 없으면 아무것도 하지 않는다
            }
        }
    }
    val content =
        when (val kind = request?.kind) {
            null -> null
            AlertDialogKind.ForceUpdate -> {
                val title = stringResource(R.string.update_title)
                val message = stringResource(R.string.update_message)
                val action = stringResource(R.string.update_action)
                remember(request.id) {
                    AppDialogContent(
                        title,
                        message,
                        AppDialogActions.Single(
                            AppDialogButton(action, ButtonKind.Primary) {
                                open(storeUrl)
                                onAction(AlertsAction.UpdateTapped)
                            },
                        ),
                        icon = AppDialogIcon.AccentSymbol(AppIcons.refresh),
                    )
                }
            }
            AlertDialogKind.SessionExpired -> {
                val title = stringResource(R.string.session_expired_title)
                val message = stringResource(R.string.session_expired_message)
                val action = stringResource(R.string.session_expired_action)
                remember(request.id) {
                    AppDialogContent(
                        title,
                        message,
                        AppDialogActions.Single(AppDialogButton(action, ButtonKind.Primary) { onAction(AlertsAction.LogIn) }),
                    )
                }
            }
            is AlertDialogKind.LoginFailed -> {
                val title = stringResource(R.string.login_failed_title)
                val message =
                    stringResource(
                        if (kind.provider == SocialProvider.KAKAO) {
                            R.string.login_failed_message_kakao
                        } else {
                            R.string.login_failed_message_apple
                        },
                    )
                val ok = stringResource(R.string.common_ok)
                remember(request.id) {
                    AppDialogContent(
                        title,
                        message,
                        AppDialogActions.Single(
                            AppDialogButton(ok, ButtonKind.Primary) { onAction(AlertsAction.CloseLoginFailure) },
                        ),
                    )
                }
            }
            is AlertDialogKind.TermsChanged -> {
                val title = stringResource(R.string.terms_changed_title)
                val day = stringResource(R.string.med_month_day, kind.date.monthValue, kind.date.dayOfMonth)
                val message = stringResource(R.string.terms_changed_message, day)
                val close = stringResource(app.yakmeogeotgae.core.designsystem.R.string.common_close)
                val view = stringResource(R.string.terms_view)
                remember(request.id) {
                    AppDialogContent(
                        title,
                        message,
                        AppDialogActions.Pair(
                            cancel = AppDialogButton(close, ButtonKind.Secondary) { onAction(AlertsAction.CloseTerms) },
                            confirm =
                                AppDialogButton(view, ButtonKind.Primary) {
                                    open(links.terms)
                                    onAction(AlertsAction.CloseTerms)
                                },
                        ),
                    )
                }
            }
            AlertDialogKind.NotificationsOff -> {
                val title = stringResource(R.string.notification_off_title)
                val message = stringResource(R.string.notification_off_message)
                val later = stringResource(R.string.common_later)
                val settings = stringResource(R.string.notification_off_settings)
                remember(request.id) {
                    AppDialogContent(
                        title,
                        message,
                        AppDialogActions.Pair(
                            cancel =
                                AppDialogButton(later, ButtonKind.Secondary) {
                                    onAction(AlertsAction.CloseNotificationsOff)
                                },
                            confirm =
                                AppDialogButton(settings, ButtonKind.Primary) {
                                    try {
                                        context.startActivity(
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
                                        )
                                    } catch (_: ActivityNotFoundException) {
                                        // 설정 화면이 없는 기기에서는 다이얼로그만 닫는다
                                    }
                                    onAction(AlertsAction.CloseNotificationsOff)
                                },
                        ),
                        icon = AppDialogIcon.Symbol(AppIcons.bell),
                    )
                }
            }
        }
    AppDialog(content = content, onDismiss = {})
}
