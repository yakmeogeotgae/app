package app.yakmeogeotgae.platform

import java.net.URI

/**
 * 약관 `보기`가 여는 주소(A1-Terms). 값은 `gradle.properties`의 `yak.termsUrl`, `yak.privacyUrl`이다.
 * 비었거나 임시 값(`PLACEHOLDER_`)이거나 https가 아니면 null이고, `보기`를 눌러도 아무것도 열지 않는다. iOS `LegalLinks`와 같다.
 */
data class LegalLinks(
    val terms: String?,
    val privacy: String?,
) {
    companion object {
        fun of(
            terms: String,
            privacy: String,
        ): LegalLinks = LegalLinks(terms = url(terms), privacy = url(privacy))

        /** 비었거나 임시 값이거나 https가 아니면 null */
        fun url(text: String): String? {
            if (text.startsWith("PLACEHOLDER_")) return null
            val uri = runCatching { URI(text) }.getOrNull() ?: return null
            return text.takeIf { uri.scheme == "https" && !uri.host.isNullOrEmpty() }
        }
    }
}
