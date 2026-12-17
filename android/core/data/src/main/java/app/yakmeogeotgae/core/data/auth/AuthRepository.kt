package app.yakmeogeotgae.core.data.auth

import app.yakmeogeotgae.core.data.account.LoginProviderStore
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.AppNotice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

/** 앱을 열거나 로그인한 뒤 갈 곳(04 6절). */
enum class LaunchDestination {
    /** 토큰이 없거나 만료됨 */
    LOGIN,

    /** 속한 가족이 없음(FAM-19) */
    FAMILY_START,

    /** 탭 화면 */
    MAIN,
}

/** 로그인의 결과. */
sealed interface LoginOutcome {
    data class SignedIn(
        val destination: LaunchDestination,
    ) : LoginOutcome

    /** 그 소셜 계정으로 가입한 회원이 없다. 약관부터 가입한다(MEM-3) */
    data object NeedsSignup : LoginOutcome
}

/**
 * 로그인 상태와 가입. 토큰은 [TokenStore]에만 둔다. 던지는 오류는 모두 [AppError]다(취소는 그대로 다시 던진다).
 * iOS `AuthRepository`와 같다.
 */
class AuthRepository(
    private val api: ApiClient,
    private val tokenStore: TokenStore,
    private val providerStore: LoginProviderStore? = null,
) {
    /** 최소 버전과 약관 변경 */
    suspend fun appNotice(): AppNotice = mapping { api.appNotice() }

    /** 로그인이 만료될 때마다 하나를 준다(NOTI-8) */
    fun sessionExpirations(): Flow<Unit> = api.sessionExpiry.events()

    /** 저장된 토큰으로 갈 곳을 정한다. 401이면 토큰을 지우고 로그인으로 간다(04 9절). 저장소를 읽지 못하면 토큰이 없는 것으로 본다. */
    suspend fun restore(): LaunchDestination {
        if (quietly { tokenStore.load() } == null) return LaunchDestination.LOGIN
        return try {
            destinationAfterSignIn()
        } catch (e: AppError.Unauthorized) {
            quietly { tokenStore.clear() }
            LaunchDestination.LOGIN
        }
    }

    /** 로그인한 기기의 FCM 토큰을 등록한다(NOTI-15). 화면이 알릴 것이 없어 실패는 넘기고, 다음에 앱을 열 때 다시 한다. */
    suspend fun registerDevice(deviceToken: String) {
        val refreshToken = quietly { tokenStore.load() }?.refreshToken ?: return
        quietly { api.registerDeviceToken(refreshToken, deviceToken) }
    }

    /** 회원이면 토큰을 저장한다. 회원이 아니면 아무것도 저장하지 않는다(MEM-3). */
    suspend fun login(
        provider: SocialProvider,
        providerToken: String,
    ): LoginOutcome =
        when (val result = mapping { api.login(provider, providerToken) }) {
            LoginResult.NeedsSignup -> LoginOutcome.NeedsSignup
            is LoginResult.SignedIn -> {
                save(result.tokens)
                providerStore?.save(provider)
                LoginOutcome.SignedIn(destinationOrSignOut())
            }
        }

    /** 가입하고 토큰을 저장한다. 그사이 같은 계정으로 가입이 끝났으면(409) 로그인한다(백엔드 spec 15 AC-14). */
    suspend fun signup(request: SignupRequest): LaunchDestination {
        val result =
            try {
                api.signup(request)
            } catch (e: ApiError.AlreadySignedUp) {
                return when (val outcome = login(request.provider, request.providerToken)) {
                    is LoginOutcome.SignedIn -> outcome.destination
                    LoginOutcome.NeedsSignup -> throw AppError.Server
                }
            } catch (e: Exception) {
                throw AppError.from(e)
            }
        save(result.tokens)
        providerStore?.save(request.provider)
        return destinationOrSignOut()
    }

    private suspend fun save(tokens: AuthTokens) = mapping { tokenStore.save(tokens) }

    /** 갈 곳을 정하지 못하면 저장한 토큰을 지운다. 실패 안내를 본 사람이 다음 실행에 로그인된 채로 들어가지 않는다. */
    private suspend fun destinationOrSignOut(): LaunchDestination =
        try {
            destinationAfterSignIn()
        } catch (e: AppError) {
            quietly { tokenStore.clear() }
            throw e
        }

    private suspend fun destinationAfterSignIn(): LaunchDestination =
        if (mapping { api.families() }.isEmpty()) LaunchDestination.FAMILY_START else LaunchDestination.MAIN

    private suspend fun <T> mapping(block: suspend () -> T): T =
        try {
            block()
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    /** 저장소의 실패를 무시한다. 취소는 다시 던진다. */
    private suspend fun <T> quietly(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
}
