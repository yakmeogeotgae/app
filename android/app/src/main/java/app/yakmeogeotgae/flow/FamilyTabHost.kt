package app.yakmeogeotgae.flow

import android.content.res.Resources
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
import app.yakmeogeotgae.R
import app.yakmeogeotgae.RootScreen
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.Motion
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.LocalToastState
import app.yakmeogeotgae.core.designsystem.rememberReduceMotion
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.feature.family.BlockedScreen
import app.yakmeogeotgae.feature.family.FamilyRenameScreen
import app.yakmeogeotgae.feature.family.FamilyScreen
import app.yakmeogeotgae.feature.family.PetProfileScreen
import app.yakmeogeotgae.feature.family.PetRegisterOrigin
import app.yakmeogeotgae.feature.family.PetRegisterScreen
import app.yakmeogeotgae.feature.family.StarPetsScreen
import app.yakmeogeotgae.feature.family.displayName
import app.yakmeogeotgae.feature.medication.AddMedicationScreen
import app.yakmeogeotgae.feature.medication.MedicationDetailScreen
import app.yakmeogeotgae.feature.medication.MedicationEditLoading
import app.yakmeogeotgae.feature.medication.MedicationListScreen
import app.yakmeogeotgae.feature.medication.MedicationListViewModel
import app.yakmeogeotgae.feature.medication.PrescriptionLoading
import app.yakmeogeotgae.feature.medication.PrescriptionMode
import app.yakmeogeotgae.feature.medication.PrescriptionScreen
import app.yakmeogeotgae.platform.LegalLinks
import kotlinx.coroutines.launch

/**
 * 탭 화면과 가족 탭에서 쌓는 화면(내보낸 사람, 반려동물 등록·프로필, 별이 된 아이들). 쌓은 화면은 탭 바까지 덮는다.
 * 가족이 바뀌면 [MainHost]가 새로 만들어 쌓은 화면이 사라진다(AC-24). iOS `MainView`의 가족 탭 경로와 같다.
 */
@Composable
fun FamilyTabHost(
    flow: AppFlow,
    family: Family,
    links: LegalLinks,
    today: @Composable (Modifier, onAddMedication: () -> Unit, onRegisterPet: () -> Unit) -> Unit,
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
    val currentToast by rememberUpdatedState(LocalToastState.current)
    val resources = LocalResources.current
    // 반려동물의 먹는 약을 누르면 약 탭의 그 약 상세를 연다(#64 AC-6)
    var requestedTab by rememberSaveable { mutableStateOf<AppTab?>(null) }
    val scope = rememberCoroutineScope()
    val toast = currentToast
    val offline = stringResource(R.string.error_offline_toast)
    // 약 탭으로 옮기며 덮인 프로필. 가족 탭을 다시 고르면 되살린다(iOS는 가족 탭의 경로가 남는다)
    var coveredPetId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(navController) {
        // 디버그 시작 화면(`yakScreen`)의 경로를 쌓는다. 한 번만 쓴다.
        flow.consumeInitialFamilyTabPath().forEach { navController.navigate(it) }
        flow.familyTabNavRequests.collect { request ->
            when (request) {
                FamilyTabNavRequest.PetRegistered ->
                    if (navController.currentBackStackEntry?.destination?.hasRoute<FamilyTabRoute.PetRegister>() == true) {
                        navController.popBackStack()
                    }
                FamilyTabNavRequest.ShowToday -> {
                    navController.popBackStack(FamilyTabRoute.Tabs, inclusive = false)
                    requestedTab = AppTab.Today
                    coveredPetId = null
                }
                is FamilyTabNavRequest.RenameClosed ->
                    if (request.familyId == family.id &&
                        navController.currentBackStackEntry?.destination?.hasRoute<FamilyTabRoute.Rename>() == true
                    ) {
                        navController.popBackStack()
                    }
                is FamilyTabNavRequest.PetProfileClosed -> {
                    val top = navController.currentBackStackEntry
                    if (request.pop &&
                        top?.destination?.hasRoute<FamilyTabRoute.PetProfile>() == true &&
                        top.toRoute<FamilyTabRoute.PetProfile>().petId == request.petId
                    ) {
                        navController.popBackStack()
                    }
                    request.notice?.let { currentToast?.show(it.toItem(resources)) }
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
                today = { modifier ->
                    today(
                        modifier,
                        dropUnlessResumed {
                            requestedTab = AppTab.Medication
                            navController.navigate(MedicationRoute.Add) { launchSingleTop = true }
                        },
                        dropUnlessResumed {
                            requestedTab = AppTab.Family
                            navController.navigate(FamilyTabRoute.PetRegister) { launchSingleTop = true }
                        },
                    )
                },
                initialTab = initialTab,
                requestedTab = requestedTab,
                onRequestedTabShown = { requestedTab = null },
                onSelectTab = { selected ->
                    val petId = coveredPetId
                    if (selected == AppTab.Family && petId != null) {
                        coveredPetId = null
                        navController.navigate(FamilyTabRoute.PetProfile(petId)) { launchSingleTop = true }
                    }
                },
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
                        onRename = dropUnlessResumed { navController.navigate(FamilyTabRoute.Rename) { launchSingleTop = true } },
                        onSettings = dropUnlessResumed { navController.navigate(SettingsRoute.Settings) { launchSingleTop = true } },
                        onPet = { id ->
                            if (tabs.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                                navController.navigate(FamilyTabRoute.PetProfile(id)) { launchSingleTop = true }
                            }
                        },
                        onStarPets = dropUnlessResumed { navController.navigate(FamilyTabRoute.StarPets) { launchSingleTop = true } },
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
        composable<FamilyTabRoute.PetProfile> { opened ->
            val route = opened.toRoute<FamilyTabRoute.PetProfile>()
            val tabs = remember(opened) { navController.getBackStackEntry<FamilyTabRoute.Tabs>() }
            val list = medicationListViewModel(family, tabs)
            PetProfileScreen(
                family = family,
                petId = route.petId,
                readOnly = route.readOnly,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onMedication = { medicationId ->
                    scope.launch {
                        // 다른 구성원이 방금 등록한 약도 상세가 열리게 목록을 새로 읽는다.
                        list.load()
                        if (navController.currentBackStackEntry == opened &&
                            opened.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
                        ) {
                            // 오프라인이라 방금 등록한 약을 읽지 못했으면 없는 약으로 알리지 않는다.
                            if (list.state.value.snapshot
                                    ?.medication(medicationId) == null
                            ) {
                                toast?.show(AppToastItem(AppIcons.cloudOff, offline))
                                return@launch
                            }
                            coveredPetId = route.petId
                            requestedTab = AppTab.Medication
                            navController.popBackStack<FamilyTabRoute.Tabs>(inclusive = false)
                            navController.navigate(MedicationRoute.Detail(medicationId)) { launchSingleTop = true }
                        }
                    }
                },
            )
        }
        composable<FamilyTabRoute.StarPets> { opened ->
            StarPetsScreen(
                family = family,
                onBack = dropUnlessResumed { navController.popBackStack() },
                onPet = { id ->
                    if (opened.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                        navController.navigate(FamilyTabRoute.PetProfile(id, readOnly = true)) { launchSingleTop = true }
                    }
                },
            )
        }
        composable<FamilyTabRoute.Rename> {
            FamilyRenameScreen(family = family, onBack = dropUnlessResumed { navController.popBackStack() })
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

private fun PetExitNotice.toItem(resources: Resources): AppToastItem =
    AppToastItem(
        AppIcons.check,
        when (this) {
            is PetExitNotice.Starred ->
                resources.getString(R.string.pet_star_toast, nameObject, resources.getString(species.displayName))
            PetExitNotice.Gone -> resources.getString(R.string.rx_pet_deleted_toast)
        },
    )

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
