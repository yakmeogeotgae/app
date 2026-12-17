package app.yakmeogeotgae.flow

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.StatusBarIcons
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.ToastHost
import app.yakmeogeotgae.core.designsystem.component.rememberToastState
import app.yakmeogeotgae.feature.alerts.AlertsAction
import app.yakmeogeotgae.feature.alerts.AlertsViewModel
import app.yakmeogeotgae.feature.family.FamilyLoadAction
import app.yakmeogeotgae.feature.family.FamilyLoadViewModel
import app.yakmeogeotgae.feature.family.FamilySwitchAction
import app.yakmeogeotgae.feature.family.FamilySwitchSheet
import app.yakmeogeotgae.feature.family.FamilySwitchViewModel
import app.yakmeogeotgae.feature.history.HistoryAction
import app.yakmeogeotgae.feature.history.HistoryScreen
import app.yakmeogeotgae.feature.history.HistoryViewModel
import app.yakmeogeotgae.feature.today.DoseSheetHost
import app.yakmeogeotgae.feature.today.TodayAction
import app.yakmeogeotgae.feature.today.TodayScreen
import app.yakmeogeotgae.feature.today.TodayViewModel
import app.yakmeogeotgae.feature.today.showTodayToast
import app.yakmeogeotgae.launch.DebugSituation
import app.yakmeogeotgae.platform.LegalLinks

/**
 * 탭 화면과 그 위의 가족 바꾸기 시트(B7), 덮어 연 가족 흐름, 토스트. iOS `MainView`와 같다.
 * 지금 가족이 없으면 마지막으로 본 가족을 불러온다(#20 AC-36).
 */
@Composable
fun MainHost(
    flow: AppFlow,
    links: LegalLinks,
    situations: SituationRunner,
    alerts: AlertsViewModel,
    todayViewModel: TodayViewModel = hiltViewModel(),
    historyViewModel: HistoryViewModel = hiltViewModel(),
    pushViewModel: PushViewModel = hiltViewModel(),
) {
    val today by todayViewModel.state.collectAsStateWithLifecycle()
    val history by historyViewModel.state.collectAsStateWithLifecycle()
    val family by flow.currentFamily.collectAsStateWithLifecycle()
    val showsSwitch by flow.showsFamilySwitch.collectAsStateWithLifecycle()
    val cover by flow.familyCover.collectAsStateWithLifecycle()
    val petSetup by flow.petSetupFamily.collectAsStateWithLifecycle()
    val toast = rememberToastState()
    val resources = LocalResources.current
    var toastFamilyId by remember { mutableStateOf(family?.id) }
    LaunchedEffect(family) {
        // 앞 가족의 토스트를 닫은 뒤에 새 가족의 토스트를 띄운다(#21 AC-28, #20 AC-28).
        if (toastFamilyId != null && toastFamilyId != family?.id) toast.dismiss()
        toastFamilyId = family?.id
        when (val pending = flow.consumeToast()) {
            is FamilyToast.Joined ->
                toast.show(
                    AppToastItem(AppIcons.check, resources.getString(R.string.join_done_toast, pending.familyName)),
                )
            // 탈퇴 토스트는 로그인 화면(AppRoot)의 것이다.
            FamilyToast.Withdrawn, null -> Unit
        }
    }
    LaunchedEffect(family) {
        family?.let {
            todayViewModel.onAction(TodayAction.Open(it))
            historyViewModel.onAction(HistoryAction.Open(it))
            if (flow.consumeOpensHistoryPet()) historyViewModel.onAction(HistoryAction.ShowPetSample)
        }
    }
    // 누른 푸시를 연다. 지금 가족이나 그 가족의 오늘 화면이 생기면 다시 본다(#43 AC-4, AC-10). 위의 `Open` 뒤에 돈다.
    val push by pushViewModel.pending.collectAsStateWithLifecycle()
    val alertsState by alerts.state.collectAsStateWithLifecycle()
    LaunchedEffect(push, family?.id, today.familyId, alertsState.reloadCount) {
        pushViewModel.open(today.familyId) { todayViewModel.onAction(TodayAction.OpenPush(it)) }
    }
    val activity = LocalActivity.current
    DisposableEffect(todayViewModel, historyViewModel) {
        onDispose {
            // 로그인한 화면을 벗어나면 앞 값을 지운다. 화면 회전처럼 다시 만들 때는 그대로 둔다.
            if (activity?.isChangingConfigurations != true) {
                todayViewModel.onAction(TodayAction.Close)
                historyViewModel.onAction(HistoryAction.Close)
            }
        }
    }
    LifecycleStartEffect(alerts) {
        alerts.onAction(AlertsAction.MainBecameActive)
        onStopOrDispose {}
    }
    DisposableEffect(alerts) {
        onDispose {
            if (activity?.isChangingConfigurations != true) alerts.onAction(AlertsAction.LeftMain)
        }
    }
    // 가족을 불러온 뒤에 상황을 일으킨다(#39 AC-12).
    val latestFamily by rememberUpdatedState(family)
    val hasFamily = family != null
    LaunchedEffect(situations, hasFamily) {
        if (!hasFamily) return@LaunchedEffect
        situations.requests.collect { situation ->
            situations.apply(situation)
            when (situation) {
                DebugSituation.FORCE_UPDATE, DebugSituation.TERMS_CHANGED -> alerts.onAction(AlertsAction.CheckNotice)
                DebugSituation.PERMISSION_SHEET -> alerts.onAction(AlertsAction.ShowPermissionSheet)
                DebugSituation.NOTIFICATIONS_OFF -> alerts.onAction(AlertsAction.MainBecameActive)
                // 처음 불러오기가 실패한 전체 화면을 보려고 오늘 화면을 새로 연다
                DebugSituation.SERVER_ERROR ->
                    latestFamily?.let {
                        todayViewModel.onAction(TodayAction.Close)
                        todayViewModel.onAction(TodayAction.Open(it))
                        todayViewModel.onAction(TodayAction.RetryLoad)
                    }
                DebugSituation.OFFLINE, DebugSituation.SESSION_EXPIRED -> Unit
            }
        }
    }
    // 오늘 화면의 토스트는 오늘 탭을 떠나도 띄운다(#21 AC-14, AC-15).
    LaunchedEffect(today.toast?.id) {
        val request = today.toast ?: return@LaunchedEffect
        showTodayToast(request.toast, toast, resources, todayViewModel::onAction)
        todayViewModel.onAction(TodayAction.ToastShown(request.id))
    }
    Box(Modifier.fillMaxSize()) {
        ToastHost(state = toast) {
            val current = family
            if (current != null) {
                // 가족이 바뀌면 가족 탭에 쌓은 화면과 뷰모델을 새로 만든다(#35 AC-24).
                key(current.id) {
                    FamilyTabHost(
                        flow = flow,
                        family = current,
                        links = links,
                        history = { modifier ->
                            if (history.familyId == current.id) {
                                HistoryScreen(history, historyViewModel::onAction, flow::openFamilySwitch, modifier)
                            }
                        },
                        today = { modifier, onAddMedication, onRegisterPet ->
                            // 뷰모델이 새 가족을 열기 전의 한 프레임에는 앞 가족의 값을 그리지 않는다.
                            if (today.familyId == current.id) {
                                TodayScreen(
                                    today,
                                    todayViewModel::onAction,
                                    flow::openFamilySwitch,
                                    modifier,
                                    onAddMedication,
                                    onRegisterPet,
                                )
                            }
                        },
                    )
                }
            } else {
                FamilyLoading()
            }
        }
        // 가족을 불러온 뒤에 시트를 연다. 디버그 시작 화면(familySwitch)이 불러오기 전에 열어도 기다린다.
        FamilySwitchHost(flow = flow, isPresented = showsSwitch && family != null)
        // 복용 시트와 다이얼로그는 탭 바 위에 띄운다. 가족을 바꾸면 상태가 새로 만들어져 닫힌다(#22 AC-23).
        DoseSheetHost(state = today, onAction = todayViewModel::onAction)
        cover?.let { entry ->
            // 덮은 화면은 page 바탕이라 상태 바 아이콘을 모드에 맞춘다.
            StatusBarIcons(light = YakTheme.colors.isDark)
            Box(Modifier.fillMaxSize().background(YakTheme.colors.page).testTag("FamilyCover")) {
                val setup = petSetup
                if (setup != null) PetSetup(family = setup, isCover = true) else FamilyHost(flow = flow, links = links, entry = entry)
            }
        }
    }
}

@Composable
private fun FamilySwitchHost(
    flow: AppFlow,
    isPresented: Boolean,
    viewModel: FamilySwitchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 시트가 열릴 때마다 가족 목록과 지금 가족을 다시 읽는다
    LaunchedEffect(isPresented) { if (isPresented) viewModel.onAction(FamilySwitchAction.Load) }
    AppSheet(isPresented = isPresented, onDismiss = flow::closeFamilySwitch) {
        FamilySwitchSheet(
            state = state,
            onAction = viewModel::onAction,
            onCreate = { flow.startFamily(FamilyEntry.CREATE) },
            onJoin = { flow.startFamily(FamilyEntry.JOIN) },
            subtitle = viewModel::subtitle,
        )
    }
}

/** 지금 가족을 불러오는 동안의 빈 화면. 불러오지 못하면 전체 화면 오류다(#39 AC-13). */
@Composable
private fun FamilyLoading(viewModel: FamilyLoadViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.onAction(FamilyLoadAction.Load) }
    Box(Modifier.fillMaxSize().background(YakTheme.colors.page).testTag("FamilyLoading")) {
        if (state.error != null) {
            FullScreenError(
                title = stringResource(R.string.load_failed_title),
                message = stringResource(R.string.load_failed_message),
                retryTitle = stringResource(R.string.common_retry),
                onRetry = { viewModel.onAction(FamilyLoadAction.Load) },
            )
        }
    }
}
