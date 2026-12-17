package app.yakmeogeotgae.platform

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import app.yakmeogeotgae.MainActivity
import app.yakmeogeotgae.R
import app.yakmeogeotgae.core.domain.push.PushPayload
import app.yakmeogeotgae.core.designsystem.R as DesignR

/** 알림 채널과, 앱이 앞에 있을 때 온 푸시의 알림(#43 AC-11). 앱이 뒤에 있으면 FCM이 같은 채널에 띄운다. */
object PushNotifications {
    const val CHANNEL_ID = "yak_default"

    fun createChannel(context: Context) {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.app_name), NotificationManager.IMPORTANCE_HIGH),
        )
    }

    fun show(
        context: Context,
        id: Int,
        title: String?,
        body: String?,
        data: Map<String, String>,
    ) {
        val intent =
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        data.forEach { (key, value) -> intent.putExtra(key, value) }
        val open =
            PendingIntent.getActivity(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification =
            android.app.Notification
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(DesignR.drawable.ic_bell)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(
                    android.app.Notification
                        .BigTextStyle()
                        .bigText(body),
                ).setContentIntent(open)
                .setAutoCancel(true)
                .build()
        // 알림 권한이 없으면 시스템이 버린다
        context.getSystemService(NotificationManager::class.java).notify(id, notification)
    }

    /** 누른 알림으로 열린 인텐트의 값. 최근 앱 목록에서 다시 연 것은 누른 것이 아니다. */
    fun payload(intent: Intent?): PushPayload? {
        if (intent == null || intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
        val extras: Bundle = intent.extras ?: return null
        return PushPayload.of(listOf("type", "familyId", "scheduledAt", "doseId").associateWith { extras.getString(it) })
    }
}
