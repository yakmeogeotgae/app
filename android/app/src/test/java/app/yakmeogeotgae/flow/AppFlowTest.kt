package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.launch.LaunchScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AppFlowTest {
    @Test
    fun `처음에는 스플래시다`() {
        assertEquals(AppPhase.SPLASH, AppFlow().phase.value)
    }

    @Test
    fun `갈 곳마다 단계가 바뀌고 가입 초안을 지운다 (#19 AC-1~3)`() {
        val flow = AppFlow()
        flow.startSignup(SocialProvider.KAKAO, "token")

        flow.go(LaunchDestination.FAMILY_START)

        assertEquals(AppPhase.FAMILY_START, flow.phase.value)
        assertNull(flow.signupDraft)
        flow.go(LaunchDestination.MAIN)
        assertEquals(AppPhase.MAIN, flow.phase.value)
        flow.go(LaunchDestination.LOGIN)
        assertEquals(AppPhase.ONBOARDING, flow.phase.value)
    }

    @Test
    fun `로그인 화면으로 돌아오면 가입 초안의 소셜 토큰을 지운다 (#19 MEM-3)`() {
        val flow = AppFlow()
        flow.startSignup(SocialProvider.APPLE, "token")

        flow.clearDraft()

        assertNull(flow.signupDraft)
    }

    @Test
    fun `디버그 시작 화면으로 열면 그 경로와 임시 초안으로 연다`() {
        val flow = AppFlow()

        flow.start(LaunchScreen.SIGNUP_PROFILE)

        assertEquals(AppPhase.ONBOARDING, flow.phase.value)
        assertEquals(listOf(OnboardingRoute.Terms, OnboardingRoute.SignupProfile), flow.initialPath)
        assertEquals(SocialProvider.KAKAO, flow.signupDraft?.provider)
    }

    @Test
    fun `가입 초안은 문자열로 바꿔도 소셜 토큰이 나오지 않는다 (#19 AC-26)`() {
        assertFalse(SignupDraft(SocialProvider.KAKAO, "secret-social").toString().contains("secret"))
    }
}
