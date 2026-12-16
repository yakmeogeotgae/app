package app.yakmeogeotgae.flow

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import app.yakmeogeotgae.AppTab
import app.yakmeogeotgae.RootScreen
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.feature.family.BlockedScreen
import app.yakmeogeotgae.feature.family.FamilyScreen
import app.yakmeogeotgae.feature.family.PetRegisterOrigin
import app.yakmeogeotgae.feature.family.PetRegisterScreen

/**
 * 탭 화면과 가족 탭에서 쌓는 화면(내보낸 사람, 반려동물 등록). 쌓은 화면은 탭 바까지 덮는다.
 * 가족이 바뀌면 [MainHost]가 새로 만들어 쌓은 화면이 사라진다(AC-24). iOS `MainView`의 가족 탭 경로와 같다.
 */
@Composable
fun FamilyTabHost(
    flow: AppFlow,
    family: Family,
    today: @Composable (Modifier) -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    val reduceMotion = rememberReduceMotion()
    val activity = LocalActivity.current
    DisposableEffect(navController) {
        onDispose {
            // 가족이 바뀌어 이 호스트가 사라지면 쌓은 화면을 모두 꺼내 앞 가족의 뷰모델을 지운다.
            // 화면 회전처럼 액티비티를 다시 만들 때는 그대로 둔다.
            if (activity?.isChangingConfigurations != true && navController.currentBackStackEntry != null) {
                navController.popBackStack(navController.graph.id, inclusive = true)
            }
        }
    }
    val initialTab = remember { if (flow.consumeOpensFamilyTab()) AppTab.Family else AppTab.Today }
    LaunchedEffect(navController) {
        // 디버그 시작 화면(yakScreen blocked)의 경로를 쌓는다. 한 번만 쓴다.
        flow.consumeInitialFamilyTabPath().forEach { navController.navigate(it) }
        flow.familyTabNavRequests.collect { request ->
            when (request) {
                FamilyTabNavRequest.PetRegistered ->
                    if (navController.currentBackStackEntry?.destination?.hasRoute<FamilyTabRoute.PetRegister>() == true) {
                        navController.popBackStack()
                    }
                FamilyTabNavRequest.BlockedForbidden -> navController.popBackStack<FamilyTabRoute.Tabs>(inclusive = false)
            }
        }
    }
    val fade = Motion.resolve(Motion.enter<Float>(), reduceMotion)
    NavHost(
        navController = navController,
        startDestination = FamilyTabRoute.Tabs,
        enterTransition = { fadeIn(fade) },
        exitTransition = { fadeOut(fade) },
        popEnterTransition = { fadeIn(fade) },
        popExitTransition = { fadeOut(fade) },
    ) {
        composable<FamilyTabRoute.Tabs> {
            RootScreen(
                today = today,
                initialTab = initialTab,
                familyTab = { modifier ->
                    FamilyScreen(
                        family = family,
                        onFamilyTap = flow::openFamilySwitch,
                        onBlocked = dropUnlessResumed { navController.navigate(FamilyTabRoute.Blocked) { launchSingleTop = true } },
                        onPetRegister = dropUnlessResumed { navController.navigate(FamilyTabRoute.PetRegister) { launchSingleTop = true } },
                        modifier = modifier,
                    )
                },
            )
        }
        composable<FamilyTabRoute.Blocked> {
            BlockedScreen(family = family, onBack = dropUnlessResumed { navController.popBackStack() })
        }
        composable<FamilyTabRoute.PetRegister> {
            PetRegisterScreen(
                family = family,
                origin = PetRegisterOrigin.FAMILY_TAB,
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
    }
}
