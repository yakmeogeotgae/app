package app.yakmeogeotgae.core.data.family

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RepeatRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

/** 가족 탭 한 장과 가족 관리 저장소 함수. iOS `FamilyOverviewTests`와 같다. */
class FamilyOverviewTest {
    private val today = DesignTime.day

    private fun repository(api: MockApiClient) = FamilyRepository(api, InMemoryLastFamilyStore())

    private fun api(
        member: String = ID.TAEPUNG,
        failure: Exception? = null,
    ) = MockApiClient(clock = DesignTime.fixed(), currentMemberId = member, failure = failure)

    private suspend fun expectAppError(
        expected: AppError,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: AppError) {
            assertEquals(expected, e)
            return
        }
        fail("$expected 를 던지지 않았다")
    }

    @Test
    fun `가족장 태풍의 가족 탭에는 코드, 구성원 4명, 반려동물 둘과 약 수, 별 1마리, 내보낸 사람 1명이 있다 (#35 AC-2·AC-11·AC-17·AC-20)`() =
        runTest {
            val overview = repository(api()).overview(ID.FAMILY, today)

            assertEquals(ID.TAEPUNG, overview.meId)
            assertTrue(overview.isLeader)
            assertEquals("태풍", overview.leaderNickname)
            assertEquals(MockData.Code.KONGINE, overview.invite?.code)
            assertEquals(listOf("태풍", "누나", "엄마", "아빠"), overview.members.map { it.nickname })
            assertEquals(listOf("콩이", "보리"), overview.pets.map { it.pet.name })
            assertEquals(listOf(3, 2), overview.pets.map { it.medicationCount })
            assertEquals(1, overview.starredCount)
            assertEquals(1, overview.bannedCount)
        }

    @Test
    fun `가족장이 아닌 엄마는 코드와 내보낸 사람 없이 가족 탭을 본다 (#35 AC-10, FAM-9)`() =
        runTest {
            val overview = repository(api(ID.MOM)).overview(ID.FAMILY, today)

            assertFalse(overview.isLeader)
            assertEquals("태풍", overview.leaderNickname)
            assertNull(overview.invite)
            assertEquals(0, overview.bannedCount)
        }

    @Test
    fun `구성원은 가족장이 첫 줄이고 나머지는 서버 순서다 (#35 AC-11, FAM-20)`() =
        runTest {
            val overview = repository(api()).overview(ID.STUDIO, today)

            assertEquals(listOf("엄마", "태풍"), overview.members.map { it.nickname })
            assertTrue(overview.members.first().leader)
        }

    @Test
    fun `약 수는 끝나지 않았고 끝나는 날이 오늘이나 뒤인 처방만 센다 (#35 AC-17)`() {
        fun rx(
            id: String,
            endDate: LocalDate?,
            endedAt: Instant? = null,
            pet: String = ID.KONGI,
        ) = Prescription(id, pet, ID.HEART, RepeatRule.Daily, emptyList(), today.minusDays(10), endDate, endedAt)
        val prescriptions =
            listOf(
                rx("open", endDate = null),
                rx("today", endDate = today),
                rx("yesterday", endDate = today.minusDays(1)),
                rx("ended", endDate = null, endedAt = DesignTime.now),
                rx("other", endDate = null, pet = ID.BORI),
            )

        assertEquals(2, FamilyOverview.medicationCount(ID.KONGI, prescriptions, today))
    }

    @Test
    fun `새 가족은 혼자이고 코드와 반려동물이 없다 (#35 AC-5·AC-18)`() =
        runTest {
            val api = api()
            api.simulateFreshFamily()

            val overview = repository(api).overview(ID.FAMILY, today)

            assertEquals(1, overview.members.size)
            assertNull(overview.invite)
            assertTrue(overview.pets.isEmpty())
            assertEquals(0, overview.starredCount)
        }

    @Test
    fun `관리 요청의 403·404·5xx는 AppError로 바꾼다 (#35 AC-16)`() =
        runTest {
            expectAppError(AppError.Forbidden) { repository(api(ID.MOM)).remove(ID.FAMILY, ID.DAD) }
            expectAppError(AppError.NotFound) { repository(api()).unban(ID.FAMILY, ID.DAD) }
            val failing = repository(api(failure = ApiError.Server))
            expectAppError(AppError.Server) { failing.createInvite(ID.FAMILY) }
            expectAppError(AppError.Server) { failing.bans(ID.FAMILY) }
        }
}
