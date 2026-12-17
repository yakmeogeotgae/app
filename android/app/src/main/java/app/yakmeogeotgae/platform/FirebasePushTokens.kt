package app.yakmeogeotgae.platform

import android.content.Context
import app.yakmeogeotgae.core.data.push.PushTokens
import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** FCM의 토큰(#43). `google-services.json`이 없는 빌드는 Firebase가 시작하지 않아 아무것도 하지 않는다(AC-12). */
class FirebasePushTokens(
    private val context: Context,
) : PushTokens {
    private val messaging: FirebaseMessaging?
        get() = if (FirebaseApp.getApps(context).isEmpty()) null else FirebaseMessaging.getInstance()

    override suspend fun currentToken(): String? = messaging?.token?.awaitOrNull()

    override suspend fun deleteToken() {
        messaging?.deleteToken()?.awaitOrNull()
    }

    private suspend fun <T> Task<T>.awaitOrNull(): T? =
        suspendCancellableCoroutine { continuation ->
            addOnCompleteListener { continuation.resume(if (it.isSuccessful) it.result else null) }
        }
}
