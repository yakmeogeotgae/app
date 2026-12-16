package app.yakmeogeotgae.feature.family

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.ComponentSize
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.CodeInput
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.flow.JoinRejection

/** B2-JoinCode. 가족장에게 받은 6자리 코드를 넣는다(FAM-11, FAM-13, FAM-14, FAM-21). */
@Composable
fun JoinCodeScreen(
    onBack: () -> Unit,
    viewModel: JoinCodeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // 경로에 다시 그려질 때마다 부른다. 참여 확인에서 돌아오면 이때 거절을 보여 준다.
    LaunchedEffect(Unit) { viewModel.onAction(JoinCodeAction.Appear) }
    JoinCodeContent(state = state, onBack = onBack, onAction = viewModel::onAction)
}

@Composable
fun JoinCodeContent(
    state: JoinCodeUiState,
    onBack: () -> Unit,
    onAction: (JoinCodeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val hasDialog = state.showsSaveFailure || state.alreadyJoined != null
    Column(modifier.fillMaxSize().background(colors.page).testTag("JoinCodeScreen")) {
        AppTopBar(
            title = "",
            leading = AppTopBarLeading.Back,
            onLeading = onBack,
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Space.screen),
        ) {
            PageTitle(
                title = stringResource(R.string.join_code_title),
                message = stringResource(R.string.join_code_message),
                modifier = Modifier.padding(top = Space.s16, bottom = Space.s24),
            )
            CodeInput(
                label = stringResource(R.string.join_code_label),
                code = state.code,
                onCodeChange = { onAction(JoinCodeAction.ChangeCode(it)) },
                // 잠금은 오류(miss)가 아니라 꺼진 칸으로 그린다(14-components 6절 잠김)
                isError = state.isError && !state.isLocked,
                onComplete = { onAction(JoinCodeAction.Submit(it)) },
                // 다이얼로그가 떠 있는 동안에도 키보드를 내린다
                isLocked = state.isLocked || hasDialog,
                focusesOnAppear = true,
                modifier = Modifier.testTag("JoinCodeInput"),
            )
            JoinCodeMessage(state = state, modifier = Modifier.padding(top = Space.s12, bottom = Space.s16))
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(JoinCodeAction.DismissSaveFailure) },
        onRetry = { onAction(JoinCodeAction.Retry) },
    )
    AlreadyJoinedDialog(family = state.alreadyJoined, onConfirm = { onAction(JoinCodeAction.ConfirmAlreadyJoined) })
}

/** `이미 참여한 가족이에요` (10-exceptions 2절). 확인 하나다. 바깥을 눌러 닫아도 그 가족으로 간다. */
@Composable
private fun AlreadyJoinedDialog(
    family: Family?,
    onConfirm: () -> Unit,
) {
    val title = stringResource(R.string.join_already_title)
    val message = family?.let { stringResource(R.string.join_already_message, it.name) }
    val ok = stringResource(R.string.common_ok)
    val currentConfirm by rememberUpdatedState(onConfirm)
    val dialog =
        remember(message, title, ok) {
            message?.let {
                AppDialogContent(
                    title = title,
                    message = it,
                    actions = AppDialogActions.Single(AppDialogButton(ok, ButtonKind.Primary) { currentConfirm() }),
                )
            }
        }
    AppDialog(content = dialog, onDismiss = { currentConfirm() })
}

/** 칸 아래 줄: 안내, 오류, 잠금 (10-exceptions 2절) */
@Composable
private fun JoinCodeMessage(
    state: JoinCodeUiState,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    val error = state.error
    Column(
        modifier.semantics(mergeDescendants = true) {}.testTag("JoinCodeMessage"),
        verticalArrangement = Arrangement.spacedBy(Space.s4),
    ) {
        when {
            state.isLocked -> {
                IconLine(AppIcons.warn, stringResource(R.string.join_locked_title), colors.miss, AppType.waitNote)
                // 잠김: 자물쇠 아이콘 + sub 글자(14-components 6절)
                val minutes = (state.remainingSeconds / SECONDS_PER_MINUTE).toInt()
                val seconds = (state.remainingSeconds % SECONDS_PER_MINUTE).toInt()
                IconLine(AppIcons.lock, stringResource(R.string.join_locked_remaining, minutes, seconds), colors.sub, AppType.sub13)
            }
            error != null -> IconLine(AppIcons.warn, stringResource(error.message), colors.miss, AppType.waitNote)
            else -> Text(stringResource(R.string.join_code_hint), style = AppType.sub13, color = colors.hint)
        }
    }
}

/** 입력 오류 줄: 아이콘 14 + 글자. `AppTextField`의 오류 줄과 같다(14-components 6절) */
@Composable
private fun IconLine(
    @DrawableRes icon: Int,
    text: String,
    color: Color,
    style: TextStyle,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s4), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(ComponentSize.fieldErrorIcon))
        Text(text = text, style = style, color = color)
    }
}

private const val SECONDS_PER_MINUTE = 60L

private val JoinRejection.message: Int
    get() =
        when (this) {
            JoinRejection.InvalidCode -> R.string.join_error_invalid
            JoinRejection.Banned -> R.string.join_error_banned
            is JoinRejection.Limited -> R.string.join_locked_title
        }

@Preview(name = "화이트")
@Composable
private fun JoinCodeLightPreview() {
    YakTheme(darkTheme = false) { JoinCodeContent(JoinCodeUiState(code = "KG4A2"), {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun JoinCodeDarkPreview() {
    YakTheme(darkTheme = true) {
        JoinCodeContent(JoinCodeUiState(lockedUntil = java.time.Instant.EPOCH, remainingSeconds = 543, error = null), {}, {})
    }
}
