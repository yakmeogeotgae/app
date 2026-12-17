package app.yakmeogeotgae.platform

import app.yakmeogeotgae.BuildConfig
import app.yakmeogeotgae.launch.LaunchOptions
import kotlinx.coroutines.CompletableDeferred
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Apple 웹 로그인의 설정. 하나라도 비었거나 임시 값이면 없다(docs/credentials.md). */
data class AppleConfig(
    val serviceId: String,
    val redirectUrl: String,
) {
    /**
     * 인가 화면의 주소. 이름과 이메일(`scope`)은 요청하지 않는다(MEM-12).
     * 응답은 [redirectUrl]의 백엔드 콜백이 POST로 받아 앱으로 돌려보낸다(spec #42).
     */
    fun authorizeUrl(state: String): String =
        "https://appleid.apple.com/auth/authorize?" +
            listOf(
                "client_id" to serviceId,
                "redirect_uri" to redirectUrl,
                "response_type" to "code id_token",
                "response_mode" to "form_post",
                "state" to state,
            ).joinToString("&") { (name, value) -> "$name=${encode(value)}" }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    companion object {
        fun of(
            serviceId: String,
            redirectUrl: String,
        ): AppleConfig? =
            if (listOf(serviceId, redirectUrl).all { it.isNotBlank() && !it.startsWith("PLACEHOLDER_") }) {
                AppleConfig(serviceId, redirectUrl)
            } else {
                null
            }

        val current: AppleConfig? get() = of(BuildConfig.APPLE_SERVICE_ID, BuildConfig.APPLE_REDIRECT_URL)
    }
}

/** 실제 Apple 웹 로그인을 쓰는지(#42 AC-4). [usesKakaoSdk]와 같은 조건이다. */
fun usesAppleLogin(
    config: AppleConfig?,
    options: LaunchOptions,
    fingerprint: String?,
): Boolean = config != null && options == LaunchOptions() && fingerprint != "robolectric"

/**
 * 브라우저에서 하는 Apple 로그인 하나를 기다린다. 결과는 [AppleRedirectActivity]가 [deliver]로 주고,
 * 결과 없이 앱으로 돌아오면 [onAppResumed]가 취소로 끝낸다. 메인 스레드에서만 부른다.
 */
@Singleton
class AppleWebLogin
    @Inject
    constructor() {
        private class Pending(
            val state: String,
            val token: CompletableDeferred<String> = CompletableDeferred(),
        )

        private var pending: Pending? = null

        /** [open]으로 인가 화면을 열고 Apple ID 토큰을 준다. 실패하면 [SocialLoginError]를 던진다. */
        suspend fun signIn(
            config: AppleConfig,
            open: (String) -> Boolean,
        ): String {
            pending?.token?.completeExceptionally(SocialLoginError.Canceled)
            val current = Pending(UUID.randomUUID().toString())
            pending = current
            try {
                if (!open(config.authorizeUrl(current.state))) throw SocialLoginError.Failed
                return current.token.await()
            } finally {
                if (pending === current) pending = null
            }
        }

        /** 기다리는 로그인의 `state`와 같을 때만 받고 true를 준다(#42 AC-6). */
        fun deliver(
            state: String?,
            idToken: String?,
            error: String?,
        ): Boolean {
            val current = pending?.takeIf { it.state == state } ?: return false
            pending = null
            when {
                error == "user_cancelled_authorize" -> current.token.completeExceptionally(SocialLoginError.Canceled)
                error != null || idToken.isNullOrBlank() -> current.token.completeExceptionally(SocialLoginError.Failed)
                else -> current.token.complete(idToken)
            }
            return true
        }

        fun onAppResumed() {
            pending?.token?.completeExceptionally(SocialLoginError.Canceled)
            pending = null
        }
    }
