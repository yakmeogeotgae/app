package app.yakmeogeotgae.flow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.yakmeogeotgae.feature.start.LoginScreen
import app.yakmeogeotgae.feature.start.SignupProfileScreen
import app.yakmeogeotgae.feature.start.TermsScreen
import app.yakmeogeotgae.platform.LegalLinks

/**
 * 로그인 화면 위에 약관과 가입 프로필이 쌓인다(04 6절). 시스템 뒤로 가기는 이전 화면으로, 로그인 화면에서는 앱을 닫는다.
 * 가입 초안이 없는데 약관이나 가입 프로필에 있으면(앱이 다시 만들어짐) 로그인으로 돌아간다(MEM-3).
 */
@Composable
fun OnboardingHost(
    flow: AppFlow,
    links: LegalLinks,
    navController: NavHostController = rememberNavController(),
) {
    val uriHandler = LocalUriHandler.current
    val entry by navController.currentBackStackEntryAsState()
    LaunchedEffect(Unit) {
        // 디버그 시작 화면(yakScreen terms, signupProfile)의 경로를 쌓는다. 한 번만 쓴다.
        flow.consumeInitialPath().forEach { navController.navigate(it) }
    }
    LaunchedEffect(entry) {
        // 경로가 바뀐 순간의 맨 위 화면으로 본다. 처음 쌓는 경로(위)가 이미 바꿨을 수 있다.
        val destination = navController.currentBackStackEntry?.destination ?: return@LaunchedEffect
        when {
            // 로그인 화면으로 돌아왔다. 가입 초안의 소셜 토큰을 지운다(iOS의 빈 경로와 같다, MEM-3).
            destination.hasRoute<OnboardingRoute.Login>() -> flow.clearDraft()
            flow.signupDraft == null -> navController.popBackStack(OnboardingRoute.Login, inclusive = false)
        }
    }
    NavHost(navController = navController, startDestination = OnboardingRoute.Login) {
        composable<OnboardingRoute.Login> {
            LoginScreen(onNeedsSignup = { navController.navigate(OnboardingRoute.Terms) { launchSingleTop = true } })
        }
        composable<OnboardingRoute.Terms> {
            TermsScreen(
                links = links,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onContinue =
                    dropUnlessResumed {
                        if (flow.signupDraft != null) navController.navigate(OnboardingRoute.SignupProfile) { launchSingleTop = true }
                    },
                // 열 브라우저가 없으면 아무 일도 하지 않는다(iOS openURL과 같다).
                onOpenLink = { runCatching { uriHandler.openUri(it) } },
            )
        }
        composable<OnboardingRoute.SignupProfile> {
            SignupProfileScreen(onBack = dropUnlessResumed { navController.popBackStack() })
        }
    }
}
