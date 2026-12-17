package app.yakmeogeotgae.platform

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import app.yakmeogeotgae.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Apple 로그인의 결과를 받는다(#42). 내보낸 액티비티라 기다리는 로그인의 `state`와 같은 값만 받고,
 * 받았을 때만 앱을 앞으로 가져와 Custom Tab을 닫는다.
 */
@AndroidEntryPoint
class AppleRedirectActivity : ComponentActivity() {
    @Inject lateinit var appleWebLogin: AppleWebLogin

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 불투명하지 않은 주소(`scheme:값`)는 query를 읽지 못한다. 밖에서 온 값이라 먼저 거른다.
        val data = intent.data?.takeIf { it.isHierarchical }
        val accepted =
            data != null &&
                appleWebLogin.deliver(
                    state = data.getQueryParameter("state"),
                    idToken = data.getQueryParameter("id_token"),
                    error = data.getQueryParameter("error"),
                )
        if (accepted) {
            startActivity(
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            )
        }
        finish()
    }
}
