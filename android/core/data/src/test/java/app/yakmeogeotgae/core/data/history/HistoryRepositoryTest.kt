package app.yakmeogeotgae.core.data.history

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class HistoryRepositoryTest {
    private val api = MockApiClient(clock = DesignTime.fixed())
    private val today = FamilyCalendar.date(DesignTime.fixed().instant())
    private val december = YearMonth.of(2026, 12)

    private suspend fun marks(petId: String? = null): List<String> =
        api.doseMarks(ID.FAMILY, december, petId).map { "${it.date.dayOfMonth} ${it.mark}" }

    @Test
    fun `놓침이 하나라도 있으면 놓침, 모두 기록했으면 완료다 (#31 AC-3, DOSE-10)`() =
        runTest {
            assertEquals(listOf("1 COMPLETED", "2 MISSED", "3 COMPLETED", "4 MISSED"), marks())
        }

    @Test
    fun `놓침이 없고 아직 먹이지 않은 복용이 있는 날은 표시가 없다 (#31 AC-3, spec 168 AC-5)`() =
        runTest {
            assertEquals(listOf("1 COMPLETED", "2 COMPLETED", "3 COMPLETED", "4 MISSED"), marks(ID.BORI))
            // 콩이의 오늘은 오후 8시와 10시가 남아 있다
            assertEquals(listOf("1 COMPLETED", "2 MISSED", "3 COMPLETED"), marks(ID.KONGI))
        }

    @Test
    fun `그 가족에 없는 반려동물의 표시는 찾을 수 없다 (spec 168 AC-14)`() =
        runTest {
            expectError(ApiError.NotFound) { api.doseMarks(ID.FAMILY, december, ID.NABI) }
        }

    @Test
    fun `고른 날이 없으면 복용 없이 표시만 읽는다 (#31 AC-6)`() =
        runTest {
            val family = api.families().first { it.id == ID.FAMILY }

            val snapshot = HistoryRepository(api).load(family, december.plusMonths(1), date = null, petId = null, today = today)

            assertTrue(snapshot.marks.isEmpty())
            assertTrue(snapshot.day.doses.isEmpty())
            assertEquals(6, snapshot.todayScheduledAts.size)
        }
}
