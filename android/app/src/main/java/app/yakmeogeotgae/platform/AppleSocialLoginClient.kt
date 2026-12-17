package app.yakmeogeotgae.platform

import android.content.ActivityNotFoundException
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import app.yakmeogeotgae.core.domain.auth.SocialProvider

/** Apple은 웹 로그인으로, 그 밖의 수단은 [others]로 로그인한다(spec #42). iOS `AppleSocialLoginClient`와 같다. */
class AppleSocialLoginClient(
    private val config: AppleConfig,
    private val apple: AppleWebLogin,
    private val open: (String) -> Boolean,
    private val others: SocialLoginClient,
) : SocialLoginClient {
    override suspend fun signIn(provider: SocialProvider): String {
        if (provider != SocialProvider.APPLE) return others.signIn(provider)
        return apple.signIn(config, open)
    }
}

fun appleLoginClientFor(
    config: AppleConfig?,
    apple: AppleWebLogin,
    open: (String) -> Boolean,
    others: SocialLoginClient,
): SocialLoginClient = if (config != null) AppleSocialLoginClient(config, apple, open, others) else others

/** 앞에 있는 액티비티 위에 Custom Tab을 연다. 열 수 없으면 false다. */
class CustomTabOpener(
    private val activities: CurrentActivity,
) : (String) -> Boolean {
    override fun invoke(url: String): Boolean {
        val activity = activities.get() ?: return false
        return try {
            CustomTabsIntent.Builder().build().launchUrl(activity, url.toUri())
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
