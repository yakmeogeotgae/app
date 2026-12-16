package app.yakmeogeotgae.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.OfflineRetryToast
import app.yakmeogeotgae.R
import app.yakmeogeotgae.RoundCheck
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppShapes
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.Sizes
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.feature.start.StartLayout

/** G6-Withdraw. */
@Composable
fun WithdrawScreen(
    onBack: () -> Unit,
    onMissing: () -> Unit,
    onCancel: () -> Unit,
    viewModel: WithdrawViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.isMissing) { if (state.isMissing) onMissing() }
    OfflineRetryToast(
        id = state.offlineToast,
        onShown = { viewModel.onAction(WithdrawAction.ToastShown(it)) },
        onRetry = { viewModel.onAction(WithdrawAction.Retry) },
    )
    WithdrawContent(state = state, onAction = viewModel::onAction, onBack = onBack, onCancel = onCancel)
}

@Composable
fun WithdrawContent(
    state: WithdrawUiState,
    onAction: (WithdrawAction) -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(modifier.fillMaxSize().background(colors.page).testTag("WithdrawScreen")) {
        AppTopBar(title = "", onLeading = onBack, modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars))
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen)
                .padding(bottom = Space.s24),
        ) {
            PageTitle(stringResource(R.string.withdraw_title), modifier = Modifier.padding(top = Space.s16))
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = Space.s16)
                    .background(colors.soft, AppShapes.card)
                    .padding(Space.s16),
                verticalArrangement = Arrangement.spacedBy(SettingsLayout.withdrawItemGap),
            ) {
                NoticeItem(AnnotatedString(stringResource(R.string.withdraw_item_delete)))
                NoticeItem(boldMarked(stringResource(R.string.withdraw_item_records)))
                NoticeItem(AnnotatedString(stringResource(R.string.withdraw_item_final)))
            }
            ConfirmCheck(
                isOn = state.confirmed,
                onToggle = { onAction(WithdrawAction.ToggleConfirm) },
                modifier = Modifier.padding(top = Space.s8),
            )
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.withdraw_button),
                onClick = { onAction(WithdrawAction.Withdraw) },
                kind = ButtonKind.DangerSolid,
                enabled = state.canWithdraw,
                modifier = Modifier.testTag("WithdrawButton"),
            )
            AppButton(
                text = stringResource(R.string.common_cancel),
                onClick = onCancel,
                kind = ButtonKind.Ghost,
                modifier = Modifier.testTag("WithdrawCancel"),
            )
        }
    }
}

/** `**탈퇴한 회원**`처럼 두 별표 사이를 굵게 한다. iOS의 마크다운 문구와 같은 값을 쓴다. */
private fun boldMarked(text: String): AnnotatedString =
    buildAnnotatedString {
        text.split("**").forEachIndexed { index, part ->
            if (index % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) } else append(part)
        }
    }

/** miss 색 정보 아이콘과 글(G6, 10-exceptions 1절 `탈퇴 확인`). */
@Composable
private fun NoticeItem(text: AnnotatedString) {
    val colors = YakTheme.colors
    Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Space.s10)) {
        // 아이콘을 첫 줄 높이의 가운데에 둔다(G6). 한 줄 높이는 같은 글자의 빈 줄로 잰다.
        Box(contentAlignment = Alignment.Center) {
            Text(" ", style = AppType.body)
            Icon(painterResource(AppIcons.info), contentDescription = null, tint = colors.miss, modifier = Modifier.size(Sizes.iconButton))
        }
        Text(text, style = AppType.body, color = colors.text, modifier = Modifier.weight(1f))
    }
}

/** `위 내용을 확인했어요` 둥근 체크(G6). */
@Composable
private fun ConfirmCheck(
    isOn: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.touch)
            .pressScale(interactionSource)
            .toggleable(value = isOn, interactionSource = interactionSource, indication = null, role = Role.Checkbox) {
                haptic(Haptic.Selection)
                onToggle()
            }.testTag("WithdrawConfirm"),
        horizontalArrangement = Arrangement.spacedBy(Space.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundCheck(isOn = isOn, size = StartLayout.allAgreeCheck)
        Text(stringResource(R.string.withdraw_check), style = AppType.bodyStrong, color = YakTheme.colors.text)
    }
}

@Preview(name = "화이트")
@Composable
private fun WithdrawLightPreview() {
    YakTheme(darkTheme = false) { WithdrawContent(WithdrawUiState(confirmed = true), {}, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun WithdrawDarkPreview() {
    YakTheme(darkTheme = true) { WithdrawContent(WithdrawUiState(), {}, {}, {}) }
}
