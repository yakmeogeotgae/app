package app.yakmeogeotgae.flow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.LocalToastState
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.feature.medication.MedicationListAction
import app.yakmeogeotgae.feature.medication.MedicationListViewModel
import app.yakmeogeotgae.feature.medication.MedicationNotice

/** 탭 화면의 저장소에 둔 약 목록 뷰모델. 목록, 상세, 수정 화면이 같은 것을 쓴다. */
@Composable
fun medicationListViewModel(
    family: Family,
    owner: ViewModelStoreOwner,
): MedicationListViewModel =
    hiltViewModel<MedicationListViewModel, MedicationListViewModel.Factory>(owner, key = "medication-${family.id}") {
        it.create(family)
    }

/** 맨 위의 약 화면. 약 화면이 아니면 null이다 */
private fun NavBackStackEntry.medicationRoute(): MedicationRoute? =
    when {
        destination.hasRoute<MedicationRoute.Add>() -> MedicationRoute.Add
        destination.hasRoute<MedicationRoute.Edit>() -> toRoute<MedicationRoute.Edit>()
        destination.hasRoute<MedicationRoute.Detail>() -> toRoute<MedicationRoute.Detail>()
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
                is MedicationNavRequest.OpenDetail ->
                    navController.navigate(MedicationRoute.Detail(request.medicationId)) {
                        popUpTo<FamilyTabRoute.Tabs>()
                    }
                is MedicationNavRequest.ToList -> navController.popBackStack<FamilyTabRoute.Tabs>(inclusive = false)
            }
        }
    }
    MedicationNoticeHost(state.notice) { list.onAction(MedicationListAction.NoticeShown) }
}

@Composable
private fun MedicationNoticeHost(
    notice: MedicationNotice?,
    onShown: () -> Unit,
) {
    val toast = LocalToastState.current
    val resources = LocalResources.current
    LaunchedEffect(notice) {
        val message =
            when (notice) {
                MedicationNotice.SAVE_FAILED -> R.string.save_failed_title
                MedicationNotice.FORBIDDEN -> R.string.error_forbidden_toast
                MedicationNotice.NOT_FOUND -> R.string.med_deleted_toast
                // 다이얼로그로 알린다
                MedicationNotice.STALE, null -> return@LaunchedEffect
            }
        toast?.show(AppToastItem(AppIcons.warn, resources.getString(message)))
        onShown()
    }
    val title = stringResource(R.string.dose_stale_title)
    val message = stringResource(R.string.dose_stale_message)
    val ok = stringResource(R.string.common_ok)
    val dialog =
        remember(notice, title, message, ok) {
            if (notice != MedicationNotice.STALE) {
                null
            } else {
                AppDialogContent(title, message, AppDialogActions.Single(AppDialogButton(ok, ButtonKind.Primary)))
            }
        }
    AppDialog(content = dialog, onDismiss = onShown)
}
