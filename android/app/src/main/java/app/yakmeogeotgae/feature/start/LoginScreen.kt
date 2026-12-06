package app.yakmeogeotgae.feature.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.designsystem.AppIcons
import app.yakmeogeotgae.core.designsystem.AppType
import app.yakmeogeotgae.core.designsystem.MascotMood
import app.yakmeogeotgae.core.designsystem.Space
import app.yakmeogeotgae.core.designsystem.YakTheme
import app.yakmeogeotgae.core.designsystem.component.AppButton
import app.yakmeogeotgae.core.designsystem.component.AppDialog
import app.yakmeogeotgae.core.designsystem.component.AppDialogActions
import app.yakmeogeotgae.core.designsystem.component.AppDialogButton
import app.yakmeogeotgae.core.designsystem.component.AppDialogContent
import app.yakmeogeotgae.core.designsystem.component.ButtonKind
import app.yakmeogeotgae.core.designsystem.component.Mascot
import app.yakmeogeotgae.core.domain.auth.SocialProvider

/** App-1-Login. 카카오로 시작하기, Apple로 시작하기(MEM-1). 회원이 아니면 [onNeedsSignup]으로 약관에 간다. */
@Composable
fun LoginScreen(
    onNeedsSignup: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.needsSignup) {
        if (state.needsSignup) {
            viewModel.onAction(LoginAction.SignupShown)
            onNeedsSignup()
        }
    }
    LoginContent(state = state, onAction = viewModel::onAction)
}

@Composable
fun LoginContent(
    state: LoginUiState,
    onAction: (LoginAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize().testTag("LoginScreen")) {
        IntroBackground(hillHeight = StartLayout.loginHillHeight)
        BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            val minHeight = maxHeight
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        // 화면 높이는 최소 높이다. 큰 글자에서 내용이 더 길면 스크롤된다(AC-27).
                        .heightIn(min = minHeight)
                        .padding(horizontal = Space.screen)
                        .padding(bottom = Space.s8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.heightIn(min = Space.s24).weight(1f))
                LoginIntro()
                Spacer(Modifier.heightIn(min = Space.s24).weight(1f))
                Spacer(Modifier.heightIn(min = Space.s24).weight(1f))
                LoginActions(isSigningIn = state.isSigningIn, onSignIn = { onAction(LoginAction.SignIn(it)) })
            }
        }
    }
    val failed = state.failedProvider
    val titleText = stringResource(R.string.login_failed_title)
    val messageText =
        stringResource(if (failed == SocialProvider.APPLE) R.string.login_failed_message_apple else R.string.login_failed_message_kakao)
    val okText = stringResource(R.string.common_ok)
    val dialog =
        remember(failed, titleText, messageText, okText) {
            failed?.let { AppDialogContent(titleText, messageText, AppDialogActions.Single(AppDialogButton(okText, ButtonKind.Primary))) }
        }
    AppDialog(content = dialog, onDismiss = { onAction(LoginAction.DismissFailure) })
}

/** 마스코트, 앱 이름, 소개 두 줄 */
@Composable
private fun LoginIntro() {
    val colors = YakTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Mascot(
            mood = MascotMood.Happy,
            size = StartLayout.loginMascot,
            sticker = true,
            modifier = Modifier.padding(bottom = StartLayout.mascotToTitle),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s8)) {
            Text(
                text = stringResource(R.string.app_name),
                style = StartFont.loginBrand,
                color = colors.onAccent,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.login_intro), style = AppType.bodyStrong, color = colors.onAccent, textAlign = TextAlign.Center)
        }
    }
}

/** 시작 버튼 두 개와 아래 안내. 로그인 중에는 누름을 받지 않는다(AC-10). */
@Composable
private fun LoginActions(
    isSigningIn: Boolean,
    onSignIn: (SocialProvider) -> Unit,
) {
    val colors = YakTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s10),
    ) {
        AppButton(
            text = stringResource(R.string.login_kakao),
            onClick = { if (!isSigningIn) onSignIn(SocialProvider.KAKAO) },
            kind = ButtonKind.Kakao,
            icon = AppIcons.kakao,
            modifier = Modifier.testTag("LoginKakao"),
        )
        AppButton(
            text = stringResource(R.string.login_apple),
            onClick = { if (!isSigningIn) onSignIn(SocialProvider.APPLE) },
            kind = ButtonKind.Apple,
            icon = AppIcons.apple,
            modifier = Modifier.testTag("LoginApple"),
        )
        Text(
            text = stringResource(R.string.login_note),
            style = AppType.sub13,
            color = colors.onAccent.copy(alpha = StartLayout.INTRO_NOTE_ALPHA),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Space.s8),
        )
    }
}

@Preview(name = "화이트")
@Composable
private fun LoginLightPreview() {
    YakTheme(darkTheme = false) { LoginContent(LoginUiState(), {}) }
}

@Preview(name = "다크")
@Composable
private fun LoginDarkPreview() {
    YakTheme(darkTheme = true) { LoginContent(LoginUiState(), {}) }
}
