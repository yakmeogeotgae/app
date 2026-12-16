package app.yakmeogeotgae.feature.start

import app.yakmeogeotgae.core.data.account.InMemoryLoginProviderStore
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.launch.LaunchScreen
import app.yakmeogeotgae.launch.LaunchSession
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.ZoneOffset

class SplashViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val flow = AppFlow()
    private val saved = AuthTokens(accessToken = "a", refreshToken = "r")

    private fun viewModel(
        api: MockApiClient = MockApiClient(),
        tokenStore: InMemoryTokenStore = InMemoryTokenStore(),
        options: LaunchOptions = LaunchOptions(),
    ) = SplashViewModel(
        AuthRepository(api, tokenStore),
        FamilyRepository(api, InMemoryLastFamilyStore()),
        tokenStore,
        InMemoryLoginProviderStore(),
        api,
        flow,
        LaunchOptionsStore().apply { this.options = options },
        Clock.fixed(MockData.designTime, ZoneOffset.UTC),
    )

    @Test
    fun `토큰이 없으면 로그인으로 간다 (#19 AC-1)`() =
        runTest {
            viewModel()

            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
        }

    @Test
    fun `토큰이 있고 가족이 없으면 가족 시작으로 간다 (#19 AC-2)`() =
        runTest {
            val api = MockApiClient(currentMemberId = MockData.ID.NEW_MEMBER, socialAccountSignedUp = false)
            api.signup(
                app.yakmeogeotgae.core.domain.auth.SignupRequest(
                    provider = app.yakmeogeotgae.core.domain.auth.SocialProvider.KAKAO,
                    providerToken = "t",
                    nickname = "콩이 누나",
                    profileIcon = "cloud",
                    termsAgreed = true,
                    privacyAgreed = true,
                    ageConfirmed = true,
                ),
            )

            viewModel(api = api, tokenStore = InMemoryTokenStore(saved))

            assertEquals(AppPhase.FAMILY_START, flow.phase.value)
        }

    @Test
    fun `토큰이 있고 가족이 있으면 탭 화면으로 간다 (#19 AC-3)`() =
        runTest {
            viewModel(tokenStore = InMemoryTokenStore(saved))

            assertEquals(AppPhase.MAIN, flow.phase.value)
        }

    @Test
    fun `서버가 401이면 토큰을 지우고 로그인으로 간다 (#19 AC-4)`() =
        runTest {
            val store = InMemoryTokenStore(saved)

            viewModel(api = MockApiClient(currentMemberId = "unknown"), tokenStore = store)

            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
            assertNull(store.load())
        }

    @Test
    fun `오프라인이면 스플래시에 머물고 오류를 둔다 (#37 전까지)`() =
        runTest {
            val api = MockApiClient()
            api.simulateFailure(IOException())

            val viewModel = viewModel(api = api, tokenStore = InMemoryTokenStore(saved))

            assertEquals(AppPhase.SPLASH, flow.phase.value)
            assertEquals(AppError.Offline, viewModel.state.value.error)
        }

    @Test
    fun `디버그 세션 member는 목 토큰을 넣고 확인한다`() =
        runTest {
            val store = InMemoryTokenStore()

            viewModel(tokenStore = store, options = LaunchOptions(session = LaunchSession.MEMBER))

            assertNotNull(store.load())
            assertEquals(AppPhase.MAIN, flow.phase.value)
        }

    @Test
    fun `디버그 세션 none은 토큰을 지우고 확인한다`() =
        runTest {
            val store = InMemoryTokenStore(saved)

            viewModel(tokenStore = store, options = LaunchOptions(session = LaunchSession.SIGNED_OUT))

            assertNull(store.load())
            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
        }

    @Test
    fun `디버그 시작 화면이 스플래시면 확인하지 않고 머문다`() =
        runTest {
            viewModel(tokenStore = InMemoryTokenStore(saved), options = LaunchOptions(screen = LaunchScreen.SPLASH))

            assertEquals(AppPhase.SPLASH, flow.phase.value)
        }

    @Test
    fun `로그인한 회원에게 내보내짐 안내가 있으면 내보내짐 화면으로 간다 (#20 AC-31)`() =
        runTest {
            val api = MockApiClient()
            api.simulateRemoval(MockData.ID.FAMILY)

            viewModel(api = api, tokenStore = InMemoryTokenStore(saved))

            assertEquals(AppPhase.KICKED, flow.phase.value)
            assertEquals(listOf(RemovalNotice(MockData.ID.FAMILY, "콩이네")), flow.removalNotices)
        }

    @Test
    fun `안내를 불러오지 못하면 안내 없이 넘어간다 (spec #20 AI가 정한 것)`() =
        runTest {
            val api = MockApiClient()
            api.simulateRemoval(MockData.ID.FAMILY)
            api.simulateFailure(null)
            val failing =
                object : app.yakmeogeotgae.core.data.api.ApiClient by api {
                    override suspend fun removalNotices(): List<RemovalNotice> = throw ApiError.Server
                }
            val tokens = InMemoryTokenStore(saved)

            SplashViewModel(
                AuthRepository(failing, tokens),
                FamilyRepository(failing, InMemoryLastFamilyStore()),
                tokens,
                InMemoryLoginProviderStore(),
                failing,
                flow,
                LaunchOptionsStore(),
                Clock.fixed(MockData.designTime, ZoneOffset.UTC),
            )

            assertEquals(AppPhase.MAIN, flow.phase.value)
        }

    @Test
    fun `디버그 시작 화면 kicked는 콩이네에서 내보내고 안내를 보여 준다`() =
        runTest {
            viewModel(tokenStore = InMemoryTokenStore(saved), options = LaunchOptions(screen = LaunchScreen.KICKED))

            assertEquals(AppPhase.KICKED, flow.phase.value)
        }
}
