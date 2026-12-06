package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.launch.LaunchScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun `가족 시작 화면들로 열면 가족 흐름의 경로를 쌓는다 (#20 "AI가 정한 것")`() {
        val join = AppFlow().apply { start(LaunchScreen.JOIN_CONFIRM) }
        assertEquals(AppPhase.FAMILY_START, join.phase.value)
        assertEquals(FamilyRoute.JoinCode, join.consumeInitialFamilyPath().first())
        assertEquals(emptyList<FamilyRoute>(), join.consumeInitialFamilyPath())

        val pet = AppFlow().apply { start(LaunchScreen.PET_REGISTER) }
        assertEquals("콩이네", pet.petSetupFamily.value?.name)

        val switch = AppFlow().apply { start(LaunchScreen.FAMILY_SWITCH) }
        assertEquals(AppPhase.MAIN, switch.phase.value)
        assertTrue(switch.showsFamilySwitch.value)
    }

    @Test
    fun `가족 흐름이 닫힌 뒤의 참여 확인과 거절은 버린다`() {
        val flow = AppFlow().apply { go(LaunchDestination.MAIN) }

        flow.showJoinConfirm(
            app.yakmeogeotgae.core.domain.model
                .InviteCheck("f", "본가", false),
            "KG4A2P",
        )
        flow.rejectJoin(JoinRejection.InvalidCode)

        assertNull(flow.pendingJoinRejection.value)
        flow.startFamily(FamilyEntry.JOIN)
        flow.rejectJoin(JoinRejection.Banned)
        assertEquals(JoinRejection.Banned, flow.pendingJoinRejection.value)
    }

    @Test
    fun `가족 흐름의 경로와 화면 상태는 문자열로 바꿔도 가족 이름과 코드, 반려동물 이름이 나오지 않는다 (#20 AC-38)`() {
        val texts =
            listOf(
                FamilyRoute.JoinConfirm
                    .of(
                        app.yakmeogeotgae.core.domain.model
                            .InviteCheck("f", "비밀가족", false),
                        "SECRET",
                    ).toString(),
                FamilyToast.Joined("비밀가족").toString(),
                app.yakmeogeotgae.feature.family
                    .JoinCodeUiState(code = "SECRET")
                    .toString(),
                app.yakmeogeotgae.feature.family
                    .JoinConfirmUiState("비밀가족", "SECRET")
                    .toString(),
                app.yakmeogeotgae.feature.family
                    .PetRegisterUiState(familyName = "비밀가족", rejectedName = "비밀이름")
                    .toString(),
                app.yakmeogeotgae.feature.family
                    .NameFieldState("비밀이름")
                    .toString(),
            )

        texts.forEach { text ->
            assertFalse(text, listOf("비밀가족", "SECRET", "비밀이름").any(text::contains))
        }
    }
}
