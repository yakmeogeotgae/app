package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MockApiClientAuthTest {
    private fun request(
        nickname: String = "  콩이   누나 ",
        profileIcon: String = "cloud",
        termsAgreed: Boolean = true,
        privacyAgreed: Boolean = true,
        ageConfirmed: Boolean = true,
    ) = SignupRequest(
        provider = SocialProvider.KAKAO,
        providerToken = "social-token",
        nickname = nickname,
        profileIcon = profileIcon,
        termsAgreed = termsAgreed,
        privacyAgreed = privacyAgreed,
        ageConfirmed = ageConfirmed,
    )

    @Test
    fun `가입한 소셜 계정으로 로그인하면 토큰을 받는다 (#19 AC-6)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = true)

            val result = api.login(SocialProvider.KAKAO, "social-token")

            assertTrue(result is LoginResult.SignedIn)
        }

    @Test
    fun `가입하지 않은 소셜 계정으로 로그인하면 가입이 필요하다 (#19 AC-7, MEM-3)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false)

            assertEquals(LoginResult.NeedsSignup, api.login(SocialProvider.APPLE, "social-token"))
        }

    @Test
    fun `가입하면 줄인 닉네임의 새 회원이 지금 회원이 되고 속한 가족이 없다 (#19 AC-21)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false)

            val result = api.signup(request())

            assertEquals(MockData.ID.NEW_MEMBER, result.member.id)
            assertEquals("콩이 누나", result.member.nickname)
            assertEquals("cloud", result.member.icon)
            assertEquals(result.member, api.me())
            assertEquals(emptyList<Any>(), api.families())
        }

    @Test
    fun `가입한 뒤에는 같은 소셜 계정의 로그인이 토큰을 준다 (#19 AC-23)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false)
            api.signup(request())

            assertTrue(api.login(SocialProvider.KAKAO, "social-token") is LoginResult.SignedIn)
        }

    @Test
    fun `이미 가입한 소셜 계정의 가입은 409 이미 가입함이다 (#19 AC-23)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = true)

            expectError(ApiError.AlreadySignedUp) { api.signup(request()) }
        }

    @Test
    fun `동의 3개 중 하나라도 빠지면 400이다 (#19 MEM-13)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false)

            expectError(ApiError.BadRequest) { api.signup(request(termsAgreed = false)) }
            expectError(ApiError.BadRequest) { api.signup(request(privacyAgreed = false)) }
            expectError(ApiError.BadRequest) { api.signup(request(ageConfirmed = false)) }
        }

    @Test
    fun `규칙에 맞지 않는 닉네임이나 모르는 아이콘은 400이다 (#19 MEM-7, MEM-8, MEM-11)`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false)

            expectError(ApiError.BadRequest) { api.signup(request(nickname = "  ")) }
            expectError(ApiError.BadRequest) { api.signup(request(nickname = "누나!")) }
            expectError(ApiError.BadRequest) { api.signup(request(nickname = "가".repeat(31))) }
            expectError(ApiError.BadRequest) { api.signup(request(profileIcon = "ICON_1")) }
        }

    @Test
    fun `실패를 흉내 내면 로그인, 가입, 가족 읽기가 그 오류를 던진다`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed(), socialAccountSignedUp = false)
            api.simulateFailure(ApiError.Server)

            expectError(ApiError.Server) { api.login(SocialProvider.KAKAO, "t") }
            expectError(ApiError.Server) { api.signup(request()) }
            expectError(ApiError.Server) { api.families() }

            api.simulateFailure(null)
            assertEquals(LoginResult.NeedsSignup, api.login(SocialProvider.KAKAO, "t"))
        }

    @Test
    fun `가족 읽기 실패만 흉내 내면 로그인은 되고 가족 읽기가 그 오류를 던진다`() =
        runTest {
            val api = MockApiClient(clock = DesignTime.fixed())
            api.simulateFamiliesFailure(ApiError.Server)

            assertTrue(api.login(SocialProvider.KAKAO, "t") is LoginResult.SignedIn)
            expectError(ApiError.Server) { api.families() }
        }

    @Test
    fun `토큰과 가입 요청은 문자열로 바꿔도 원문이 나오지 않는다 (#19 AC-26)`() {
        val tokens = AuthTokens(accessToken = "secret-access", refreshToken = "secret-refresh")
        val text = "$tokens ${request()}"

        assertFalse(text.contains("secret"))
        assertFalse(text.contains("social-token"))
        assertFalse(text.contains("콩이"))
    }
}
