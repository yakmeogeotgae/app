package app.yakmeogeotgae.core.domain.model

import java.time.LocalDate

/** 앱을 열 때 서버가 알려 주는 것(10-exceptions 7절). 백엔드에 이 API가 없어 실제 서버에서는 비어 있다(spec #44). iOS `AppNotice`와 같다. */
data class AppNotice(
    /** 이 버전보다 낮으면 업데이트해야 쓸 수 있다 */
    val minimumVersion: String? = null,
    /** 이 날부터 이용약관이 바뀐다(NOTI-9) */
    val termsChangesOn: LocalDate? = null,
) {
    /** `1.2.10`은 `1.2.9`보다 새것이다. `1.0`과 `1.0.0`은 같다. 최소 버전이 없으면 업데이트를 요구하지 않는다 */
    fun requiresUpdate(current: String): Boolean {
        val minimum = minimumVersion?.let(::parts) ?: return false
        val installed = parts(current)
        for (index in 0 until maxOf(minimum.size, installed.size)) {
            val difference = installed.getOrElse(index) { 0 }.compareTo(minimum.getOrElse(index) { 0 })
            if (difference != 0) return difference < 0
        }
        return false
    }

    private fun parts(version: String): List<Int> = version.split('.').map { it.toIntOrNull() ?: 0 }
}
