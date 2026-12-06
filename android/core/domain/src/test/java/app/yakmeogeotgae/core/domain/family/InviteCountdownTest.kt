package app.yakmeogeotgae.core.domain.family

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** 초대 코드의 남은 시간. iOS `InviteCountdownTests`와 같다. */
class InviteCountdownTest {
    private val expiresAt = Instant.parse("2026-12-04T11:10:00Z")

    private fun remaining(seconds: Long): InviteRemaining = InviteCountdown.remaining(expiresAt, now = expiresAt.minusSeconds(seconds))

    @Test
    fun `시안의 23시간 12분이 남으면 23시간 12분이다 (#35 AC-3, App-5-Family)`() {
        assertEquals(InviteRemaining.HoursAndMinutes(23, 12), remaining(23 * 3600L + 12 * 60))
    }

    @Test
    fun `남은 분은 올림하고, 올림한 분이 60분 이상이면 시간과 분이다 (#35 AC-3, FAM-5)`() {
        val cases =
            listOf(
                3601L to InviteRemaining.HoursAndMinutes(1, 1),
                3600L to InviteRemaining.HoursAndMinutes(1, 0),
                3541L to InviteRemaining.HoursAndMinutes(1, 0),
                3540L to InviteRemaining.Minutes(59),
                3539L to InviteRemaining.Minutes(59),
            )
        cases.forEach { (seconds, expected) -> assertEquals("$seconds 초", expected, remaining(seconds)) }
    }

    @Test
    fun `1초라도 남으면 1분이고, 만료 시각부터는 만료다 (#35 AC-4, FAM-5)`() {
        assertEquals(InviteRemaining.Minutes(1), remaining(1))
        assertEquals(InviteRemaining.Expired, remaining(0))
        assertEquals(InviteRemaining.Expired, remaining(-1))
    }

    @Test
    fun `글자는 올림한 분이 하나 줄어드는 시각에 바뀌고, 마지막 1분은 만료 시각에 바뀐다 (#35 AC-3·AC-4)`() {
        val now = expiresAt.minusSeconds(3 * 60L + 20)

        assertEquals(expiresAt.minusSeconds(3 * 60L), InviteCountdown.nextChange(expiresAt, now))
        assertEquals(expiresAt, InviteCountdown.nextChange(expiresAt, expiresAt.minusSeconds(30)))
        assertNull(InviteCountdown.nextChange(expiresAt, expiresAt))
    }
}
