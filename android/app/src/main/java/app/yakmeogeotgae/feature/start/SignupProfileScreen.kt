package app.yakmeogeotgae.feature.start

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.ProfileIconGrid
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.domain.member.NicknameError

/** A2-SignupProfile. 아이콘 8개 중 하나를 고르고 닉네임을 정한다(MEM-7, MEM-8, MEM-11). */
@Composable
fun SignupProfileScreen(
    onBack: () -> Unit,
    viewModel: SignupProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SignupProfileContent(state = state, onBack = onBack, onAction = viewModel::onAction)
}

@Composable
fun SignupProfileContent(
    state: SignupProfileUiState,
    onBack: () -> Unit,
    onAction: (SignupProfileAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            // 키보드가 올라오면 시작하기가 키보드 위로 올라온다. 내비게이션 바 몫은 BottomCTA가 더한다.
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .testTag("SignupProfileScreen"),
    ) {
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
                title = stringResource(R.string.signup_title),
                message = stringResource(R.string.signup_message),
                modifier = Modifier.padding(top = Space.s16),
            )
            ProfileIconGrid(
                selection = state.selectedIcon,
                onSelect = { onAction(SignupProfileAction.SelectIcon(it)) },
                modifier = Modifier.padding(top = Space.s20, bottom = Space.s16),
            )
            AppTextField(
                value = state.nickname,
                onValueChange = { onAction(SignupProfileAction.ChangeNickname(it)) },
                label = stringResource(R.string.signup_nickname_label),
                hint = stringResource(R.string.signup_nickname_hint),
                error = state.visibleError?.let { stringResource(it.message) },
                limit = state.maxLength,
                count = state.count,
                modifier = Modifier.padding(bottom = Space.s16).testTag("SignupNickname"),
            )
        }
        BottomCTA {
            AppButton(
                text = stringResource(R.string.signup_start),
                onClick = { onAction(SignupProfileAction.Submit) },
                enabled = state.canSubmit,
                modifier = Modifier.testTag("SignupStart"),
            )
        }
    }
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { onAction(SignupProfileAction.DismissSaveFailure) },
        onRetry = { onAction(SignupProfileAction.Retry) },
        retryKind = ButtonKind.Dark,
    )
}

/** 칸 아래의 빨간 오류 문구(10-exceptions 1절) */
@get:StringRes
private val NicknameError.message: Int
    get() =
        when (this) {
            NicknameError.EMPTY -> R.string.signup_error_empty
            NicknameError.INVALID_CHARACTERS -> R.string.signup_error_invalid
            NicknameError.TOO_LONG -> R.string.signup_error_too_long
        }

@Preview(name = "화이트")
@Composable
private fun SignupProfileLightPreview() {
    YakTheme(darkTheme = false) { SignupProfileContent(SignupProfileUiState(selectedIcon = "cloud", nickname = "태풍"), {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun SignupProfileDarkPreview() {
    YakTheme(darkTheme = true) {
        SignupProfileContent(SignupProfileUiState(nickname = "누나!", visibleError = NicknameError.INVALID_CHARACTERS), {}, {})
    }
}
