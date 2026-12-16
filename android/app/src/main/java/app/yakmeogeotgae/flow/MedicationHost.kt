package app.yakmeogeotgae.flow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.toRoute
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppToastAction
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.LocalToastState
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.feature.alerts.ReloadEffect
import app.yakmeogeotgae.feature.medication.MedicationListAction
import app.yakmeogeotgae.feature.medication.MedicationListViewModel
import app.yakmeogeotgae.feature.medication.MedicationNotice

/** 탭 화면의 저장소에 둔 약 목록 뷰모델. 목록, 상세, 수정 화면이 같은 것을 쓴다. */
@Composable
fun medicationListViewModel(
    family: Family,
    owner: ViewModelStoreOwner,
): MedicationListViewModel {
    val viewModel =
        hiltViewModel<MedicationListViewModel, MedicationListViewModel.Factory>(owner, key = "medication-${family.id}") {
            it.create(family)
        }
    val onPrescribed = LocalOnPrescribed.current
    SideEffect { viewModel.onPrescribed = onPrescribed }
    return viewModel
}

/** 처방을 건 뒤의 일. 앱의 뿌리가 알림 권한 시트를 단다. */
val LocalOnPrescribed = staticCompositionLocalOf<() -> Unit> { {} }

/** 맨 위의 약 화면. 약 화면이 아니면 null이다 */
private fun NavBackStackEntry.medicationRoute(): MedicationRoute? =
    when {
        destination.hasRoute<MedicationRoute.Add>() -> MedicationRoute.Add
        destination.hasRoute<MedicationRoute.Edit>() -> toRoute<MedicationRoute.Edit>()
        destination.hasRoute<MedicationRoute.Detail>() -> toRoute<MedicationRoute.Detail>()
        destination.hasRoute<MedicationRoute.Prescribe>() -> toRoute<MedicationRoute.Prescribe>()
        destination.hasRoute<MedicationRoute.EditPrescription>() -> toRoute<MedicationRoute.EditPrescription>()
        else -> null
    }

/** 약 뷰모델이 정한 이동과 알림을 받는다. 화면이 바뀌면 뷰모델에 맨 위의 화면을 알린다. */
@Composable
fun MedicationHost(
    family: Family,
    entry: NavBackStackEntry,
    navController: NavHostController,
) {
    val tabs = remember(entry) { runCatching { navController.getBackStackEntry<FamilyTabRoute.Tabs>() }.getOrNull() } ?: return
    val list = medicationListViewModel(family, tabs)
    val state by list.state.collectAsStateWithLifecycle()
    // 상세나 처방 화면이 위에 쌓여도 다시 읽게 여기서 부른다(#39 AC-2, AC-4)
    ReloadEffect { list.onAction(MedicationListAction.Load) }
    LaunchedEffect(list, entry) {
        val route = entry.medicationRoute()
        list.onAction(MedicationListAction.RouteChanged(route))
        // 프로세스가 죽었다 살아나 약 화면부터 열리면 목록을 읽는다.
        if (route != null && list.state.value.snapshot == null) list.onAction(MedicationListAction.Load)
    }
    LaunchedEffect(list, navController) {
        list.navRequests.collect { request ->
            if (navController.currentBackStackEntry?.medicationRoute() != request.from) return@collect
            when (request) {
                is MedicationNavRequest.Pop -> navController.popBackStack()
                is MedicationNavRequest.OpenDetail -> {
                    navController.navigate(MedicationRoute.Detail(request.medicationId)) {
                        popUpTo<FamilyTabRoute.Tabs>()
                    }
                    navController.navigate(MedicationRoute.Prescribe(request.medicationId))
                }
                is MedicationNavRequest.Push -> navController.navigate(request.to)
                is MedicationNavRequest.Replace -> {
                    navController.popBackStack()
                    navController.navigate(request.to)
                }
                is MedicationNavRequest.ToList -> navController.popBackStack<FamilyTabRoute.Tabs>(inclusive = false)
            }
        }
    }
    MedicationNoticeHost(
        state.notice,
        onRestart = { list.onAction(MedicationListAction.Restart(it)) },
    ) { list.onAction(MedicationListAction.NoticeShown) }
}

@Composable
private fun MedicationNoticeHost(
    notice: MedicationNotice?,
    onRestart: (String) -> Unit,
    onShown: () -> Unit,
) {
    val toast = LocalToastState.current
    val resources = LocalResources.current
    val restart by rememberUpdatedState(onRestart)
    LaunchedEffect(notice) {
        val item =
            when (notice) {
                MedicationNotice.SaveFailed -> AppToastItem(AppIcons.warn, resources.getString(R.string.save_failed_title))
                MedicationNotice.Forbidden -> AppToastItem(AppIcons.warn, resources.getString(R.string.error_forbidden_toast))
                MedicationNotice.NotFound -> AppToastItem(AppIcons.warn, resources.getString(R.string.med_deleted_toast))
                MedicationNotice.PrescriptionNotFound -> AppToastItem(AppIcons.warn, resources.getString(R.string.rx_deleted_toast))
                MedicationNotice.PetNotFound -> AppToastItem(AppIcons.warn, resources.getString(R.string.rx_pet_deleted_toast))
                MedicationNotice.PrescriptionSaved -> AppToastItem(AppIcons.check, resources.getString(R.string.rx_saved_toast))
                is MedicationNotice.PrescriptionEnded ->
                    AppToastItem(
                        AppIcons.check,
                        resources.getString(R.string.rx_ended_toast, notice.pet),
                        action =
                            AppToastAction(resources.getString(R.string.today_undo), isUndo = true) {
                                restart(notice.prescriptionId)
                            },
                    )
                // 다이얼로그로 알린다
                MedicationNotice.Stale, MedicationNotice.PrescriptionStale, null -> return@LaunchedEffect
            }
        toast?.show(item)
        onShown()
    }
    val title = stringResource(R.string.dose_stale_title)
    val message =
        stringResource(
            if (notice == MedicationNotice.PrescriptionStale) R.string.rx_stale_message else R.string.dose_stale_message,
        )
    val ok = stringResource(R.string.common_ok)
    val dialog =
        remember(notice, title, message, ok) {
            if (notice != MedicationNotice.Stale && notice != MedicationNotice.PrescriptionStale) {
                null
            } else {
                AppDialogContent(title, message, AppDialogActions.Single(AppDialogButton(ok, ButtonKind.Primary)))
            }
        }
    AppDialog(content = dialog, onDismiss = onShown)
}
