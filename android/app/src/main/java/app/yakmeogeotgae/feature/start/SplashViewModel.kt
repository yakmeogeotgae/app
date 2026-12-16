package app.yakmeogeotgae.feature.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.account.LoginProviderStore
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.launch.LaunchScreen
import app.yakmeogeotgae.launch.LaunchSession
import app.yakmeogeotgae.launch.simulateSampleFreshFamily
import app.yakmeogeotgae.launch.simulateSampleInvite
import app.yakmeogeotgae.launch.simulateSampleRemoval
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import javax.inject.Inject

data class SplashUiState(
    /** 확인하지 못한 이유. 전체 화면 오류는 #37에서 보여 준다. 그때까지 스플래시에 머문다 */
    val error: AppError? = null,
)

/**
 * H1-Splash. 로그인 상태를 확인하고 갈 곳을 정한다(04 6절). 만들어지면 바로 확인한다.
 * 로그인돼 있으면 내보내짐 안내를 확인한다(NOTI-6). 안내를 불러오지 못하면 안내 없이 넘어간다. 다음에 열 때 다시 확인한다.
 */
@HiltViewModel
class SplashViewModel
    @Inject
    constructor(
        private val auth: AuthRepository,
        private val family: FamilyRepository,
        private val tokenStore: TokenStore,
        private val providerStore: LoginProviderStore,
        private val api: ApiClient,
        private val flow: AppFlow,
        launch: LaunchOptionsStore,
        private val clock: Clock,
    ) : ViewModel() {
        private val _state = MutableStateFlow(SplashUiState())
        val state: StateFlow<SplashUiState> = _state.asStateFlow()

        init {
            val options = launch.options
            // 스크린샷용 디버그 시작 화면(`yakScreen splash`)이면 확인하지 않고 머문다.
            if (options.screen != LaunchScreen.SPLASH) {
                viewModelScope.launch {
                    prepare(options)
                    try {
                        val destination = auth.restore()
                        val notices = if (destination == LaunchDestination.LOGIN) emptyList() else noticesOrEmpty()
                        if (notices.isEmpty()) flow.go(destination) else flow.showRemovalNotices(notices)
                    } catch (e: AppError) {
                        _state.update { it.copy(error = e) }
                    }
                }
            }
        }

        private suspend fun noticesOrEmpty(): List<RemovalNotice> =
            try {
                family.removalNotices()
            } catch (e: AppError) {
                emptyList()
            }

        /**
         * 디버그 빌드의 `yakSession`이 토큰을 지우거나 넣는다. 저장소를 쓰지 못하면 그대로 둔다.
         * 내보내짐 화면(B6, `yakScreen kicked`)을 찍으려고 지금 회원을 목의 콩이네에서 내보낸다.
         * 가족 탭 화면(#35)과 기록 탭 화면(#32)은 콩이네를 마지막 가족으로 두고, 새 가족이나 시안의 남은 시간(23시간 12분)을 만든다.
         */
        private suspend fun prepare(options: LaunchOptions) {
            try {
                when (options.session) {
                    null -> Unit
                    LaunchSession.SIGNED_OUT -> tokenStore.clear()
                    LaunchSession.MEMBER -> {
                        tokenStore.save(AuthTokens(accessToken = "mock-access", refreshToken = "mock-refresh"))
                        providerStore.save(SocialProvider.KAKAO)
                    }
                }
                if (options.screen == LaunchScreen.KICKED) api.simulateSampleRemoval()
                if (options.screen?.opensFamilyTab == true || options.screen?.opensHistoryTab == true) {
                    family.select(Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList()))
                    if (options.screen == LaunchScreen.FAMILY_NEW) {
                        api.simulateSampleFreshFamily()
                    } else if (options.fillsDesignSample) {
                        api.simulateSampleInvite(clock.instant().plus(DESIGN_INVITE_LEFT))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 디버그 준비의 실패는 확인을 막지 않는다.
            }
        }

        private companion object {
            /** 시안 App-5-Family의 남은 시간 `23시간 12분` */
            val DESIGN_INVITE_LEFT: Duration = Duration.ofHours(23).plusMinutes(12)
        }
    }
