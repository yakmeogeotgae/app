package app.yakmeogeotgae.core.domain.time

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * 정한 시각에서 시작해 기기 시계와 같은 빠르기로 흐르는 시계. 디버그 빌드에서 시안의 시각으로 열고
 * 경계 시각의 다시 불러오기(M8)를 보려고 쓴다. iOS `ShiftedClock`과 같다.
 */
class ShiftedClock(
    startingAt: Instant,
    private val base: Clock,
) : Clock() {
    private val offset: Duration = Duration.between(base.instant(), startingAt)

    override fun instant(): Instant = base.instant().plus(offset)

    override fun getZone(): ZoneId = base.zone

    override fun withZone(zone: ZoneId): Clock = ShiftedClock(instant(), base.withZone(zone))
}
