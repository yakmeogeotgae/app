package app.yakmeogeotgae.core.data.account

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.MutableClock
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.NextLeader
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

/** 내 정보, 로그아웃, 탈퇴. iOS `AccountRepositoryTests`와 같다. */
class AccountRepositoryTest {
    private val clock = MutableClock(DesignTime.now)
    private val tokens = InMemoryTokenStore(AuthTokens("access", "refresh"))
    private val lastFamily = InMemoryLastFamilyStore(ID.FAMILY)
    private val providers = InMemoryLoginProviderStore(SocialProvider.KAKAO)

    private fun mock(member: String = ID.TAEPUNG) = MockApiClient(clock = clock, currentMemberId = member)

    private fun repository(api: ApiClient) = AccountRepository(api, tokens, lastFamily, providers)

    private suspend fun assertDeviceCleared() {
        assertNull(tokens.load())
        assertNull(lastFamily.load())
        assertNull(providers.load())
    }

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

    private val nextLeaders = listOf(NextLeader(ID.FAMILY, ID.SISTER))

    @Test
    fun `내 닉네임과 아이콘, 이 기기의 로그인 수단을 읽는다 (#36 AC-2, MEM-17)`() =
        runTest {
            val repository = repository(mock())

            assertEquals("태풍", repository.me().nickname)
            assertEquals(SocialProvider.KAKAO, repository.loginProvider())
        }

    @Test
    fun `프로필을 바꾸면 정리한 닉네임을 보내고 바뀐 회원을 준다 (#36 AC-11, MEM-7, MEM-10)`() =
        runTest {
            val api = mock()

            val saved = repository(api).updateProfile("  새   태풍 ", "star")

            assertEquals(Member(ID.TAEPUNG, "새 태풍", "star"), saved)
            assertEquals(saved, api.me())
            assertEquals("새 태풍", api.members(ID.FAMILY).first().nickname)
        }

    @Test
    fun `프로필 저장이 5xx면 server를 던진다 (#36 AC-12)`() =
        runTest {
            val api = mock().apply { simulateFailure(ApiError.Server) }

            expectAppError(AppError.Server) { repository(api).updateProfile("새 이름", "star") }
        }

    @Test
    fun `구성원이 있는 가족의 가족장이면 그 가족과 나를 뺀 구성원을 담는다 (#36 AC-16·AC-19, FAM-22)`() =
        runTest {
            val plan = repository(mock()).withdrawalPlan()

            assertEquals(listOf("콩이네"), plan.choices.map { it.family.name })
            assertEquals(
                listOf(ID.SISTER, ID.MOM, ID.DAD),
                plan.choices
                    .single()
                    .candidates
                    .map { it.id },
            )
        }

    @Test
    fun `혼자인 가족의 가족장과 가족장이 아닌 회원은 고를 가족이 없다 (#36 AC-17, FAM-22)`() =
        runTest {
            assertEquals(emptyList<Any>(), repository(mock(ID.DAD)).withdrawalPlan().choices)
            assertEquals(emptyList<Any>(), repository(mock(ID.SISTER)).withdrawalPlan().choices)
        }

    @Test
    fun `로그아웃하면 이 기기의 값을 지우고 서버에 알린다 (#36 AC-14, MEM-5)`() =
        runTest {
            val api = RecordingApi(mock())

            repository(api).signOut()

            assertDeviceCleared()
            assertEquals(listOf("refresh"), api.logoutTokens)
        }

    @Test
    fun `서버 로그아웃이 실패해도 이 기기는 로그아웃된다 (#36 AC-14)`() =
        runTest {
            val api = mock().apply { simulateFailure(ApiError.Server) }

            repository(api).signOut()

            assertDeviceCleared()
        }

    @Test
    fun `다음 가족장을 담아 탈퇴하면 세션을 먼저 끝내고 이 기기의 값을 지운다 (#36 AC-15·AC-25, MEM-14, FAM-22)`() =
        runTest {
            var tokenAtEnd: AuthTokens? = null
            var ended: WithdrawOutcome? = null
            val api = mock()

            val outcome =
                repository(api).withdraw(nextLeaders) {
                    ended = it
                    tokenAtEnd = tokens.load()
                }

            assertEquals(WithdrawOutcome.WITHDRAWN, outcome)
            assertEquals(WithdrawOutcome.WITHDRAWN, ended)
            assertNotNull(tokenAtEnd)
            assertDeviceCleared()
            expectError(ApiError.Unauthorized) { api.me() }
        }

    @Test
    fun `탈퇴하면 혼자인 가족은 지우고 고른 사람이 가족장이 된다 (#36 AC-25, FAM-22)`() =
        runTest {
            val api = mock()

            repository(api).withdraw(nextLeaders)
            api.switchMember(ID.SISTER)

            val kongine: Family = api.families().first { it.id == ID.FAMILY }
            assertEquals(ID.SISTER, kongine.leaderId)
            assertEquals(listOf(ID.SISTER, ID.MOM, ID.DAD), kongine.members.map { it.id })
        }

    @Test
    fun `다음 가족장이 더 필요하면(409) 값을 지우지 않는다 (#36 AC-26, 백엔드 spec 65 AC-5)`() =
        runTest {
            val outcome = repository(mock()).withdraw(emptyList())

            assertEquals(WithdrawOutcome.NEEDS_NEXT_LEADER, outcome)
            assertNotNull(tokens.load())
            assertNotNull(lastFamily.load())
        }

    @Test
    fun `이미 탈퇴한 회원이면(404) 이 기기의 값을 지운다 (#36 AC-26, 백엔드 spec 20 AC-5)`() =
        runTest {
            val api = mock()
            api.withdraw(nextLeaders)

            val outcome = repository(api).withdraw(nextLeaders)

            assertEquals(WithdrawOutcome.ALREADY_WITHDRAWN, outcome)
            assertDeviceCleared()
        }

    @Test
    fun `탈퇴가 오프라인으로 실패하면 offline을 던지고 값을 지우지 않는다 (#36 AC-26)`() =
        runTest {
            val api = mock().apply { simulateFailure(IOException()) }

            expectAppError(AppError.Offline) { repository(api).withdraw(nextLeaders) }
            assertNotNull(tokens.load())
        }

    @Test
    fun `로그인하거나 가입하면 로그인 수단을 저장하고, 가입이 필요하면 저장하지 않는다 (#36 AC-2·AC-3, MEM-3)`() =
        runTest {
            val signedIn = InMemoryLoginProviderStore()
            AuthRepository(mock(), tokens, signedIn).login(SocialProvider.APPLE, "token")
            assertEquals(SocialProvider.APPLE, signedIn.load())

            val notMember = InMemoryLoginProviderStore()
            val api = MockApiClient(clock = clock, socialAccountSignedUp = false)
            val auth = AuthRepository(api, tokens, notMember)
            auth.login(SocialProvider.KAKAO, "token")
            assertNull(notMember.load())

            auth.signup(SignupRequest(SocialProvider.KAKAO, "token", "새 회원", "sun", true, true, true))
            assertEquals(SocialProvider.KAKAO, notMember.load())
        }

    private class RecordingApi(
        private val mock: MockApiClient,
    ) : ApiClient by mock {
        val logoutTokens = mutableListOf<String>()

        override suspend fun logout(refreshToken: String) {
            logoutTokens += refreshToken
            mock.logout(refreshToken)
        }
    }
}
