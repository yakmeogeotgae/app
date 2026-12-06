package app.yakmeogeotgae.core.data.api.support

import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** 테스트에서 시간을 옮기는 시계. 기다리지 않고 시각만 바꾼다. */
class MutableClock(
    @Volatile private var current: Instant,
) : Clock() {
    fun set(instant: Instant) {
        current = instant
    }

    override fun instant(): Instant = current

    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId): Clock = this
}
