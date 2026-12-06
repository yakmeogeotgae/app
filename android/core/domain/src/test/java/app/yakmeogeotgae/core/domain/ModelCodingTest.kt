package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.json.YakJSON
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ModelCodingTest {
    private val json = YakJSON.json
    private val day = LocalDate.of(2026, 12, 4)

    @Test
    fun `서버 형식의 복용 JSON을 읽는다 (#16 AC-25)`() {
        val text =
            """
            {
              "id": "dose-1", "prescriptionId": "rx-1", "petId": "pet-1", "medicationId": "med-1",
              "scheduledAt": "2026-12-04T20:00:00", "amount": 0.5, "status": "GIVEN",
              "recordedBy": "member-1", "recordedAt": "2026-12-04T20:03:00", "givenAt": "2026-12-04T20:00:00",
              "history": [
                { "kind": "SKIPPED", "memberId": "member-2", "recordedAt": "2026-12-04T19:30:00",
                  "skipReason": "병원", "canceledAt": "2026-12-04T19:40:00" },
                { "kind": "GIVEN", "memberId": "member-1", "recordedAt": "2026-12-04T20:03:00",
                  "givenAt": "2026-12-04T20:00:00" }
              ]
            }
            """.trimIndent()

        val dose = json.decodeFromString(Dose.serializer(), text)

        val eight = FamilyCalendar.instant(day, LocalTime.of(20, 0))
        assertEquals(eight, dose.scheduledAt)
        assertEquals(0.5, dose.amount, 0.0)
        assertEquals(DoseStatus.GIVEN, dose.status)
        assertEquals("member-1", dose.recordedBy)
        assertEquals(eight, dose.givenAt)
        assertNull(dose.skipReason)
        assertEquals(2, dose.history.size)
        assertEquals(DoseRecordKind.SKIPPED, dose.history[0].kind)
        assertEquals(eight.minusSeconds(20 * 60), dose.history[0].canceledAt)
        assertEquals(dose.history[1], dose.activeRecord)
    }

    @Test
    fun `복용을 쓰면 서버 형식이고 다시 읽으면 같다 (#16 AC-25)`() {
        val at = FamilyCalendar.instant(day, LocalTime.of(8, 0))
        val dose =
            Dose(
                id = "d",
                prescriptionId = "rx",
                petId = "p",
                medicationId = "med",
                scheduledAt = at,
                amount = 1.0,
                status = DoseStatus.PENDING,
                recordedBy = null,
                recordedAt = null,
                givenAt = null,
                skipReason = null,
                history = emptyList(),
            )

        val text = json.encodeToString(Dose.serializer(), dose)

        assertTrue(text, text.contains("\"scheduledAt\":\"2026-12-04T08:00:00\""))
        assertFalse(text, text.contains("null"))
        assertEquals(dose, json.decodeFromString(Dose.serializer(), text))
    }

    @Test
    fun `모든 기록이 취소된 복용에는 지금 기록이 없다`() {
        val at = FamilyCalendar.instant(day, LocalTime.of(8, 0))
        val canceled = DoseRecord(DoseRecordKind.GIVEN, "m", at, givenAt = null, skipReason = null, canceledAt = at)
        val dose =
            Dose(
                id = "d",
                prescriptionId = "rx",
                petId = "p",
                medicationId = "med",
                scheduledAt = at,
                amount = 1.0,
                status = DoseStatus.PENDING,
                recordedBy = null,
                recordedAt = null,
                givenAt = null,
                skipReason = null,
                history = listOf(canceled),
            )

        assertNull(dose.activeRecord)
    }

    @Test
    fun `처방의 반복 일정 네 가지를 읽고 같은 JSON으로 쓴다 (#16 AC-25, RX-11)`() {
        listOf(
            """{"type":"DAILY"}""" to RepeatRule.Daily,
            """{"type":"WEEKDAYS","weekdays":["MON","FRI"]}""" to RepeatRule.Weekdays(listOf(Weekday.MONDAY, Weekday.FRIDAY)),
            """{"type":"EVERY_N_DAYS","intervalDays":2}""" to RepeatRule.EveryNDays(2),
            """{"type":"MONTHLY_DAY","dayOfMonth":31}""" to RepeatRule.MonthlyDay(31),
        ).forEach { (text, expected) ->
            val rule = json.decodeFromString(RepeatRule.serializer(), text)
            val encoded = json.encodeToString(RepeatRule.serializer(), rule)

            assertEquals(expected, rule)
            // 키의 순서와 관계없이 같은 JSON이다(iOS는 키를 정렬해 쓴다).
            assertEquals(Json.parseToJsonElement(text), Json.parseToJsonElement(encoded))
        }
    }

    @Test
    fun `모르는 반복 일정은 읽지 않는다`() {
        assertThrows(SerializationException::class.java) {
            json.decodeFromString(RepeatRule.serializer(), """{"type":"YEARLY"}""")
        }
    }

    @Test
    fun `서버 형식의 처방 JSON을 읽는다 (#16 AC-25)`() {
        val text =
            """
            {
              "id": "rx-1", "petId": "pet-1", "medicationId": "med-1",
              "repeat": { "type": "EVERY_N_DAYS", "intervalDays": 2 },
              "times": [ { "time": "19:00", "amount": 3 } ],
              "startDate": "2026-11-04", "endDate": "2026-12-10"
            }
            """.trimIndent()

        val prescription = json.decodeFromString(Prescription.serializer(), text)

        assertEquals(RepeatRule.EveryNDays(2), prescription.repeat)
        assertEquals(listOf(DoseTime(LocalTime.of(19, 0), 3.0)), prescription.times)
        assertEquals(LocalDate.of(2026, 11, 4), prescription.startDate)
        assertEquals(LocalDate.of(2026, 12, 10), prescription.endDate)
        assertNull(prescription.endedAt)
    }

    @Test
    fun `약의 단위는 RX-15의 9개다 (RX-15)`() {
        // 정, ml, mg, 포, 캡슐, 방울, 개, 스푼, 회
        assertEquals(
            listOf("TABLET", "ML", "MG", "PACKET", "CAPSULE", "DROP", "PIECE", "SPOON", "TIMES"),
            DoseUnit.entries.map { it.name },
        )
    }

    @Test
    fun `닉네임이 없는 회원은 탈퇴한 회원이다 (MEM-15)`() {
        assertTrue(Member("m", nickname = null, icon = null).isWithdrawn)
        assertFalse(Member("m", nickname = "누나", icon = "flower").isWithdrawn)
    }
}
