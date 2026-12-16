package app.yakmeogeotgae.platform

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import app.yakmeogeotgae.feature.alerts.AlertStore

enum class NotificationStatus {
    /** 아직 시스템 권한 창을 띄운 적이 없다(Android 13 이상) */
    NOT_DETERMINED,
    DENIED,
    AUTHORIZED,
}

/** 알림 권한(NOTI-14). 끄고 켜는 것은 휴대폰 설정이다. 권한 창은 화면이 연다. */
interface NotificationPermission {
    suspend fun status(): NotificationStatus
}

/** Android 12 이하는 권한 창이 없어 켜짐과 꺼짐만 있다(spec #39 AC-7a). */
class SystemNotificationPermission(
    private val context: Context,
    private val store: AlertStore,
) : NotificationPermission {
    override suspend fun status(): NotificationStatus {
        if (context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()) {
            // 설정에서 켠 적이 있으면, 나중에 끈 것을 `묻기 전`이 아니라 `꺼짐`으로 본다.
            if (!store.requestedPermission()) store.saveRequestedPermission()
            return NotificationStatus.AUTHORIZED
        }
        val canAsk =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                !store.requestedPermission()
        return if (canAsk) NotificationStatus.NOT_DETERMINED else NotificationStatus.DENIED
    }
}

/** 디버그 상황과 테스트용. `set`으로 정하기 전에는 `base`를 따른다. */
class SimulatedNotificationPermission(
    private val base: NotificationPermission? = null,
    @Volatile private var value: NotificationStatus? = null,
) : NotificationPermission {
    override suspend fun status(): NotificationStatus = value ?: base?.status() ?: NotificationStatus.NOT_DETERMINED

    fun set(status: NotificationStatus) {
        value = status
    }
}
