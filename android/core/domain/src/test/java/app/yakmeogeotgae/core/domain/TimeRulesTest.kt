package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.TimeRulesCases.Companion.instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeRulesTest {
    private val cases = TimeRulesCases.shared

    @Test
    fun `기록이 없는 복용의 줄 상태, 기록·잔소리 가능, 상태가 공유 사례와 같다 (#16 AC-1, AC-2, DOSE-5·12·14, NOTI-4)`() {
        assertTrue(cases.cases.isNotEmpty())
        cases.cases.forEach { item ->
            val scheduledAt = instant(item.scheduled)
            val now = instant(item.now)
            val label = "${item.scheduled} @ ${item.now}"

            assertEquals(label, item.row, TimeRules.rowTiming(scheduledAt, now).name.lowercase())
            assertEquals(label, item.canRecord, TimeRules.canRecord(scheduledAt, now))
            assertEquals(label, item.canNudge, TimeRules.canNudge(scheduledAt, now))
            assertEquals(label, item.status, TimeRules.unrecordedStatus(scheduledAt, now).name)
        }
    }

    @Test
    fun `실제 먹인 시각의 범위는 예정 1시간 전부터 지금까지다 (#16 AC-3, DOSE-13)`() {
        assertTrue(cases.givenTimeRange.isNotEmpty())
        cases.givenTimeRange.forEach { item ->
            val range = TimeRules.givenTimeRange(instant(item.scheduled), instant(item.now))

            assertEquals("${item.scheduled} @ ${item.now}", instant(item.earliest)..instant(item.latest), range)
        }
    }

    @Test
    fun `기록할 수 있는 때보다 앞이면 실제 먹인 시각의 범위가 없다 (#16 AC-3, DOSE-12)`() {
        assertNull(TimeRules.givenTimeRange(instant("08:00"), instant("06:59:59")))
    }

    @Test
    fun `취소 뒤 상태는 취소한 시각이 놓침의 경계 앞인지로 정한다 (#16 AC-4, DOSE-8)`() {
        assertTrue(cases.afterCancel.isNotEmpty())
        cases.afterCancel.forEach { item ->
            val status = TimeRules.statusAfterCancel(instant(item.scheduled), instant(item.cancelAt))

            assertEquals("${item.scheduled} 취소 ${item.cancelAt}", item.status, status.name)
        }
    }

    @Test
    fun `건너뛰기는 예정한 날의 0시부터 밤 12시 전까지만 된다 (#16 AC-5, DOSE-15)`() {
        assertTrue(cases.skip.isNotEmpty())
        cases.skip.forEach { item ->
            assertEquals(
                "${item.scheduled} @ ${item.now}",
                item.canSkip,
                TimeRules.canSkip(instant(item.scheduled), instant(item.now)),
            )
        }
    }

    @Test
    fun `취소는 기록한 사람이 예정한 날의 밤 12시 전에만 한다 (#16 AC-6, DOSE-7)`() {
        assertTrue(cases.cancel.isNotEmpty())
        cases.cancel.forEach { item ->
            assertEquals(
                "${item.scheduled} @ ${item.now} 기록한 사람 ${item.isRecorder}",
                item.canCancel,
                TimeRules.canCancel(instant(item.scheduled), instant(item.now), item.isRecorder),
            )
        }
    }

    @Test
    fun `잔소리는 마지막으로 받은 때부터 10분을 기다린다 (#16 AC-7, NOTI-16)`() {
        assertTrue(cases.nudgeCooldown.isNotEmpty())
        cases.nudgeCooldown.forEach { item ->
            assertEquals(
                "${item.lastReceivedAt ?: "없음"} @ ${item.now}",
                item.waitSeconds,
                TimeRules.nudgeWaitSeconds(item.lastReceivedAt?.let(::instant), instant(item.now)),
            )
        }
    }

    @Test
    fun `잔소리 대기의 남은 초는 올림한다 (#16 AC-7, NOTI-16)`() {
        val last = instant("08:05:00")

        assertEquals(599, TimeRules.nudgeWaitSeconds(last, last.plusMillis(1500)))
        assertEquals(600, TimeRules.nudgeWaitSeconds(last, last.plusMillis(500)))
    }

    @Test
    fun `내일 새벽 구역에 들어가는지가 공유 사례와 같다 (#23 AC-1, DOSE-12)`() {
        assertTrue(cases.tomorrowDawn.isNotEmpty())
        cases.tomorrowDawn.forEach { item ->
            val result = TimeRules.isTomorrowDawn(instant(item.scheduled), instant(item.now))

            assertEquals("${item.scheduled} @ ${item.now}", item.inTomorrowDawn, result)
        }
    }

    @Test
    fun `다음에 다시 불러올 시각이 공유 사례와 같다 (#23 AC-1, DOSE-5, DOSE-14)`() {
        assertTrue(cases.nextRefresh.isNotEmpty())
        cases.nextRefresh.forEach { item ->
            val next = TimeRules.nextRefresh(listOf(instant(item.scheduled)), instant(item.now))

            assertEquals("${item.scheduled} @ ${item.now}", instant(item.next), next)
        }
    }
}
