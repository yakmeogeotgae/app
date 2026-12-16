package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.domain.model.DoseUnit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.Clock
import java.time.ZoneOffset

/** 서버와 같은 약 등록·수정 규칙(RX-10, RX-16, RX-22). */
class MockApiClientMedicationTest {
    private val api = MockApiClient(Clock.fixed(MockData.designTime, ZoneOffset.UTC))

    private fun assertFails(
        expected: ApiError,
        block: suspend () -> Unit,
    ) {
        val error = assertThrows(ApiError::class.java) { runTest { block() } }
        assertEquals(expected, error)
    }

    @Test
    fun `이름은 줄여 저장하고 같은 이름은 거절한다`() =
        runTest {
            assertEquals("새 약", api.createMedication(ID.FAMILY, "  새   약 ", DoseUnit.ML, null).name)
            assertFails(ApiError.MedicationNameDuplicated) { api.createMedication(ID.FAMILY, "새 약", DoseUnit.ML, null) }
            assertFails(ApiError.BadRequest) { api.createMedication(ID.FAMILY, " ", DoseUnit.ML, null) }
        }

    @Test
    fun `처방한 적 있는 약은 메모만 바뀐다`() =
        runTest {
            assertEquals("메모", api.updateMedication(ID.HEART, "심장약", DoseUnit.TABLET, "메모").memo)
            assertFails(ApiError.Conflict(ApiConflict.Stale)) { api.updateMedication(ID.HEART, "심장약", DoseUnit.ML, null) }
        }
}
