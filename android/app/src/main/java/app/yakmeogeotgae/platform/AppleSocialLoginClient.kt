package app.yakmeogeotgae.platform

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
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

/**
 * Custom Tab으로 열라는 extra. 값이 없는 세션이면 된다(Chrome의 Custom Tabs 규약). 라이브러리를 더하지 않는다
 * (`android/CLAUDE.md`). Custom Tab이 없는 브라우저는 보통 화면으로 연다.
 */
private const val EXTRA_CUSTOM_TABS_SESSION = "android.support.customtabs.extra.SESSION"

/** 앞에 있는 액티비티 위에 Custom Tab을 연다. 열 수 없으면 false다. */
class CustomTabOpener(
    private val activities: CurrentActivity,
) : (String) -> Boolean {
    override fun invoke(url: String): Boolean {
        val activity = activities.get() ?: return false
        return try {
            val extras = Bundle().apply { putBinder(EXTRA_CUSTOM_TABS_SESSION, null) }
            activity.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).putExtras(extras))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}
