package app.yakmeogeotgae.platform

import android.content.Context
import android.content.Intent
import app.yakmeogeotgae.BuildConfig
import com.kakao.sdk.auth.TokenManagerProvider
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.AuthError
import com.kakao.sdk.common.model.AuthErrorCause
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.share.ShareClient
import com.kakao.sdk.template.model.Link
import com.kakao.sdk.template.model.TextTemplate
import com.kakao.sdk.user.UserApiClient
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 카카오 SDK 호출(#41). 로그인과 공유의 분기는 [KakaoSocialLoginClient]와 [KakaoInviteSender]가 하고, 테스트는 가짜를 넣는다.
 * iOS의 `KakaoGateway`와 같다.
 */
interface KakaoGateway {
    /** 카카오톡으로 로그인하고 액세스 토큰을 준다. 카카오톡이 없으면 오류다 */
    suspend fun loginWithTalk(): String

    /** 카카오계정(웹)으로 로그인하고 액세스 토큰을 준다 */
    suspend fun loginWithAccount(): String

    /** SDK가 기기에 저장한 토큰을 지운다. 서버의 토큰은 그대로다(spec #41 AC-5) */
    fun clearToken()

    /** 사용자가 취소해서 난 오류인지 */
    fun isCancel(error: Throwable): Boolean

    /** 카카오톡 공유로 글을 보낸다. 끝나면 [onDone]에 보냈는지를 준다 */
    fun shareText(
        text: String,
        onDone: (sent: Boolean) -> Unit,
    )
}

/** 카카오 네이티브 앱 키. 비었거나 임시 값이면 null이다(docs/credentials.md). */
object KakaoAppKey {
    fun of(raw: String): String? = raw.takeIf { it.isNotBlank() && !it.startsWith("PLACEHOLDER_") }

    val current: String? get() = of(BuildConfig.KAKAO_NATIVE_APP_KEY)
}

/** `KakaoSdk.init`을 부른 뒤에만 쓴다(`YakApplication`). */
class LiveKakaoGateway(
    private val context: Context,
    private val activities: CurrentActivity,
) : KakaoGateway {
    override suspend fun loginWithTalk(): String =
        login { activity, callback -> UserApiClient.instance.loginWithKakaoTalk(activity, callback = callback) }

    override suspend fun loginWithAccount(): String =
        login { activity, callback -> UserApiClient.instance.loginWithKakaoAccount(activity, callback = callback) }

    private suspend fun login(start: (Context, (OAuthToken?, Throwable?) -> Unit) -> Unit): String {
        val activity = activities.get() ?: error("로그인 화면을 열 액티비티가 없어요")
        return suspendCancellableCoroutine { continuation ->
            start(activity) { token, error ->
                if (!continuation.isActive) {
                    // 기다리던 곳이 없어도 SDK는 토큰을 저장했다. 바로 지운다(AC-5).
                    if (token != null) clearToken()
                    return@start
                }
                if (token != null) {
                    continuation.resume(token.accessToken)
                } else {
                    continuation.resumeWithException(error ?: IllegalStateException("토큰이 없어요"))
                }
            }
        }
    }

    override fun clearToken() {
        TokenManagerProvider.instance.manager.clear()
    }

    override fun isCancel(error: Throwable): Boolean =
        (error is ClientError && error.reason == ClientErrorCause.Cancelled) ||
            (error is AuthError && error.reason == AuthErrorCause.AccessDenied)

    override fun shareText(
        text: String,
        onDone: (sent: Boolean) -> Unit,
    ) {
        ShareClient.instance.shareDefault(context, TextTemplate(text = text, link = Link())) { result, _ ->
            val opened =
                result != null &&
                    runCatching { context.startActivity(result.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            onDone(opened)
        }
    }
}
