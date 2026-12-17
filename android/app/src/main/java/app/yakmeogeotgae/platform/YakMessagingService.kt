package app.yakmeogeotgae.platform

import app.yakmeogeotgae.flow.PushInbox
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** FCM 토큰의 갱신과, 앱이 앞에 있을 때 온 푸시를 받는다. */
@AndroidEntryPoint
class YakMessagingService : FirebaseMessagingService() {
    @Inject lateinit var inbox: PushInbox

    override fun onNewToken(token: String) {
        inbox.tokenChanged()
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val notification = message.notification ?: return
        PushNotifications.show(this, message.messageId.hashCode(), notification.title, notification.body, message.data)
    }
}
