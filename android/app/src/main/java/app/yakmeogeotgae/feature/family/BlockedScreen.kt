package app.yakmeogeotgae.feature.family

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.ButtonSize
import app.yakmeogeotgae.core.designsystem.component.ButtonWidth
import app.yakmeogeotgae.core.designsystem.component.FullScreenError
import app.yakmeogeotgae.core.designsystem.component.LocalToastState
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.domain.model.BannedMember
import app.yakmeogeotgae.core.domain.model.Family
import java.time.LocalDate

/** G8-Blocked. 가족장이 내보낸 사람의 차단을 푼다(FAM-15, FAM-20). iOS `BlockedScreen`과 같다. */
@Composable
fun BlockedScreen(
    family: Family,
    onBack: () -> Unit,
    viewModel: BlockedViewModel =
        hiltViewModel<BlockedViewModel, BlockedViewModel.Factory>(key = "blocked-${family.id}") { it.create(family) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(BlockedAction.Load)
        onStopOrDispose {}
    }
    val toastState = LocalToastState.current
    val resources = LocalResources.current
    val currentOnAction by rememberUpdatedState<(BlockedAction) -> Unit>(viewModel::onAction)
    LaunchedEffect(state.toast) {
        val shown = state.toast ?: return@LaunchedEffect
        toastState?.show(shown.toItem(resources) { currentOnAction(BlockedAction.RetryLastAction) })
        currentOnAction(BlockedAction.ToastShown(shown.id))
    }
    BlockedContent(state = state, onAction = viewModel::onAction, onBack = onBack)
    UnbanDialogHost(target = state.unbanTarget, onAction = viewModel::onAction)
}

@Composable
fun BlockedContent(
    state: BlockedUiState,
    onAction: (BlockedAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .windowInsetsPadding(WindowInsets.statusBars)
            .testTag("BlockedScreen"),
    ) {
        AppTopBar(title = stringResource(R.string.blocked_title), onLeading = onBack, modifier = Modifier.testTag("BlockedBack"))
        when (state.loadState) {
            LoadState.LOADING -> Spacer(Modifier.weight(1f))
            LoadState.FAILED ->
                FullScreenError(
                    title = stringResource(R.string.load_failed_title),
                    message = stringResource(R.string.load_failed_message),
                    retryTitle = stringResource(R.string.common_retry),
                    onRetry = { onAction(BlockedAction.Load) },
                    modifier = Modifier.weight(1f),
                )
            LoadState.LOADED ->
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = Space.screen),
                    verticalArrangement = Arrangement.spacedBy(Space.s8),
                ) {
                    Text(
                        stringResource(R.string.blocked_message),
                        style = AppType.waitNote,
                        color = colors.hint,
                        modifier = Modifier.padding(top = Space.s12),
                    )
                    Column {
                        state.items.items.forEach { item ->
                            BlockedRow(item = item, isBusy = state.isUnbanning) { onAction(BlockedAction.RequestUnban(item.member)) }
                        }
                    }
                }
        }
    }
}

/** 내보낸 사람 한 줄: 아이콘, 닉네임, 내보낸 날, `차단 풀기`. 글자가 커지면 버튼이 아래로 내려간다. */
@Composable
private fun BlockedRow(
    item: BlockedItem,
    isBusy: Boolean,
    onUnban: () -> Unit,
) {
    val colors = YakTheme.colors
    val icon = remember(item.member.icon) { memberIcon(item.member.icon) }
    FlowRow(
        Modifier
            .fillMaxWidth()
            .padding(vertical = Space.rowVertical)
            .testTag("BlockedRow-${item.id}"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(Space.s8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.padding(end = Space.s12).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(Space.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MemberAvatar(icon = icon, size = Sizes.petAvatarRow)
            Column(verticalArrangement = Arrangement.spacedBy(ComponentSize.hairlineGap)) {
                Text(item.name, style = AppType.rowTitle, color = colors.text)
                item.bannedOn?.let { day ->
                    Text(stringResource(R.string.blocked_date, day.monthValue, day.dayOfMonth), style = AppType.sub14, color = colors.sub)
                }
            }
        }
        AppButton(
            text = stringResource(R.string.blocked_unban),
            onClick = onUnban,
            kind = ButtonKind.Secondary,
            size = ButtonSize.Small,
            width = ButtonWidth.Hug,
            enabled = !isBusy,
            modifier = Modifier.testTag("BlockedUnban-${item.id}"),
        )
    }
}

@Composable
private fun BlockedPreview(darkTheme: Boolean) {
    val minsu = BannedMember("member-minsu", "민수", "star", bannedAt = null)
    val state =
        BlockedUiState(
            loadState = LoadState.LOADED,
            items = BlockedItems(listOf(BlockedItem(minsu, "민수", LocalDate.of(2026, 12, 1)))),
        )
    YakTheme(darkTheme = darkTheme) { BlockedContent(state = state, onAction = {}, onBack = {}) }
}

@Preview(name = "화이트")
@Composable
private fun BlockedScreenLightPreview() = BlockedPreview(darkTheme = false)

@Preview(name = "다크")
@Composable
private fun BlockedScreenDarkPreview() = BlockedPreview(darkTheme = true)
