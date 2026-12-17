package app.yakmeogeotgae.core.data.account

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.data.family.LastFamilyStore
import app.yakmeogeotgae.core.data.push.NoPushTokens
import app.yakmeogeotgae.core.data.push.PushTokens
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.NextLeader
import app.yakmeogeotgae.core.domain.model.WithdrawalPlan
import kotlinx.coroutines.CancellationException

/** 탈퇴를 요청한 결과. */
enum class WithdrawOutcome {
    WITHDRAWN,

    /** 그사이 구성원이 바뀌어 다음 가족장을 다시 골라야 한다(409, 백엔드 spec 65 AC-5) */
    NEEDS_NEXT_LEADER,

    /** 회원이 이미 없다(404, 백엔드 spec 20 AC-5). 이 기기의 값은 지웠다 */
    ALREADY_WITHDRAWN,
}

/**
 * 내 정보, 로그아웃, 탈퇴(MEM-5, MEM-10, MEM-11, MEM-14, FAM-22). 던지는 오류는 모두 [AppError]다.
 * 로그아웃하거나 탈퇴하면 이 기기의 토큰, 마지막으로 본 가족, 로그인 수단을 지운다. iOS `AccountRepository`와 같다.
 */
class AccountRepository(
    private val api: ApiClient,
    private val tokenStore: TokenStore,
    private val lastFamilyStore: LastFamilyStore,
    private val providerStore: LoginProviderStore,
    private val push: PushTokens = NoPushTokens,
) {
    suspend fun me(): Member = mapping { api.me() }

    /** 이 기기에서 로그인한 수단. 모르면 null이다(spec #34 AC-3). */
    suspend fun loginProvider(): SocialProvider? = providerStore.load()

    /** 정리한 닉네임(MEM-7)과 아이콘을 보낸다. */
    suspend fun updateProfile(
        nickname: String,
        icon: String,
    ): Member = mapping { api.updateProfile(NicknameRules.normalize(nickname), icon) }

    suspend fun withdrawalPlan(): WithdrawalPlan {
        val me = me()
        return WithdrawalPlan.of(me, mapping { api.families() })
    }

    /**
     * 서버의 결과와 상관없이 이 기기는 로그아웃된다(spec #34 "AI가 정한 것").
     * 기기의 값을 먼저 지우고 서버에 알린다. 서버를 기다리는 동안 토큰이 남지 않는다.
     */
    suspend fun signOut() {
        val refreshToken = quietly { tokenStore.load() }?.refreshToken
        clearDevice()
        if (refreshToken != null) quietly { api.logout(refreshToken) }
        // 로그아웃 요청이 서버에 닿지 않아도 이 기기로 푸시가 오지 않게 한다(NOTI-8)
        quietly { push.deleteToken() }
    }

    /**
     * 탈퇴했거나 이미 탈퇴했으면 [onEnded]로 세션을 먼저 끝내게 한 뒤 이 기기의 값을 지운다.
     * 지운 뒤에 늦게 온 요청이 마지막 가족을 다시 쓰지 않게 한다(spec #34 AC-15).
     */
    suspend fun withdraw(
        nextLeaders: List<NextLeader>,
        onEnded: suspend (WithdrawOutcome) -> Unit = {},
    ): WithdrawOutcome {
        val outcome =
            try {
                api.withdraw(nextLeaders)
                WithdrawOutcome.WITHDRAWN
            } catch (e: ApiError.NextLeaderRequired) {
                return WithdrawOutcome.NEEDS_NEXT_LEADER
            } catch (e: ApiError.NotFound) {
                WithdrawOutcome.ALREADY_WITHDRAWN
            } catch (e: Exception) {
                throw AppError.from(e)
            }
        onEnded(outcome)
        clearDevice()
        quietly { push.deleteToken() }
        return outcome
    }

    private suspend fun clearDevice() {
        quietly { tokenStore.clear() }
        lastFamilyStore.clear()
        providerStore.clear()
    }

    private suspend fun <T> mapping(block: suspend () -> T): T =
        try {
            block()
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    /** 저장소와 서버 로그아웃의 실패를 무시한다. 취소는 다시 던진다. */
    private suspend fun <T> quietly(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
}
