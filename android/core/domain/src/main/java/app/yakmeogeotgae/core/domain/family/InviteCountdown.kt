package app.yakmeogeotgae.core.domain.family

import java.time.Duration
import java.time.Instant

/** 초대 코드의 남은 시간(FAM-5, 10-exceptions 2절). iOS `InviteRemaining`과 같다. */
sealed interface InviteRemaining {
    /** 올림한 분이 60분 이상. `{h}시간 {m}분 남았어요` */
    data class HoursAndMinutes(
        val hours: Int,
        val minutes: Int,
    ) : InviteRemaining

    /** 올림한 분이 59분 이하. `{m}분 남았어요`(warn 색) */
    data class Minutes(
        val minutes: Int,
    ) : InviteRemaining

    /** 만료. 카드가 코드 만들기 전 모양이 된다 */
    data object Expired : InviteRemaining
}

/** 초대 코드의 남은 시간을 센다. 남은 분은 올림한다(spec #33 "AI가 정한 것"). 순수 함수다. */
object InviteCountdown {
    private const val SECONDS_PER_MINUTE = 60L
    private const val MINUTES_PER_HOUR = 60

    fun remaining(
        expiresAt: Instant,
        now: Instant,
    ): InviteRemaining {
        val minutes = remainingMinutes(expiresAt, now)
        return when {
            minutes <= 0 -> InviteRemaining.Expired
            minutes < MINUTES_PER_HOUR -> InviteRemaining.Minutes(minutes)
            else -> InviteRemaining.HoursAndMinutes(minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
        }
    }

    /** 보여 줄 글자가 다음에 바뀌는 시각. 만료됐으면 null이다. */
    fun nextChange(
        expiresAt: Instant,
        now: Instant,
    ): Instant? {
        val minutes = remainingMinutes(expiresAt, now)
        if (minutes <= 0) return null
        return expiresAt.minusSeconds((minutes - 1) * SECONDS_PER_MINUTE)
    }

    private fun remainingMinutes(
        expiresAt: Instant,
        now: Instant,
    ): Int {
        val millis = Duration.between(now, expiresAt).toMillis()
        if (millis <= 0) return 0
        val perMinute = SECONDS_PER_MINUTE * 1_000
        return ((millis + perMinute - 1) / perMinute).toInt()
    }
}
