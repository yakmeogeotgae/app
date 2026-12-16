package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

/** 기록이 없는 복용의 줄 상태. `DoseRow`의 오른쪽 영역을 정한다(14-components 2절). */
enum class DoseRowTiming {
    /** 예정 1시간 전보다 앞. 기록하지 못한다 */
    WAIT,

    /** 예정 1시간 전 ~ 예정 전. 먹였어요만 */
    READY,

    /** 예정 ~ 예정+1시간의 분 끝. 잔소리와 먹였어요 */
    DUE,

    /** 놓침 ~ 예정한 날의 밤 12시 전. 잔소리와 먹였어요 */
    MISS,

    /** 예정한 날의 밤 12시가 지남. 버튼 없음 */
    CLOSED,
}

/**
 * 시간 판정의 한 곳(04 7절). 모든 함수는 예정 시각과 지금 시각을 받는 순수 함수다.
 * 하루는 가족 시간대(Asia/Seoul)의 0시부터 다음 날 0시 전까지다.
 */
object TimeRules {
    /** 예정 1시간 전부터 기록한다(DOSE-12, DOSE-13). 놓침도 예정+1시간에서 센다(DOSE-5). */
    private val hour: Duration = Duration.ofHours(1)

    /** 한 사람이 같은 가족에서 잔소리를 다시 받기까지 600초(NOTI-16 "10분"). */
    const val NUDGE_COOLDOWN_SECONDS: Int = 600

    // 기록이 없는 복용

    fun rowTiming(
        scheduledAt: Instant,
        now: Instant,
    ): DoseRowTiming =
        when {
            now >= deadline(scheduledAt) -> DoseRowTiming.CLOSED
            now < recordableFrom(scheduledAt) -> DoseRowTiming.WAIT
            now < scheduledAt -> DoseRowTiming.READY
            now < missedFrom(scheduledAt) -> DoseRowTiming.DUE
            else -> DoseRowTiming.MISS
        }

    /** 예정 1시간 전 ≤ 지금 < 예정한 날의 밤 12시 (DOSE-12, DOSE-14) */
    fun canRecord(
        scheduledAt: Instant,
        now: Instant,
    ): Boolean = now >= recordableFrom(scheduledAt) && now < deadline(scheduledAt)

    /** 예정 ≤ 지금 < 예정한 날의 밤 12시 (NOTI-4). 먹였거나 건너뛴 복용인지는 부르는 쪽이 본다. */
    fun canNudge(
        scheduledAt: Instant,
        now: Instant,
    ): Boolean = now >= scheduledAt && now < deadline(scheduledAt)

    /** 예정+1시간의 분이 끝났거나 예정한 날이 지났으면 놓침이다 (DOSE-5, DOSE-14). */
    fun unrecordedStatus(
        scheduledAt: Instant,
        now: Instant,
    ): DoseStatus = if (now >= missedFrom(scheduledAt) || now >= deadline(scheduledAt)) DoseStatus.MISSED else DoseStatus.PENDING

    // 기록

    /** 실제 먹인 시각의 범위: 예정 1시간 전 .. 지금 (DOSE-13). 기록할 수 있는 때보다 앞이면 null이다. */
    fun givenTimeRange(
        scheduledAt: Instant,
        now: Instant,
    ): ClosedRange<Instant>? {
        val earliest = recordableFrom(scheduledAt)
        return if (now >= earliest) earliest..now else null
    }

    /** 예정한 날의 0시 ≤ 지금 < 예정한 날의 밤 12시 (DOSE-15) */
    fun canSkip(
        scheduledAt: Instant,
        now: Instant,
    ): Boolean = now >= dayStart(scheduledAt) && now < deadline(scheduledAt)

    /** 기록한 사람만, 예정한 날의 밤 12시 전까지 (DOSE-7). 가족장도 다른 사람의 기록은 취소하지 못한다. */
    fun canCancel(
        scheduledAt: Instant,
        now: Instant,
        isRecorder: Boolean,
    ): Boolean = isRecorder && now < deadline(scheduledAt)

    /** 취소한 뒤의 상태 (DOSE-8): 놓침의 경계 앞이면 아직 먹이지 않음, 뒤면 놓침. */
    fun statusAfterCancel(
        scheduledAt: Instant,
        canceledAt: Instant,
    ): DoseStatus = unrecordedStatus(scheduledAt, canceledAt)

    // 잔소리

    /** 그 사람이 잔소리를 다시 받기까지 남은 초. 올림하고, 받을 수 있으면 0이다 (NOTI-16). */
    fun nudgeWaitSeconds(
        lastReceivedAt: Instant?,
        now: Instant,
    ): Int {
        if (lastReceivedAt == null) return 0
        val remaining = Duration.between(now, lastReceivedAt.plusSeconds(NUDGE_COOLDOWN_SECONDS.toLong()))
        // Duration의 초는 내림이고 나노초는 늘 0 이상이다.
        val ceiled = remaining.seconds + if (remaining.nano > 0) 1 else 0
        return ceiled.coerceAtLeast(0).toInt()
    }

    // 오늘 화면

    /** 그날 밤 11시. 이때부터 다음 날 0시~1시 전의 복용을 미리 기록할 수 있어 오늘 화면에 보인다(DOSE-12). */
    fun lateNightFrom(now: Instant): Instant = dayStart(now).plus(Duration.ofHours(23))

    /** 지금이 밤 11시 이후이고, 예정이 다음 날 0시 ≤ 예정 < 1시인지 (DOSE-12, 10-exceptions 5절 `내일 새벽`). */
    fun isTomorrowDawn(
        scheduledAt: Instant,
        now: Instant,
    ): Boolean {
        val tomorrow = deadline(now)
        return now >= lateNightFrom(now) && scheduledAt >= tomorrow && scheduledAt < tomorrow.plus(hour)
    }

    /** 화면을 다시 불러올 때: 복용마다 기록 가능·예정·놓침·마감과, 지금 날의 밤 11시·자정 중 지금 뒤의 가장 이른 시각(04 7절). */
    fun nextRefresh(
        scheduledAts: List<Instant>,
        now: Instant,
    ): Instant {
        val day = listOf(lateNightFrom(now), deadline(now))
        val doses = scheduledAts.flatMap { listOf(recordableFrom(it), it, missedFrom(it), deadline(it)) }
        return (day + doses).filter { it > now }.minOrNull() ?: deadline(now)
    }

    // 경계 시각

    /** 예정한 날의 0시 */
    fun dayStart(scheduledAt: Instant): Instant = FamilyCalendar.startOfDay(FamilyCalendar.date(scheduledAt))

    /** 예정한 날의 밤 12시 (다음 날 0시). 이 시각부터 기록, 건너뛰기, 취소, 잔소리를 하지 못한다. */
    fun deadline(scheduledAt: Instant): Instant = FamilyCalendar.startOfDay(FamilyCalendar.date(scheduledAt).plusDays(1))

    /** 예정 1시간 전 */
    fun recordableFrom(scheduledAt: Instant): Instant = scheduledAt.minus(hour)

    /** 놓침이 되는 시각: 예정+1시간이 든 분이 끝나는 때. 8:00 → 9:01:00 (DOSE-5). */
    fun missedFrom(scheduledAt: Instant): Instant = scheduledAt.plus(hour).truncatedTo(ChronoUnit.MINUTES).plus(1, ChronoUnit.MINUTES)
}
