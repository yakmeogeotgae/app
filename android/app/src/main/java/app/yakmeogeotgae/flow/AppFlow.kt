package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.launch.LaunchScreen
import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** 앱이 지금 보여 주는 큰 단계. */
enum class AppPhase {
    SPLASH,

    /** 로그인 화면과 그 위의 약관, 가입 프로필 */
    ONBOARDING,
    FAMILY_START,
    MAIN,
}

/** 시작 흐름의 경로(04 6절). Navigation Compose의 타입 있는 경로다. iOS는 `Login`이 경로의 뿌리라 없다. */
@Serializable
sealed interface OnboardingRoute {
    @Serializable
    data object Login : OnboardingRoute

    @Serializable
    data object Terms : OnboardingRoute

    @Serializable
    data object SignupProfile : OnboardingRoute
}

/** 가입에 쓸 소셜 로그인 결과. 메모리에만 두고 가입이 끝나면 지운다(MEM-3). */
data class SignupDraft(
    val provider: SocialProvider,
    val providerToken: String,
) {
    /** 소셜 토큰을 로그에 남기지 않는다. */
    override fun toString(): String = "SignupDraft(provider=$provider, <redacted>)"
}

/**
 * 시작 흐름의 단계와 가입 초안(04 6절). 뷰모델은 이동을 요청만 한다(architecture.md 화면 이동).
 * 시작 경로를 쌓는 일은 `OnboardingHost`의 `NavController`가 한다. iOS `AppFlow`와 같다.
 * 메인 스레드에서만 부른다.
 */
@ActivityRetainedScoped
class AppFlow
    @Inject
    constructor() {
        private val _phase = MutableStateFlow(AppPhase.SPLASH)
        val phase: StateFlow<AppPhase> = _phase.asStateFlow()

        var signupDraft: SignupDraft? = null
            private set

        /** 시작 경로가 처음 그려질 때 로그인 위에 쌓을 경로. 디버그 시작 화면만 쓴다 */
        var initialPath: List<OnboardingRoute> = emptyList()
            private set

        /** [initialPath]를 한 번만 꺼낸다. 화면이 다시 만들어져도 다시 쌓지 않는다. */
        fun consumeInitialPath(): List<OnboardingRoute> = initialPath.also { initialPath = emptyList() }

        /** 디버그 시작 화면(`yakScreen`)으로 연다. 없으면 스플래시다. */
        fun start(screen: LaunchScreen?) {
            val draft = SignupDraft(SocialProvider.KAKAO, "PLACEHOLDER_KAKAO_TOKEN")
            when (screen) {
                null, LaunchScreen.SPLASH -> return
                LaunchScreen.LOGIN -> Unit
                LaunchScreen.TERMS -> {
                    signupDraft = draft
                    initialPath = listOf(OnboardingRoute.Terms)
                }
                LaunchScreen.SIGNUP_PROFILE -> {
                    signupDraft = draft
                    initialPath = listOf(OnboardingRoute.Terms, OnboardingRoute.SignupProfile)
                }
            }
            _phase.value = AppPhase.ONBOARDING
        }

        /** 로그인 상태 확인, 로그인, 가입이 정한 곳으로 간다. 가입 초안은 지운다. */
        fun go(destination: LaunchDestination) {
            signupDraft = null
            initialPath = emptyList()
            _phase.value =
                when (destination) {
                    LaunchDestination.LOGIN -> AppPhase.ONBOARDING
                    LaunchDestination.FAMILY_START -> AppPhase.FAMILY_START
                    LaunchDestination.MAIN -> AppPhase.MAIN
                }
        }

        /** 회원이 아닌 소셜 계정이다. 약관부터 가입한다(MEM-3). */
        fun startSignup(
            provider: SocialProvider,
            providerToken: String,
        ) {
            signupDraft = SignupDraft(provider, providerToken)
        }

        /** 로그인 화면으로 돌아왔다. 가입 초안의 소셜 토큰을 지운다. */
        fun clearDraft() {
            signupDraft = null
        }
    }
