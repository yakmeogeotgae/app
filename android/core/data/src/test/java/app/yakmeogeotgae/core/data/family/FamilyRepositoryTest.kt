package app.yakmeogeotgae.core.data.family

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.pet.PetRegisterOutcome
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class FamilyRepositoryTest {
    private val api = MockApiClient(clock = DesignTime.fixed())
    private val store = InMemoryLastFamilyStore()
    private val repository = FamilyRepository(api, store)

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
    fun `마지막으로 본 가족에 속해 있으면 그 가족이다 (#20 AC-36)`() =
        runTest {
            store.save(MockData.ID.STUDIO)

            assertEquals(MockData.ID.STUDIO, repository.currentFamily()?.id)
        }

    @Test
    fun `마지막으로 본 가족이 없거나 속하지 않으면 첫 가족이고 그 가족을 저장한다 (#20 AC-36, AC-37)`() =
        runTest {
            store.save(MockData.ID.PARENTS)

            assertEquals(MockData.ID.FAMILY, repository.currentFamily()?.id)
            assertEquals(MockData.ID.FAMILY, store.load())
        }

    @Test
    fun `속한 가족이 없으면 지금 가족이 없다 (FAM-19)`() =
        runTest {
            val newbie = MockApiClient(clock = DesignTime.fixed(), currentMemberId = MockData.ID.DAD)
            newbie.simulateRemoval(MockData.ID.FAMILY)
            newbie.simulateRemoval(MockData.ID.PARENTS)

            assertNull(FamilyRepository(newbie, store).currentFamily())
        }

    @Test
    fun `가족을 만들면 지금 가족으로 저장한다 (#20 AC-8, AC-37)`() =
        runTest {
            val family = repository.create("  우리   집")

            assertEquals("우리 집", family.name)
            assertEquals(family.id, store.load())
        }

    @Test
    fun `요약은 구성원 수, 별로 보낸 반려동물을 뺀 수, 가족장인지다 (#20 AC-33, PET-10)`() =
        runTest {
            val summaries = repository.summaries()

            assertEquals(listOf(MockData.ID.FAMILY, MockData.ID.STUDIO), summaries.map { it.family.id })
            assertEquals(FamilySummary(summaries[0].family, memberCount = 4, petCount = 2, isLeader = true), summaries[0])
            assertEquals(FamilySummary(summaries[1].family, memberCount = 2, petCount = 1, isLeader = false), summaries[1])
        }

    @Test
    fun `확인 결과 - 참여하지 않은 가족 (#20 AC-24)`() =
        runTest {
            assertEquals(
                InviteCheckOutcome.Found(InviteCheck(MockData.ID.PARENTS, "본가", joined = false)),
                repository.checkInvite(MockData.Code.PARENTS),
            )
        }

    @Test
    fun `확인 결과 - 이미 참여한 가족 (#20 AC-23)`() =
        runTest {
            val outcome = repository.checkInvite(MockData.Code.KONGINE)

            assertEquals(MockData.ID.FAMILY, (outcome as InviteCheckOutcome.AlreadyJoined).family.id)
        }

    @Test
    fun `확인 결과 - 404, 403, 429 (#20 AC-21, AC-22, AC-25)`() =
        runTest {
            assertEquals(InviteCheckOutcome.InvalidCode, repository.checkInvite("ZZZZZZ"))
            repeat(3) { repository.checkInvite("ZZZZZZ") }
            assertEquals(InviteCheckOutcome.Limited(DesignTime.now.plusSeconds(600)), repository.checkInvite("ZZZZZZ"))

            val banned = MockApiClient(clock = DesignTime.fixed())
            banned.simulateRemoval(MockData.ID.FAMILY)
            assertEquals(InviteCheckOutcome.Banned, FamilyRepository(banned, store).checkInvite(MockData.Code.KONGINE))
        }

    @Test
    fun `확인이 5xx와 오프라인이면 AppError다 (#20 AC-26)`() =
        runTest {
            expectAppError(AppError.Server) {
                FamilyRepository(MockApiClient(clock = DesignTime.fixed(), failure = ApiError.Server), store).checkInvite("KG4A2P")
            }
            expectAppError(AppError.Offline) {
                FamilyRepository(MockApiClient(clock = DesignTime.fixed(), failure = IOException()), store).checkInvite("KG4A2P")
            }
        }

    @Test
    fun `참여하면 지금 가족으로 저장한다 (#20 AC-28, AC-37)`() =
        runTest {
            val check = InviteCheck(MockData.ID.PARENTS, "본가", joined = false)

            val outcome = repository.join(check, MockData.Code.PARENTS)

            assertEquals(MockData.ID.PARENTS, (outcome as JoinOutcome.Joined).family.id)
            assertEquals(MockData.ID.PARENTS, store.load())
        }

    @Test
    fun `참여의 거절은 결과다 (#20 AC-30)`() =
        runTest {
            val check = InviteCheck(MockData.ID.PARENTS, "본가", joined = false)

            assertEquals(JoinOutcome.InvalidCode, repository.join(check, "ZZZZZZ"))
            assertNull(store.load())
        }

    @Test
    fun `안내를 읽고 확인한다, 이미 확인한 안내(404)는 성공이다 (#20 AC-31, AC-32)`() =
        runTest {
            api.simulateRemoval(MockData.ID.FAMILY)
            val notice = RemovalNotice(MockData.ID.FAMILY, "콩이네")

            assertEquals(listOf(notice), repository.removalNotices())
            repository.confirmRemoval(notice)
            repository.confirmRemoval(notice)
            assertEquals(emptyList<RemovalNotice>(), repository.removalNotices())
        }

    @Test
    fun `고르면 저장한다 (#20 AC-34)`() =
        runTest {
            val studio = repository.families().first { it.id == MockData.ID.STUDIO }

            repository.select(studio)

            assertEquals(MockData.ID.STUDIO, store.load())
        }

    @Test
    fun `반려동물을 등록한다, 같은 이름은 결과다 (#20 AC-14, AC-15)`() =
        runTest {
            val pets = PetRepository(api)

            assertTrue(pets.register(MockData.ID.FAMILY, PetSpecies.DOG, " 두부 ", "dog1") is PetRegisterOutcome.Registered)
            assertEquals(PetRegisterOutcome.DuplicateName, pets.register(MockData.ID.FAMILY, PetSpecies.DOG, "두부", "dog2"))
        }

    @Test
    fun `반려동물 등록의 5xx는 AppError다 (#20 AC-16)`() =
        runTest {
            val pets = PetRepository(MockApiClient(clock = DesignTime.fixed(), failure = ApiError.Server))

            expectAppError(AppError.Server) { pets.register(MockData.ID.FAMILY, PetSpecies.DOG, "두부", "dog1") }
        }

    @Test
    fun `차단은 Forbidden으로 바뀐다`() {
        assertEquals(AppError.Forbidden, AppError.from(ApiError.FamilyBanned))
        assertEquals(AppError.Server, AppError.from(ApiError.PetNameDuplicated))
    }
}
