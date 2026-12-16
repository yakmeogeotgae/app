package app.yakmeogeotgae.flow

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import app.yakmeogeotgae.AppTab
import app.yakmeogeotgae.RootScreen
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.feature.family.BlockedScreen
import app.yakmeogeotgae.feature.family.FamilyScreen
import app.yakmeogeotgae.feature.family.PetRegisterOrigin
import app.yakmeogeotgae.feature.family.PetRegisterScreen
import app.yakmeogeotgae.feature.medication.AddMedicationScreen
import app.yakmeogeotgae.feature.medication.MedicationDetailScreen
import app.yakmeogeotgae.feature.medication.MedicationEditLoading
import app.yakmeogeotgae.feature.medication.MedicationListScreen
import app.yakmeogeotgae.feature.medication.MedicationListViewModel
import app.yakmeogeotgae.feature.medication.PrescriptionLoading
import app.yakmeogeotgae.feature.medication.PrescriptionMode
import app.yakmeogeotgae.feature.medication.PrescriptionScreen
import app.yakmeogeotgae.platform.LegalLinks

/**
 * 탭 화면과 가족 탭에서 쌓는 화면(내보낸 사람, 반려동물 등록). 쌓은 화면은 탭 바까지 덮는다.
 * 가족이 바뀌면 [MainHost]가 새로 만들어 쌓은 화면이 사라진다(AC-24). iOS `MainView`의 가족 탭 경로와 같다.
 */
@Composable
fun FamilyTabHost(
    flow: AppFlow,
    family: Family,
    links: LegalLinks,
    today: @Composable (Modifier) -> Unit,
    history: @Composable (Modifier) -> Unit,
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
    val initialTab =
        remember {
            when {
                flow.consumeOpensFamilyTab() -> AppTab.Family
                flow.consumeOpensHistoryTab() -> AppTab.History
                else -> AppTab.Today
            }
        }
    LaunchedEffect(navController) {
        // 디버그 시작 화면(yakScreen blocked)의 경로를 쌓는다. 한 번만 쓴다.
        flow.consumeInitialFamilyTabPath().forEach { navController.navigate(it) }
        flow.familyTabNavRequests.collect { request ->
            when (request) {
                FamilyTabNavRequest.PetRegistered ->
                    if (navController.currentBackStackEntry?.destination?.hasRoute<FamilyTabRoute.PetRegister>() == true) {
                        navController.popBackStack()
                    }
                FamilyTabNavRequest.BlockedForbidden ->
                    if (navController.currentBackStackEntry?.destination?.hasRoute<FamilyTabRoute.Blocked>() == true) {
                        navController.popBackStack()
                    }
            }
        }
    }
    SettingsNavEffect(flow, navController)
    val entry by navController.currentBackStackEntryAsState()
    entry?.let { MedicationHost(family = family, entry = it, navController = navController) }
    val fade = Motion.resolve(Motion.enter<Float>(), reduceMotion)
    NavHost(
        navController = navController,
        startDestination = FamilyTabRoute.Tabs,
        enterTransition = { fadeIn(fade) },
        exitTransition = { fadeOut(fade) },
        popEnterTransition = { fadeIn(fade) },
        popExitTransition = { fadeOut(fade) },
    ) {
        composable<FamilyTabRoute.Tabs> { tabs ->
            RootScreen(
                today = today,
                initialTab = initialTab,
                historyTab = history,
                medicationTab = { modifier ->
                    MedicationListScreen(
                        viewModel = medicationListViewModel(family, tabs),
                        familyName = family.name,
                        onFamilyTap = flow::openFamilySwitch,
                        onAdd = dropUnlessResumed { navController.navigate(MedicationRoute.Add) { launchSingleTop = true } },
                        onOpen = { id ->
                            if (tabs.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                navController.navigate(MedicationRoute.Detail(id)) { launchSingleTop = true }
                            }
                        },
                        modifier = modifier,
                    )
                },
                familyTab = { modifier ->
                    FamilyScreen(
                        family = family,
                        onFamilyTap = flow::openFamilySwitch,
                        onBlocked = dropUnlessResumed { navController.navigate(FamilyTabRoute.Blocked) { launchSingleTop = true } },
                        onPetRegister = dropUnlessResumed { navController.navigate(FamilyTabRoute.PetRegister) { launchSingleTop = true } },
                        onSettings = dropUnlessResumed { navController.navigate(SettingsRoute.Settings) { launchSingleTop = true } },
                        modifier = modifier,
                    )
                },
            )
        }
        composable<MedicationRoute.Add> { added ->
            val tabs = remember(added) { navController.getBackStackEntry<FamilyTabRoute.Tabs>() }
            AddMedicationScreen(
                list = medicationListViewModel(family, tabs),
                medicationId = null,
                familyName = family.name,
                onClose = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<MedicationRoute.Edit> { edited ->
            val tabs = remember(edited) { navController.getBackStackEntry<FamilyTabRoute.Tabs>() }
            val list = medicationListViewModel(family, tabs)
            val listState by list.state.collectAsStateWithLifecycle()
            val onClose = dropUnlessResumed { navController.popBackStack() }
            // 고칠 약을 읽은 뒤에 칸을 채운다. 읽기 전과 읽지 못한 때에도 닫을 수 있다.
            if (listState.snapshot == null) {
                MedicationEditLoading(onClose)
            } else {
                AddMedicationScreen(
                    list = list,
                    medicationId = edited.toRoute<MedicationRoute.Edit>().medicationId,
                    familyName = family.name,
                    onClose = onClose,
                )
            }
        }
        composable<MedicationRoute.Detail> { opened ->
            val tabs = remember(opened) { navController.getBackStackEntry<FamilyTabRoute.Tabs>() }
            val id = opened.toRoute<MedicationRoute.Detail>().medicationId
            MedicationDetailScreen(
                list = medicationListViewModel(family, tabs),
                medicationId = id,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onEdit = dropUnlessResumed { navController.navigate(MedicationRoute.Edit(id)) { launchSingleTop = true } },
            )
        }
        composable<MedicationRoute.Prescribe> { opened ->
            val tabs = remember(opened) { navController.getBackStackEntry<FamilyTabRoute.Tabs>() }
            PrescriptionHost(
                list = medicationListViewModel(family, tabs),
                mode = PrescriptionMode.Add(opened.toRoute<MedicationRoute.Prescribe>().medicationId),
                onClose = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<MedicationRoute.EditPrescription> { opened ->
            val tabs = remember(opened) { navController.getBackStackEntry<FamilyTabRoute.Tabs>() }
            PrescriptionHost(
                list = medicationListViewModel(family, tabs),
                mode = PrescriptionMode.Edit(opened.toRoute<MedicationRoute.EditPrescription>().prescriptionId),
                onClose = dropUnlessResumed { navController.popBackStack() },
            )
        }
        settingsDestinations(navController, links)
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

/** 처방 화면은 목록을 읽은 뒤에 칸을 채운다. 읽기 전에도 닫을 수 있다. */
@Composable
private fun PrescriptionHost(
    list: MedicationListViewModel,
    mode: PrescriptionMode,
    onClose: () -> Unit,
) {
    val state by list.state.collectAsStateWithLifecycle()
    if (state.snapshot == null) {
        PrescriptionLoading(onClose)
    } else {
        PrescriptionScreen(list = list, mode = mode, onClose = onClose)
    }
}
