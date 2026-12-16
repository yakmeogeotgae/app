package app.yakmeogeotgae.flow

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import app.yakmeogeotgae.feature.settings.MyProfileScreen
import app.yakmeogeotgae.feature.settings.NextLeaderScreen
import app.yakmeogeotgae.feature.settings.SettingsScreen
import app.yakmeogeotgae.feature.settings.WithdrawScreen
import app.yakmeogeotgae.platform.LegalLinks

/**
 * 설정의 이동 요청을 처리한다. 요청이 늦게 올 수 있어 맨 위 화면이 요청을 만든 화면일 때만 움직인다
 * (`.claude/rules/android.md` 화면 닫기).
 */
@Composable
internal fun SettingsNavEffect(
    flow: AppFlow,
    navController: NavHostController,
) {
    LaunchedEffect(navController) {
        flow.settingsNavRequests.collect { request -> navController.handle(request) }
    }
}

private fun NavHostController.handle(request: SettingsNavRequest) {
    val entry = currentBackStackEntry ?: return
    val destination = entry.destination
    when (request) {
        SettingsNavRequest.ShowMyProfile ->
            if (destination.hasRoute<SettingsRoute.Settings>()) navigate(SettingsRoute.MyProfile) { launchSingleTop = true }
        SettingsNavRequest.ProfileSaved -> if (destination.hasRoute<SettingsRoute.MyProfile>()) popBackStack()
        is SettingsNavRequest.ShowWithdraw -> {
            // 설정(처음)이나 바로 앞 가족의 G5에서만 쌓는다. 두 번 누르면 한 번만 쌓인다.
            val fromPrevious =
                destination.hasRoute<SettingsRoute.NextLeader>() &&
                    entry.toRoute<SettingsRoute.NextLeader>().step == request.draft.nextLeaders.size - 1
            if (destination.hasRoute<SettingsRoute.Settings>() || fromPrevious) navigate(request.draft.route)
        }
        is SettingsNavRequest.RestartWithdraw ->
            if (destination.hasRoute<SettingsRoute.Withdraw>()) {
                popBackStack<SettingsRoute.Settings>(inclusive = false)
                navigate(request.draft.route)
            }
    }
}

/**
 * 보여 줄 값이 없으면(프로세스를 다시 만듦) 설정으로 돌아간다. 사람이 누른 것이 아니라 전환 중(STARTED)에도
 * 닫아야 해서 `dropUnlessResumed` 대신 맨 위 경로를 확인한다.
 */
private inline fun <reified T : SettingsRoute> NavHostController.closeMissing() {
    if (currentBackStackEntry?.destination?.hasRoute<T>() == true) popBackStack<SettingsRoute.Settings>(inclusive = false)
}

/** 설정, 내 프로필, 다음 가족장, 탈퇴 확인의 목적지. */
internal fun NavGraphBuilder.settingsDestinations(
    navController: NavHostController,
    links: LegalLinks,
) {
    composable<SettingsRoute.Settings> {
        val context = LocalContext.current
        val uriHandler = LocalUriHandler.current
        SettingsScreen(
            onBack = dropUnlessResumed { navController.popBackStack() },
            onOpenNotificationSettings = { context.openNotificationSettings() },
            // 열 브라우저가 없으면 아무 일도 하지 않는다. 주소가 임시 값이면 null이다(AC-5).
            onOpenTerms = { links.terms?.let { runCatching { uriHandler.openUri(it) } } },
            onOpenPrivacy = { links.privacy?.let { runCatching { uriHandler.openUri(it) } } },
        )
    }
    composable<SettingsRoute.MyProfile> {
        MyProfileScreen(
            onBack = dropUnlessResumed { navController.popBackStack() },
            onMissing = { navController.closeMissing<SettingsRoute.MyProfile>() },
        )
    }
    composable<SettingsRoute.NextLeader> {
        NextLeaderScreen(
            onBack = dropUnlessResumed { navController.popBackStack() },
            onMissing = { navController.closeMissing<SettingsRoute.NextLeader>() },
        )
    }
    composable<SettingsRoute.Withdraw> {
        WithdrawScreen(
            onBack = dropUnlessResumed { navController.popBackStack() },
            onMissing = { navController.closeMissing<SettingsRoute.Withdraw>() },
            onCancel = dropUnlessResumed { navController.popBackStack<SettingsRoute.Settings>(inclusive = false) },
        )
    }
}

/** 휴대폰 설정의 이 앱 알림 화면(AC-4). */
private fun Context.openNotificationSettings() {
    runCatching {
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }
}
