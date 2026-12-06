package app.yakmeogeotgae.core.data.auth

import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException

class AuthRepositoryTest {
    private val savedTokens = AuthTokens(accessToken = "saved-access", refreshToken = "saved-refresh")

    private fun signupRequest() =
        SignupRequest(
            provider = SocialProvider.KAKAO,
            providerToken = "social-token",
            nickname = "콩이 누나",
            profileIcon = "cloud",
            termsAgreed = true,
            privacyAgreed = true,
            ageConfirmed = true,
        )

    private suspend fun expectAppError(
        expected: AppError,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: AppError) {
            assertEquals(expected, e)
            return
        }
        fail("$expected 를 던지지 않았다")
    }

    // restore

    @Test
    fun `저장된 토큰이 없으면 로그인으로 간다 (#19 AC-1)`() =
        runTest {
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed()), InMemoryTokenStore())

            assertEquals(LaunchDestination.LOGIN, repository.restore())
        }

    @Test
    fun `토큰이 있고 속한 가족이 없으면 가족 시작으로 간다 (#19 AC-2, FAM-19)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), currentMemberId = MockData.ID.NEW_MEMBER, socialAccountSignedUp = false)
            api.signup(signupRequest())
            val repository = AuthRepository(api, InMemoryTokenStore(savedTokens))

            assertEquals(LaunchDestination.FAMILY_START, repository.restore())
        }

    @Test
    fun `토큰이 있고 속한 가족이 있으면 탭 화면으로 간다 (#19 AC-3)`() =
        runTest {
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed()), InMemoryTokenStore(savedTokens))

            assertEquals(LaunchDestination.MAIN, repository.restore())
        }

    @Test
    fun `토큰이 있는데 서버가 401이면 토큰을 지우고 로그인으로 간다 (#19 AC-4)`() =
        runTest {
            val store = InMemoryTokenStore(savedTokens)
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed(), currentMemberId = "unknown"), store)

            assertEquals(LaunchDestination.LOGIN, repository.restore())
            assertNull(store.load())
        }

    @Test
    fun `토큰이 있는데 오프라인이면 토큰을 남기고 오프라인 오류다 (#19 AC-4 밖)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            api.simulateFailure(IOException("offline"))
            val store = InMemoryTokenStore(savedTokens)
            val repository = AuthRepository(api, store)

            expectAppError(AppError.Offline) { repository.restore() }
            assertEquals(savedTokens, store.load())
        }

    @Test
    fun `토큰 저장소를 읽지 못하면 토큰이 없는 것으로 본다`() =
        runTest {
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed()), FailingTokenStore())

            assertEquals(LaunchDestination.LOGIN, repository.restore())
        }

    // login

    @Test
    fun `회원이면 토큰을 저장하고 갈 곳을 준다 (#19 AC-6)`() =
        runTest {
            val store = InMemoryTokenStore()
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed()), store)

            val outcome = repository.login(SocialProvider.KAKAO, "social-token")

            assertEquals(LoginOutcome.SignedIn(LaunchDestination.MAIN), outcome)
            assertNotNull(store.load())
        }

    @Test
    fun `회원이 아니면 가입이 필요하고 토큰을 저장하지 않는다 (#19 AC-7, MEM-3)`() =
        runTest {
            val store = InMemoryTokenStore()
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false), store)

            assertEquals(LoginOutcome.NeedsSignup, repository.login(SocialProvider.APPLE, "social-token"))
            assertNull(store.load())
        }

    @Test
    fun `로그인 API가 실패하면 AppError로 바꿔 던진다 (#19 AC-9)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            api.simulateFailure(ApiError.Server)

            expectAppError(AppError.Server) { AuthRepository(api, InMemoryTokenStore()).login(SocialProvider.KAKAO, "t") }
        }

    @Test
    fun `로그인 뒤 갈 곳을 정하지 못하면 저장한 토큰을 지운다 (#19 AC-9)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            api.simulateFamiliesFailure(IOException("offline"))
            val store = InMemoryTokenStore()

            expectAppError(AppError.Offline) { AuthRepository(api, store).login(SocialProvider.KAKAO, "t") }
            assertNull(store.load())
        }

    // signup

    @Test
    fun `가입하면 토큰을 저장하고 가족 시작으로 간다 (#19 AC-21)`() =
        runTest {
            val store = InMemoryTokenStore()
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false), store)

            assertEquals(LaunchDestination.FAMILY_START, repository.signup(signupRequest()))
            assertNotNull(store.load())
        }

    @Test
    fun `가입이 409 이미 가입함이면 같은 소셜 토큰으로 로그인해 들어간다 (#19 AC-23, MEM-2)`() =
        runTest {
            val store = InMemoryTokenStore()
            val repository = AuthRepository(MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = true), store)

            assertEquals(LaunchDestination.MAIN, repository.signup(signupRequest()))
            assertNotNull(store.load())
        }

    @Test
    fun `가입이 오프라인으로 실패하면 토큰이 저장되지 않는다 (#19 AC-22, AC-24)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false)
            api.simulateFailure(SocketTimeoutException())
            val store = InMemoryTokenStore()

            expectAppError(AppError.Offline) { AuthRepository(api, store).signup(signupRequest()) }
            assertNull(store.load())
        }

    // AppError

    @Test
    fun `ApiError와 네트워크 오류를 AppError로 바꾼다`() {
        assertEquals(AppError.Unauthorized, AppError.from(ApiError.Unauthorized))
        assertEquals(AppError.Forbidden, AppError.from(ApiError.Forbidden))
        assertEquals(AppError.NotFound, AppError.from(ApiError.NotFound))
        assertEquals(AppError.Conflict(ApiConflict.Stale), AppError.from(ApiError.Conflict(ApiConflict.Stale)))
        assertEquals(AppError.Cooldown(emptyList()), AppError.from(ApiError.NudgeCooldown(emptyList())))
        assertEquals(AppError.Server, AppError.from(ApiError.Server))
        assertEquals(AppError.Server, AppError.from(ApiError.BadRequest))
        assertEquals(AppError.Server, AppError.from(ApiError.AlreadySignedUp))
        assertEquals(AppError.Offline, AppError.from(IOException()))
        assertEquals(AppError.Server, AppError.from(IllegalStateException()))
        assertEquals(AppError.Offline, AppError.from(AppError.Offline))
    }

    @Test(expected = CancellationException::class)
    fun `취소는 AppError로 바꾸지 않고 다시 던진다`() {
        AppError.from(CancellationException("canceled"))
    }

    private class FailingTokenStore : TokenStore {
        override suspend fun load(): AuthTokens? = throw IOException("broken")

        override suspend fun save(tokens: AuthTokens) = throw IOException("broken")

        override suspend fun clear() = throw IOException("broken")
    }
}
