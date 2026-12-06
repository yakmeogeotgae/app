package app.yakmeogeotgae

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.feature.family.KickedScreen
import app.yakmeogeotgae.feature.start.SplashScreen
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.flow.FamilyHost
import app.yakmeogeotgae.flow.MainHost
import app.yakmeogeotgae.flow.OnboardingHost
import app.yakmeogeotgae.flow.PetSetup
import app.yakmeogeotgae.platform.LegalLinks

/** 앱의 뿌리. 시작 흐름(04 6절)의 단계마다 화면을 바꾼다. iOS `AppRootView`와 같다. */
@Composable
fun AppRoot(
    flow: AppFlow,
    links: LegalLinks,
) {
    val phase by flow.phase.collectAsStateWithLifecycle()
    when (phase) {
        AppPhase.SPLASH -> SplashScreen()
        AppPhase.ONBOARDING -> OnboardingHost(flow = flow, links = links)
        AppPhase.KICKED -> KickedScreen()
        AppPhase.FAMILY_START -> {
            val petSetup by flow.petSetupFamily.collectAsStateWithLifecycle()
            val family = petSetup
            if (family != null) PetSetup(family = family, isCover = false) else FamilyHost(flow = flow)
        }
        AppPhase.MAIN -> MainHost(flow = flow)
    }
}
