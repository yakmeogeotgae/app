package app.yakmeogeotgae.feature.start

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.Haptic
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.Strokes
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.AppTextField
import app.yakmeogeotgae.core.designsystem.component.AppTopBar
import app.yakmeogeotgae.core.designsystem.component.AppTopBarLeading
import app.yakmeogeotgae.core.designsystem.component.BottomCTA
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.MemberAvatar
import app.yakmeogeotgae.core.designsystem.component.PageTitle
import app.yakmeogeotgae.core.designsystem.pressScale
import app.yakmeogeotgae.core.designsystem.rememberHaptic
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.member.ProfileIcons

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
    SaveFailureDialog(shows = state.showsSaveFailure, onAction = onAction)
}

/** `저장하지 못했어요`(10-exceptions 7절). 왼쪽 닫기, 오른쪽 다시 시도. */
@Composable
private fun SaveFailureDialog(
    shows: Boolean,
    onAction: (SignupProfileAction) -> Unit,
) {
    val title = stringResource(R.string.save_failed_title)
    val message = stringResource(R.string.save_failed_message)
    val close = stringResource(app.yakmeogeotgae.core.designsystem.R.string.common_close)
    val retry = stringResource(R.string.common_retry)
    val dialog =
        remember(shows, title, message, close, retry) {
            if (!shows) {
                null
            } else {
                AppDialogContent(
                    title = title,
                    message = message,
                    actions =
                        AppDialogActions.Pair(
                            cancel = AppDialogButton(close, ButtonKind.Secondary),
                            confirm = AppDialogButton(retry, ButtonKind.Dark) { onAction(SignupProfileAction.Retry) },
                        ),
                )
            }
        }
    AppDialog(content = dialog, onDismiss = { onAction(SignupProfileAction.DismissSaveFailure) })
}

/** 회원 아이콘 8개, 4개씩 두 줄. 고른 아이콘은 accent 링(A2). */
@Composable
private fun ProfileIconGrid(
    selection: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s8)) {
        ICON_ROWS.forEach { row ->
            Row {
                row.forEach { (code, icon) ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ProfileIconButton(code = code, icon = icon, isSelected = selection == code, onSelect = onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileIconButton(
    code: String,
    icon: MemberIcon,
    isSelected: Boolean,
    onSelect: (String) -> Unit,
) {
    val colors = YakTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptic = rememberHaptic()
    val name = stringResource(icon.accessibilityName)
    Box(
        modifier =
            Modifier
                .size(StartLayout.profileIconRing)
                .pressScale(interactionSource)
                .selectable(selected = isSelected, interactionSource = interactionSource, indication = null, role = Role.RadioButton) {
                    if (!isSelected) haptic(Haptic.Selection)
                    onSelect(code)
                }.then(if (isSelected) Modifier.border(Strokes.avatarRing, colors.accent, CircleShape) else Modifier)
                .semantics { contentDescription = name }
                .testTag("ProfileIcon-$code"),
        contentAlignment = Alignment.Center,
    ) {
        MemberAvatar(icon = icon, size = StartLayout.profileIcon)
    }
}

private const val COLUMNS = 4

/** 회원 아이콘 코드(`sun` …)와 그림을 4개씩 나눈 줄. 한 번만 만든다. 그림이 없는 코드는 뺀다. */
private val ICON_ROWS: List<List<Pair<String, MemberIcon>>> =
    ProfileIcons.all
        .mapNotNull { code -> MemberIcon.entries.firstOrNull { it.name.equals(code, ignoreCase = true) }?.let { code to it } }
        .chunked(COLUMNS)

/** 읽어 주는 아이콘 이름 */
@get:StringRes
private val MemberIcon.accessibilityName: Int
    get() =
        when (this) {
            MemberIcon.Sun -> R.string.member_icon_sun
            MemberIcon.Flower -> R.string.member_icon_flower
            MemberIcon.Leaf -> R.string.member_icon_leaf
            MemberIcon.Cloud -> R.string.member_icon_cloud
            MemberIcon.Star -> R.string.member_icon_star
            MemberIcon.Moon -> R.string.member_icon_moon
            MemberIcon.Heart -> R.string.member_icon_heart
            MemberIcon.Drop -> R.string.member_icon_drop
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
