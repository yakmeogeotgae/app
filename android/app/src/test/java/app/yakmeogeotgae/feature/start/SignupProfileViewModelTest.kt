package app.yakmeogeotgae.feature.start

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchOptionsStore
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SignupProfileViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val tokenStore = InMemoryTokenStore()
    private val flow = AppFlow().apply { startSignup(SocialProvider.KAKAO, "social-token") }

    private fun viewModel(
        api: MockApiClient = MockApiClient(socialAccountSignedUp = false),
        options: LaunchOptions = LaunchOptions(),
    ) = SignupProfileViewModel(AuthRepository(api, tokenStore), flow, LaunchOptionsStore().apply { this.options = options })

    private fun SignupProfileViewModel.fill(
        icon: String = "cloud",
        nickname: String = "태풍",
    ) {
        onAction(SignupProfileAction.SelectIcon(icon))
        onAction(SignupProfileAction.ChangeNickname(nickname))
    }

    @Test
    fun `처음 열면 아이콘을 골라 두지 않았고 시작하기가 꺼져 있고 오류가 없다 (#19 AC-15)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            val state = viewModel.state.value

            assertNull(state.selectedIcon)
            assertFalse(state.canSubmit)
            assertNull(state.visibleError)
            advanceUntilIdle()
            assertNull(viewModel.state.value.visibleError)
        }

    @Test
    fun `글자 수는 줄인 값의 코드 포인트로 센다 (#19 AC-16)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(SignupProfileAction.ChangeNickname("  콩이   누나 "))

            assertEquals(5, viewModel.state.value.count)
            assertEquals(30, viewModel.state.value.maxLength)
        }

    @Test
    fun `모두 지우면 0점4초 뒤에 빈 오류를 보여 준다 (#19 AC-17)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(SignupProfileAction.ChangeNickname("태풍"))
            viewModel.onAction(SignupProfileAction.ChangeNickname(""))

            advanceTimeBy(399)
            runCurrent()
            assertNull(viewModel.state.value.visibleError)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(NicknameError.EMPTY, viewModel.state.value.visibleError)
        }

    @Test
    fun `공백만 적어도 빈 오류다 (#19 AC-17)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(SignupProfileAction.ChangeNickname("   "))
            advanceUntilIdle()

            assertEquals(NicknameError.EMPTY, viewModel.state.value.visibleError)
        }

    @Test
    fun `입력을 이어 가면 오류를 보여 주지 않고 마지막 입력의 0점4초 뒤에 판단한다 (#19 AC-17, 10-exceptions 0절)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(SignupProfileAction.ChangeNickname("ㅌ"))
            advanceTimeBy(300)
            viewModel.onAction(SignupProfileAction.ChangeNickname("태"))
            advanceUntilIdle()

            assertNull(viewModel.state.value.visibleError)
        }

    @Test
    fun `30자는 받고 31자는 0점4초 뒤 길이 오류다 (#19 AC-18)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.fill(nickname = "가".repeat(30))
            advanceUntilIdle()
            assertNull(viewModel.state.value.visibleError)
            assertTrue(viewModel.state.value.canSubmit)

            viewModel.onAction(SignupProfileAction.ChangeNickname("가".repeat(31)))
            assertEquals("가".repeat(31), viewModel.state.value.nickname)
            assertNull(viewModel.state.value.visibleError)
            advanceUntilIdle()

            assertEquals(NicknameError.TOO_LONG, viewModel.state.value.visibleError)
            assertEquals(31, viewModel.state.value.count)
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `쓸 수 없는 문자가 있으면 0점4초 뒤 문자 오류다 (#19 AC-19)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(SignupProfileAction.ChangeNickname("누나!"))
            advanceUntilIdle()

            assertEquals(NicknameError.INVALID_CHARACTERS, viewModel.state.value.visibleError)
        }

    @Test
    fun `규칙에 맞게 고치면 오류가 바로 사라진다 (#19 AC-19)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(SignupProfileAction.ChangeNickname("누나!"))
            advanceUntilIdle()

            viewModel.onAction(SignupProfileAction.ChangeNickname("누나"))

            assertNull(viewModel.state.value.visibleError)
        }

    @Test
    fun `아이콘과 맞는 닉네임이 모두 있어야 시작하기가 켜진다 (#19 AC-20)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(SignupProfileAction.ChangeNickname("콩이 누나"))
            assertFalse(viewModel.state.value.canSubmit)

            viewModel.onAction(SignupProfileAction.SelectIcon("moon"))
            assertTrue(viewModel.state.value.canSubmit)

            viewModel.onAction(SignupProfileAction.ChangeNickname("ㅋㅋ"))
            assertFalse(viewModel.state.value.canSubmit)
        }

    @Test
    fun `시작하기를 누르면 가입하고 토큰을 저장한 뒤 가족 시작으로 간다 (#19 AC-21)`() =
        runTest(main.dispatcher) {
            val api = MockApiClient(socialAccountSignedUp = false)
            val viewModel = viewModel(api = api)
            viewModel.fill(icon = "star", nickname = "  콩이   누나 ")

            viewModel.onAction(SignupProfileAction.Submit)
            advanceUntilIdle()

            assertEquals(AppPhase.FAMILY_START, flow.phase.value)
            assertNotNull(tokenStore.load())
            assertEquals("콩이 누나", api.me().nickname)
            assertEquals("star", api.me().icon)
            assertNull(flow.signupDraft)
        }

    @Test
    fun `가입이 실패하면 저장하지 못했어요를 보여 주고 적은 내용은 그대로다 (#19 AC-22)`() =
        runTest(main.dispatcher) {
            val api = MockApiClient(socialAccountSignedUp = false)
            api.simulateFailure(IOException("offline"))
            val viewModel = viewModel(api = api)
            viewModel.fill()

            viewModel.onAction(SignupProfileAction.Submit)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertTrue(state.showsSaveFailure)
            assertEquals("태풍", state.nickname)
            assertEquals("cloud", state.selectedIcon)
            assertFalse(state.isSubmitting)
            assertEquals(AppPhase.SPLASH, flow.phase.value)
            assertNull(tokenStore.load())
        }

    @Test
    fun `저장 실패 뒤 다시 시도하면 다시 가입을 요청한다 (#19 AC-22)`() =
        runTest(main.dispatcher) {
            val api = MockApiClient(socialAccountSignedUp = false)
            api.simulateFailure(ApiError.Server)
            val viewModel = viewModel(api = api)
            viewModel.fill()
            viewModel.onAction(SignupProfileAction.Submit)
            advanceUntilIdle()

            api.simulateFailure(null)
            viewModel.onAction(SignupProfileAction.Retry)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showsSaveFailure)
            assertEquals(AppPhase.FAMILY_START, flow.phase.value)
        }

    @Test
    fun `저장 실패를 닫으면 다이얼로그만 사라진다 (#19 AC-22)`() =
        runTest(main.dispatcher) {
            val api = MockApiClient(socialAccountSignedUp = false)
            api.simulateFailure(ApiError.Server)
            val viewModel = viewModel(api = api)
            viewModel.fill()
            viewModel.onAction(SignupProfileAction.Submit)
            advanceUntilIdle()

            viewModel.onAction(SignupProfileAction.DismissSaveFailure)

            assertFalse(viewModel.state.value.showsSaveFailure)
            assertEquals("태풍", viewModel.state.value.nickname)
        }

    @Test
    fun `가입이 409면 로그인해 들어간다 (#19 AC-23)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel(api = MockApiClient(socialAccountSignedUp = true))
            viewModel.fill()

            viewModel.onAction(SignupProfileAction.Submit)
            advanceUntilIdle()

            assertEquals(AppPhase.MAIN, flow.phase.value)
        }

    @Test
    fun `가입 중에 다시 누르면 요청을 한 번만 보낸다 (#19 AC-21)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            viewModel.fill()

            viewModel.onAction(SignupProfileAction.Submit)
            assertTrue(viewModel.state.value.isSubmitting)
            assertFalse(viewModel.state.value.canSubmit)
            viewModel.onAction(SignupProfileAction.Submit)
            advanceUntilIdle()

            assertEquals(AppPhase.FAMILY_START, flow.phase.value)
        }

    @Test
    fun `시안 채움 인자로 열면 구름 아이콘과 닉네임 태풍으로 연다`() =
        runTest(main.dispatcher) {
            val state = viewModel(options = LaunchOptions(fillsDesignSample = true)).state.value

            assertEquals("cloud", state.selectedIcon)
            assertEquals("태풍", state.nickname)
        }
}
