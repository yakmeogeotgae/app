package app.yakmeogeotgae.core.data.today

import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.MockScenario
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.domain.model.Family
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class TodayRepositoryTest {
    private val api = MockApiClient(DesignTime.fixed())
    private val repository = TodayRepository(api)
    private val family = Family(ID.FAMILY, "콩이네", ID.TAEPUNG, emptyList())

    @Test
    fun `오늘과 내일의 복용, 내 회원, 구성원을 함께 읽는다 (#23 AC-1)`() =
        runTest {
            val snapshot = repository.load(family, DesignTime.now)

            assertEquals(DesignTime.day, snapshot.day)
            assertEquals(6, snapshot.doses.size)
            assertEquals(5, snapshot.tomorrowDoses.size)
            assertEquals(ID.TAEPUNG, snapshot.meId)
            assertEquals(4, snapshot.members.size)
        }

    @Test
    fun `내가 속한 다른 가족은 빈 목록이다 (#23 AC-1)`() =
        runTest {
            val snapshot = repository.load(Family(ID.STUDIO, "자취방", ID.MOM, emptyList()), DesignTime.now)

            assertTrue(snapshot.doses.isEmpty())
        }

    @Test
    fun `내가 없는 가족은 notFound다`() =
        runTest {
            try {
                repository.load(Family(ID.PARENTS, "본가", ID.DAD, emptyList()), DesignTime.now)
                fail()
            } catch (error: AppError) {
                assertEquals(AppError.NotFound, error)
            }
        }

    @Test
    fun `내일 새벽 시나리오에만 갑상선약 복용이 있다 (#23 AC-1)`() =
        runTest {
            val lateNight = TodayRepository(MockApiClient(DesignTime.fixed(DesignTime.at(23, 40)), scenario = MockScenario.LATE_NIGHT))

            val snapshot = lateNight.load(family, DesignTime.at(23, 40))

            assertEquals(ID.DOSE_THYROID, snapshot.tomorrowDoses.first().id)
            assertTrue(snapshot.doses.all { it.activeRecord != null })
        }
}
