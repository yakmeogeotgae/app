package app.yakmeogeotgae.feature.start

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.flow.SignupDraft
import app.yakmeogeotgae.platform.SocialLoginError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val flow = AppFlow().apply { go(app.yakmeogeotgae.core.data.auth.LaunchDestination.LOGIN) }
    private val tokenStore = InMemoryTokenStore()

    private fun viewModel(
        api: MockApiClient = MockApiClient(),
        social: FakeSocialLoginClient = FakeSocialLoginClient(),
    ) = LoginViewModel(social, AuthRepository(api, tokenStore), flow)

    @Test
    fun `회원인 소셜 계정으로 시작하면 토큰을 저장하고 탭 화면으로 간다 (#19 AC-6)`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onAction(LoginAction.SignIn(SocialProvider.KAKAO))

            assertEquals(AppPhase.MAIN, flow.phase.value)
            assertNotNull(tokenStore.load())
            assertFalse(viewModel.state.value.isSigningIn)
        }

    @Test
    fun `회원이 아니면 가입 초안을 두고 약관으로 갈 상태가 된다 (#19 AC-7, MEM-3)`() =
        runTest {
            val viewModel = viewModel(api = MockApiClient(socialAccountSignedUp = false))

            viewModel.onAction(LoginAction.SignIn(SocialProvider.APPLE))

            assertTrue(viewModel.state.value.needsSignup)
            assertEquals(SignupDraft(SocialProvider.APPLE, "social-APPLE"), flow.signupDraft)
            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
            assertNull(tokenStore.load())

            viewModel.onAction(LoginAction.SignupShown)

            assertFalse(viewModel.state.value.needsSignup)
        }

    @Test
    fun `소셜 로그인을 취소하면 아무것도 보이지 않고 머문다 (#19 AC-8)`() =
        runTest {
            val viewModel = viewModel(social = FakeSocialLoginClient(failure = SocialLoginError.Canceled))

            viewModel.onAction(LoginAction.SignIn(SocialProvider.KAKAO))

            assertEquals(LoginUiState(), viewModel.state.value)
            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
        }

    @Test
    fun `소셜 로그인이 실패하면 그 수단의 실패 다이얼로그를 보여 준다 (#19 AC-9)`() =
        runTest {
            val viewModel = viewModel(social = FakeSocialLoginClient(failure = SocialLoginError.Failed))

            viewModel.onAction(LoginAction.SignIn(SocialProvider.KAKAO))

            assertEquals(SocialProvider.KAKAO, viewModel.state.value.failedProvider)
            assertEquals(AppPhase.ONBOARDING, flow.phase.value)

            viewModel.onAction(LoginAction.DismissFailure)

            assertNull(viewModel.state.value.failedProvider)
        }

    @Test
    fun `로그인 API가 실패하면 실패 다이얼로그를 보여 주고 토큰을 남기지 않는다 (#19 AC-9)`() =
        runTest {
            val api = MockApiClient()
            api.simulateFailure(ApiError.Server)
            val viewModel = viewModel(api = api)

            viewModel.onAction(LoginAction.SignIn(SocialProvider.APPLE))

            assertEquals(SocialProvider.APPLE, viewModel.state.value.failedProvider)
            assertNull(tokenStore.load())
            assertFalse(viewModel.state.value.isSigningIn)
        }

    @Test
    fun `로그인 중에 다시 누르면 요청을 한 번만 보낸다 (#19 AC-10)`() =
        runTest {
            val gate = CompletableDeferred<Unit>()
            val social = FakeSocialLoginClient(gate = gate)
            val viewModel = viewModel(social = social)

            viewModel.onAction(LoginAction.SignIn(SocialProvider.KAKAO))
            assertTrue(viewModel.state.value.isSigningIn)
            viewModel.onAction(LoginAction.SignIn(SocialProvider.KAKAO))
            viewModel.onAction(LoginAction.SignIn(SocialProvider.APPLE))
            gate.complete(Unit)

            assertEquals(1, social.calls)
            assertEquals(AppPhase.MAIN, flow.phase.value)
        }
}
