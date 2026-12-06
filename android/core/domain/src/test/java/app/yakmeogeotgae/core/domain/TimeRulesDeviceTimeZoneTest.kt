package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.TimeRulesCases.Companion.instant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

/** 기기의 시간대(`TimeZone.setDefault`)를 바꾸는 테스트. 끝나면 되돌린다. */
class TimeRulesDeviceTimeZoneTest {
    private val original: TimeZone = TimeZone.getDefault()

    @After
    fun restore() {
        TimeZone.setDefault(original)
    }

    // 입력은 기기의 시간대를 바꾸기 전에 서울 시각의 epoch 초로 고정한다. FamilyCalendar로 만들면 입력과 판정이 함께 움직인다.
    // 서울 2026-12-04 08:00 = 1_796_338_800. 서울 08:00의 복용은 뉴욕에서 전날 18:00이다.
    private val scheduledAt: Instant = Instant.ofEpochSecond(1_796_338_800)

    /** 06:59:59, 07:00:00, 09:01:00, 00:00:00, 23:59:59, +1d 00:00:00, -1d 23:59:59 (서울) */
    private val probes: List<Instant> =
        listOf(-3_601L, -3_600L, 3_660L, -28_800L, 57_599L, 57_600L, -28_801L).map { scheduledAt.plusSeconds(it) }

    @Test
    fun `확인할 시각이 사례 파일의 표기와 같다`() {
        assertEquals(instant("08:00"), scheduledAt)
        assertEquals(
            listOf("06:59:59", "07:00:00", "09:01:00", "00:00:00", "23:59:59", "+1d 00:00:00", "-1d 23:59:59").map(::instant),
            probes,
        )
    }

    private fun judgeIn(zoneId: String): List<String> {
        TimeZone.setDefault(TimeZone.getTimeZone(zoneId))
        return probes
            .map { now ->
                listOf(
                    TimeRules.rowTiming(scheduledAt, now).name.lowercase(),
                    "${TimeRules.canRecord(scheduledAt, now)}",
                    "${TimeRules.canSkip(scheduledAt, now)}",
                    "${TimeRules.canCancel(scheduledAt, now, isRecorder = true)}",
                    TimeRules.unrecordedStatus(scheduledAt, now).name,
                ).joinToString(" ")
            }
    }

    @Test
    fun `기기의 시간대가 서울이 아니어도 판정이 서울일 때와 같다 (#16 AC-8)`() {
        val inSeoul = judgeIn("Asia/Seoul")

        listOf("America/New_York", "Pacific/Kiritimati").forEach { zoneId ->
            val elsewhere = judgeIn(zoneId)

            assertEquals(zoneId, inSeoul, elsewhere)
            // 기대값은 사례 파일과 DOSE-14·15: 23:59:59까지 기록·건너뛰기·취소, 다음 날 0시에 닫힘, 전날에는 건너뛰기 못 함
            assertEquals("miss true true true MISSED", elsewhere[4])
            assertEquals("closed false false false MISSED", elsewhere[5])
            assertEquals("wait false false true PENDING", elsewhere[6])
        }
    }
}
