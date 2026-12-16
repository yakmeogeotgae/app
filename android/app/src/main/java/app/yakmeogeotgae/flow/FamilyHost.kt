package app.yakmeogeotgae.flow

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.feature.family.FamilyNameScreen
import app.yakmeogeotgae.feature.family.FamilyStartScreen
import app.yakmeogeotgae.feature.family.JoinCodeScreen
import app.yakmeogeotgae.feature.family.JoinConfirmScreen
import app.yakmeogeotgae.feature.family.PetRegisterScreen
import app.yakmeogeotgae.platform.LegalLinks

/**
 * 가족 시작 화면(B1) 위에 가족 이름, 초대 코드, 참여 확인이 쌓인다(04 6절).
 * [entry]가 있으면 가족 바꾸기 시트(B7)에서 덮어 연 흐름이다. 첫 화면은 가족 이름이나 초대 코드이고,
 * 첫 화면에서 뒤로 가면 닫힌다(#20 AC-35). 없으면 가족 시작 화면이 뿌리이고, 거기서 뒤로 가면 앱이 닫힌다(AC-2).
 */
@Composable
fun FamilyHost(
    flow: AppFlow,
    links: LegalLinks,
    entry: FamilyEntry? = null,
    navController: NavHostController = rememberNavController(),
) {
    val reduceMotion = rememberReduceMotion()
    val backStackEntry by navController.currentBackStackEntryAsState()
    LaunchedEffect(Unit) {
        // 디버그 시작 화면(yakScreen familyName, joinCode, joinConfirm)의 경로를 쌓는다. 한 번만 쓴다.
        flow.consumeInitialFamilyPath().forEach { navController.navigate(it) }
    }
    LaunchedEffect(navController) {
        flow.familyNavRequests.collect { request ->
            when (request) {
                is FamilyNavRequest.ShowJoinConfirm -> navController.navigate(request.route) { launchSingleTop = true }
                FamilyNavRequest.BackToJoinCode -> navController.popBackStack<FamilyRoute.JoinCode>(inclusive = false)
            }
        }
    }
    val activity = LocalActivity.current
    DisposableEffect(navController) {
        onDispose {
            // 로그아웃으로 사라질 때 설정의 뷰모델(닉네임)을 지운다. 화면 회전처럼 다시 만들 때는 그대로 둔다.
            if (activity?.isChangingConfigurations != true && navController.currentBackStackEntry != null) {
                navController.popBackStack(navController.graph.id, inclusive = true)
            }
        }
    }
    // 설정은 가족 시작 화면에만 있다. 덮어 연 흐름은 탭 화면의 호스트가 설정 요청을 받는다.
    if (entry == null) SettingsNavEffect(flow, navController)
    // 덮어 연 흐름의 첫 화면에서 뒤로 가면 흐름을 닫는다. 화면 안의 막기(만드는 중, 참여하는 중)가 이보다 먼저다.
    BackHandler(enabled = entry != null && backStackEntry != null && navController.previousBackStackEntry == null) {
        flow.closeFamilyCover()
    }
    val pop = { if (navController.previousBackStackEntry == null) flow.closeFamilyCover() else navController.popBackStack() }
    val fade = Motion.resolve(Motion.enter<Float>(), reduceMotion)
    NavHost(
        navController = navController,
        startDestination = entry?.route ?: FamilyRoute.FamilyStart,
        enterTransition = { fadeIn(fade) },
        exitTransition = { fadeOut(fade) },
        popEnterTransition = { fadeIn(fade) },
        popExitTransition = { fadeOut(fade) },
    ) {
        composable<FamilyRoute.FamilyStart> {
            FamilyStartScreen(
                onCreate = dropUnlessResumed { navController.navigate(FamilyRoute.FamilyName) { launchSingleTop = true } },
                onJoin = dropUnlessResumed { navController.navigate(FamilyRoute.JoinCode) { launchSingleTop = true } },
                onSettings = dropUnlessResumed { navController.navigate(SettingsRoute.Settings) { launchSingleTop = true } },
            )
        }
        settingsDestinations(navController, links)
        composable<FamilyRoute.FamilyName> {
            FamilyNameScreen(onBack = dropUnlessResumed { pop() })
        }
        composable<FamilyRoute.JoinCode> {
            JoinCodeScreen(onBack = dropUnlessResumed { pop() })
        }
        composable<FamilyRoute.JoinConfirm> { backStack ->
            JoinConfirmScreen(route = backStack.toRoute(), onBack = dropUnlessResumed { pop() })
        }
    }
}

/**
 * 가족을 만든 직후의 반려동물 등록(B3). 뒤로 가기가 없다(spec #18 "AI가 정한 것").
 * 가족 시작에서 왔으면 시스템 뒤로 가기는 앱을 닫고, 덮어 연 흐름이면 막는다(가족이 이미 생겼다).
 */
@Composable
fun PetSetup(
    family: Family,
    isCover: Boolean,
) {
    BackHandler(enabled = isCover) {}
    PetRegisterScreen(family = family)
}
