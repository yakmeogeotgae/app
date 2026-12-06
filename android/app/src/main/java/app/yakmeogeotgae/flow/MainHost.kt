package app.yakmeogeotgae.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppSheet
import app.yakmeogeotgae.core.designsystem.component.AppToastItem
import app.yakmeogeotgae.core.designsystem.component.ToastHost
import app.yakmeogeotgae.core.designsystem.component.rememberToastState
import app.yakmeogeotgae.feature.family.FamilyLoadAction
import app.yakmeogeotgae.feature.family.FamilyLoadViewModel
import app.yakmeogeotgae.feature.family.FamilySwitchAction
import app.yakmeogeotgae.feature.family.FamilySwitchSheet
import app.yakmeogeotgae.feature.family.FamilySwitchViewModel

/**
 * 탭 화면과 그 위의 가족 바꾸기 시트(B7), 덮어 연 가족 흐름, 토스트. iOS `MainView`와 같다.
 * 지금 가족이 없으면 마지막으로 본 가족을 불러온다(#20 AC-36).
 */
@Composable
fun MainHost(flow: AppFlow) {
    val family by flow.currentFamily.collectAsStateWithLifecycle()
    val showsSwitch by flow.showsFamilySwitch.collectAsStateWithLifecycle()
    val cover by flow.familyCover.collectAsStateWithLifecycle()
    val petSetup by flow.petSetupFamily.collectAsStateWithLifecycle()
    val toast = rememberToastState()
    val resources = LocalResources.current
    LaunchedEffect(family) {
        when (val pending = flow.consumeToast()) {
            is FamilyToast.Joined ->
                toast.show(
                    AppToastItem(AppIcons.check, resources.getString(R.string.join_done_toast, pending.familyName)),
                )
            null -> Unit
        }
    }
    Box(Modifier.fillMaxSize()) {
        ToastHost(state = toast) {
            val current = family
            if (current != null) {
                // 가족이 바뀌면 가족 탭에 쌓은 화면과 뷰모델을 새로 만든다(#35 AC-24).
                key(current.id) { FamilyTabHost(flow = flow, family = current) }
            } else {
                FamilyLoading()
            }
        }
        // 가족을 불러온 뒤에 시트를 연다. 디버그 시작 화면(familySwitch)이 불러오기 전에 열어도 기다린다.
        FamilySwitchHost(flow = flow, isPresented = showsSwitch && family != null)
        cover?.let { entry ->
            Box(Modifier.fillMaxSize().background(YakTheme.colors.page).testTag("FamilyCover")) {
                val setup = petSetup
                if (setup != null) PetSetup(family = setup, isCover = true) else FamilyHost(flow = flow, entry = entry)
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
        )
    }
}

/** 지금 가족을 불러오는 동안의 빈 화면. 오류 화면은 #39에서 더한다. */
@Composable
private fun FamilyLoading(viewModel: FamilyLoadViewModel = hiltViewModel()) {
    LaunchedEffect(Unit) { viewModel.onAction(FamilyLoadAction.Load) }
    Box(Modifier.fillMaxSize().background(YakTheme.colors.page).testTag("FamilyLoading"))
}
