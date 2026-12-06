package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.json.LocalDateSerializer
import app.yakmeogeotgae.core.domain.json.LocalTimeSerializer
import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import app.yakmeogeotgae.core.domain.json.YakJSON
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class YakJSONTest {
    private fun <T> decode(
        serializer: KSerializer<T>,
        text: String,
    ): T = YakJSON.json.decodeFromString(serializer, "\"$text\"")

    private fun <T> encode(
        serializer: KSerializer<T>,
        value: T,
    ): String = YakJSON.json.encodeToString(serializer, value)

    @Test
    fun `오프셋 없는 서버 시각을 서울 시각으로 읽는다 (#16 AC-25)`() {
        val instant = decode(ServerDateTimeSerializer, "2026-12-04T20:00:00")

        // 2026-12-04 20:00 서울 = 2026-12-04 11:00 UTC
        assertEquals(Instant.ofEpochSecond(1_796_382_000), instant)
    }

    @Test
    fun `시각을 오프셋 없는 서울 시각 문자열로 쓰고 초 아래 자리는 버린다 (#16 AC-25)`() {
        val instant = Instant.ofEpochSecond(1_796_382_000, 750_000_000)

        assertEquals("\"2026-12-04T20:00:00\"", encode(ServerDateTimeSerializer, instant))
    }

    @Test
    fun `오프셋이 있거나 형식이 다른 시각은 읽지 않는다 (#16 AC-25)`() {
        listOf(
            "2026-12-04T20:00:00+09:00",
            "2026-12-04T20:00:00Z",
            "2026-12-04 20:00:00",
            "2026-12-04T20:00",
            "2026-13-04T20:00:00",
            "2026-12-04T20:00:00.5",
        ).forEach { text ->
            assertThrows(text, SerializationException::class.java) { decode(ServerDateTimeSerializer, text) }
        }
    }

    @Test
    fun `날짜는 yyyy-MM-dd로 읽고 쓴다 (#16 AC-25)`() {
        val date = decode(LocalDateSerializer, "2026-12-04")

        assertEquals(LocalDate.of(2026, 12, 4), date)
        assertEquals("\"2026-12-04\"", encode(LocalDateSerializer, date))
    }

    @Test
    fun `하루 중 시각은 HH-mm으로 읽고 쓴다 (#16 AC-25)`() {
        val time = decode(LocalTimeSerializer, "08:05")

        assertEquals(LocalTime.of(8, 5), time)
        assertEquals("\"08:05\"", encode(LocalTimeSerializer, time))
    }

    @Test
    fun `범위 밖의 날짜와 시각은 읽지 않는다 (#16 AC-25)`() {
        assertThrows(SerializationException::class.java) { decode(LocalDateSerializer, "2026-02-30") }
        assertThrows(SerializationException::class.java) { decode(LocalTimeSerializer, "24:00") }
        assertThrows(SerializationException::class.java) { decode(LocalTimeSerializer, "8:00") }
        assertThrows(SerializationException::class.java) { decode(LocalTimeSerializer, "08:00:00") }
    }

    @Test
    fun `서울 날짜의 0시와 그 날짜의 시각을 구한다`() {
        val day = LocalDate.of(2026, 12, 4)

        assertEquals(Instant.ofEpochSecond(1_796_310_000), FamilyCalendar.startOfDay(day))
        assertEquals(Instant.ofEpochSecond(1_796_382_000), FamilyCalendar.instant(day, LocalTime.of(20, 0)))
        assertEquals(LocalDate.of(2026, 12, 3), FamilyCalendar.date(Instant.ofEpochSecond(1_796_309_999)))
    }
}
