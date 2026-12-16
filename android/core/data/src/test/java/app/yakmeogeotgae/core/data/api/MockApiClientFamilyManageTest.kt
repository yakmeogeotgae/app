package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.MutableClock
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** 가족 이름 바꾸기와 삭제의 목 API. iOS `FamilyManageTests`와 같다. */
class MockApiClientFamilyManageTest {
    private val clock = MutableClock(DesignTime.now)

    private fun api(member: String = ID.TAEPUNG) = MockApiClient(clock = clock, currentMemberId = member)

    @Test
    fun `가족장이 이름을 바꾸면 앞뒤 공백을 뺀 새 이름이 가족 목록에 남는다 (#65 AC-3, FAM-10)`() =
        runTest {
            val api = api()

            val renamed = FamilyRepository(api, InMemoryLastFamilyStore()).rename(ID.FAMILY, " 콩이 집 ")

            assertEquals("콩이 집", renamed.name)
            assertEquals("콩이 집", api.families().first { it.id == ID.FAMILY }.name)
        }

    @Test
    fun `이름이 규칙 밖이면 400, 가족장이 아니면 403이다 (백엔드 spec 64 AC-2·AC-3)`() =
        runTest {
            expectError(ApiError.BadRequest) { api().renameFamily(ID.FAMILY, "우리집!") }
            expectError(ApiError.Forbidden) { api(ID.MOM).renameFamily(ID.FAMILY, "우리집") }
            expectError(ApiError.Forbidden) { api(ID.MOM).deleteFamily(ID.FAMILY) }
        }

    @Test
    fun `구성원이 있으면 삭제가 409이고, 혼자면 가족이 없어진다 (#65 AC-7·AC-8, FAM-16)`() =
        runTest {
            val api = api()
            expectError(ApiError.Conflict(ApiConflict.Stale)) { api.deleteFamily(ID.FAMILY) }

            api.simulateFreshFamily()
            api.deleteFamily(ID.FAMILY)

            assertFalse(api.families().any { it.id == ID.FAMILY })
        }

    @Test
    fun `이미 없는 가족의 삭제는 성공으로 본다 (#65 AC-8 404)`() =
        runTest {
            val api = api()

            FamilyRepository(api, InMemoryLastFamilyStore()).delete("family-none")
        }
}
