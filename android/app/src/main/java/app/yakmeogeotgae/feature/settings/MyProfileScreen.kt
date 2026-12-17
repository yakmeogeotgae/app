package app.yakmeogeotgae.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.ProfileIconGrid
import app.yakmeogeotgae.R
import app.yakmeogeotgae.SaveFailureDialog
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarActionStyle
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.model.Member

/** G4-MyProfile. */
@Composable
fun MyProfileScreen(
    onBack: () -> Unit,
    onMissing: () -> Unit,
    viewModel: MyProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.member == null) { if (state.member == null) onMissing() }
    MyProfileContent(state = state, onAction = viewModel::onAction, onBack = onBack)
    SaveFailureDialog(
        shows = state.showsSaveFailure,
        onDismiss = { viewModel.onAction(MyProfileAction.DismissSaveFailure) },
        onRetry = { viewModel.onAction(MyProfileAction.Retry) },
    )
}

@Composable
fun MyProfileContent(
    state: MyProfileUiState,
    onAction: (MyProfileAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = YakTheme.colors
    Column(
        modifier
            .fillMaxSize()
            .background(colors.page)
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            .testTag("MyProfileScreen"),
    ) {
        AppTopBar(
            title = stringResource(R.string.my_profile_title),
            onLeading = onBack,
            actionTitle = stringResource(R.string.my_profile_save),
            actionStyle = if (state.canSave) AppTopBarActionStyle.Accent else AppTopBarActionStyle.Sub,
            isActionEnabled = state.canSave,
            onAction = { onAction(MyProfileAction.Save) },
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = Space.screen)
                .padding(bottom = Space.s24),
        ) {
            val icon = MemberIcon.entries.firstOrNull { it.name.equals(state.selectedIcon, ignoreCase = true) }
            Box(Modifier.fillMaxWidth().padding(top = Space.s16), contentAlignment = Alignment.Center) {
                MemberAvatar(icon = icon, size = SettingsLayout.profileAvatar)
            }
            Text(
                text = stringResource(R.string.my_profile_icon_label),
                style = AppType.label,
                color = colors.sub,
                modifier = Modifier.padding(top = Space.s24).semantics { heading() },
            )
            ProfileIconGrid(
                selection = state.selectedIcon,
                onSelect = { onAction(MyProfileAction.SelectIcon(it)) },
                modifier = Modifier.padding(vertical = Space.s8),
            )
            AppTextField(
                value = state.nickname,
                onValueChange = { onAction(MyProfileAction.ChangeNickname(it)) },
                label = stringResource(R.string.my_profile_nickname_label),
                hint = stringResource(R.string.my_profile_nickname_hint),
                error = state.visibleError?.let { stringResource(it.message) },
                limit = state.maxLength,
                count = state.count,
                modifier = Modifier.testTag("MyProfileNickname"),
            )
        }
    }
}

/** 칸 아래의 빨간 오류 문구(10-exceptions 1절) */
private val NicknameError.message: Int
    get() =
        when (this) {
            NicknameError.EMPTY -> R.string.signup_error_empty
            NicknameError.INVALID_CHARACTERS -> R.string.signup_error_invalid
            NicknameError.TOO_LONG -> R.string.signup_error_too_long
        }

private val previewState = MyProfileUiState(member = Member("me", "태풍", "cloud"), selectedIcon = "cloud", nickname = "태풍")

@Preview(name = "화이트")
@Composable
private fun MyProfileLightPreview() {
    YakTheme(darkTheme = false) { MyProfileContent(previewState, {}, {}) }
}

@Preview(name = "다크")
@Composable
private fun MyProfileDarkPreview() {
    YakTheme(darkTheme = true) { MyProfileContent(previewState, {}, {}) }
}
