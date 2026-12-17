package app.yakmeogeotgae

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.ToastHost
import app.yakmeogeotgae.core.designsystem.component.rememberToastState
import app.yakmeogeotgae.feature.alerts.AlertsAction
import app.yakmeogeotgae.feature.alerts.AlertsViewModel
import app.yakmeogeotgae.feature.alerts.SystemAlertsHost
import app.yakmeogeotgae.feature.family.KickedScreen
import app.yakmeogeotgae.feature.start.SplashScreen
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.flow.FamilyHost
import app.yakmeogeotgae.flow.FamilyToast
import app.yakmeogeotgae.flow.LocalOnPrescribed
import app.yakmeogeotgae.flow.MainHost
import app.yakmeogeotgae.flow.OnboardingHost
import app.yakmeogeotgae.flow.PetSetup
import app.yakmeogeotgae.flow.PushViewModel
import app.yakmeogeotgae.flow.SituationRunner
import app.yakmeogeotgae.platform.LegalLinks

/** 앱의 뿌리. 시작 흐름(04 6절)의 단계마다 화면을 바꾼다. iOS `AppRootView`와 같다. */
@Composable
fun AppRoot(
    flow: AppFlow,
    links: LegalLinks,
    situations: SituationRunner,
    alerts: AlertsViewModel = hiltViewModel(),
    push: PushViewModel = hiltViewModel(),
) {
    // 로그인한 채 탭이나 가족 시작에 들어가거나, 다시 로그인하거나, FCM 토큰이 바뀌면 이 기기를 등록한다(#43 AC-1).
    val appPhase by flow.phase.collectAsStateWithLifecycle()
    val tokenRevision by push.tokenRevision.collectAsStateWithLifecycle()
    val isSignedIn = appPhase == AppPhase.MAIN || appPhase == AppPhase.FAMILY_START
    val alertsState by alerts.state.collectAsStateWithLifecycle()
    LaunchedEffect(isSignedIn, tokenRevision, alertsState.reloadCount) { if (isSignedIn) push.register() }
    // 오프라인 값, 알림 권한 시트, 다이얼로그는 어느 단계에서도 뜬다(#39).
    SystemAlertsHost(alerts, links, LegalLinks.url(BuildConfig.STORE_URL)) {
        CompositionLocalProvider(LocalOnPrescribed provides { alerts.onAction(AlertsAction.PrescriptionCreated) }) {
            AppPhaseContent(flow, links, situations, alerts)
        }
    }
}

@Composable
private fun AppPhaseContent(
    flow: AppFlow,
    links: LegalLinks,
    situations: SituationRunner,
    alerts: AlertsViewModel,
) {
    val phase by flow.phase.collectAsStateWithLifecycle()
    if (phase == AppPhase.MAIN) {
        // 탭 화면은 토스트 자리를 따로 갖는다(MainHost).
        MainHost(flow = flow, links = links, situations = situations, alerts = alerts)
        return
    }
    val toast = rememberToastState()
    val withdrawn = stringResource(R.string.withdraw_done_toast)
    LaunchedEffect(phase) {
        if (phase == AppPhase.ONBOARDING && flow.consumeToast() == FamilyToast.Withdrawn) {
            toast.show(AppToastItem(AppIcons.check, withdrawn))
        }
    }
    // 탭 바가 없는 화면이다(iOS와 같은 높이).
    ToastHost(state = toast, bottomOffset = Space.s24) {
        when (phase) {
            AppPhase.SPLASH -> SplashScreen()
            AppPhase.ONBOARDING -> OnboardingHost(flow = flow, links = links)
            AppPhase.KICKED -> KickedScreen()
            AppPhase.FAMILY_START -> {
                val petSetup by flow.petSetupFamily.collectAsStateWithLifecycle()
                val family = petSetup
                if (family != null) PetSetup(family = family, isCover = false) else FamilyHost(flow = flow, links = links)
            }
            AppPhase.MAIN -> Unit
        }
    }
}
