package app.yakmeogeotgae.core.data.pet

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.isOngoing
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 반려동물 프로필, 별로 보내기, 삭제의 Repository와 목. iOS `PetProfileTests`와 같다. */
class PetProfileTest {
    private fun api(member: String = ID.TAEPUNG) = MockApiClient(clock = DesignTime.fixed(), currentMemberId = member)

    private suspend fun profile(
        petId: String,
        api: MockApiClient,
    ) = PetRepository(api).profile(ID.FAMILY, petId, DesignTime.day)

    @Test
    fun `프로필은 진행 중인 처방과 가족장 여부를 담고 기록이 있으면 삭제할 수 없다 (#64 AC-5·AC-7·AC-8)`() =
        runTest {
            val profile = profile(ID.KONGI, api())

            assertEquals("콩이", profile.pet.name)
            assertTrue(profile.isLeader)
            assertTrue(profile.medications.isNotEmpty())
            assertFalse(profile.canDelete)
            assertEquals(listOf("초코"), profile.starredNames)
        }

    @Test
    fun `구성원은 가족장이 아니다 (#64 AC-7)`() =
        runTest {
            assertFalse(profile(ID.KONGI, api(ID.MOM)).isLeader)
        }

    @Test
    fun `없는 반려동물의 프로필은 NotFound다`() =
        runTest {
            val error = runCatching { profile("pet-none", api()) }.exceptionOrNull()

            assertEquals(app.yakmeogeotgae.core.data.api.AppError.NotFound, error)
        }

    @Test
    fun `새로 등록한 반려동물은 삭제할 수 있고 삭제하면 목록에 없다 (#64 AC-9)`() =
        runTest {
            val api = api()
            val pet = api.registerPet(ID.FAMILY, PetSpecies.DOG, "두부", "dog2")
            assertTrue(profile(pet.id, api).canDelete)

            assertEquals(PetDeleteOutcome.Deleted, PetRepository(api).delete(ID.FAMILY, pet.id))

            assertFalse(api.pets(ID.FAMILY).any { it.id == pet.id })
        }

    @Test
    fun `기록이 있는 반려동물은 삭제를 거절한다 (#64 AC-9, PET-9)`() =
        runTest {
            assertEquals(PetDeleteOutcome.HasRecords, PetRepository(api()).delete(ID.FAMILY, ID.KONGI))
        }

    @Test
    fun `구성원은 삭제, 별로 보내기, 되돌리기가 403이다 (#64 AC-15, PET-5)`() =
        runTest {
            val api = api(ID.MOM)

            expectError(ApiError.Forbidden) { api.deletePet(ID.FAMILY, ID.KONGI) }
            expectError(ApiError.Forbidden) { api.starPet(ID.FAMILY, ID.KONGI) }
            expectError(ApiError.Forbidden) { api.unstarPet(ID.FAMILY, ID.CHOCO) }
        }

    @Test
    fun `구성원도 정보를 고치고 다른 반려동물의 이름이면 같은 이름이다 (#64 AC-3·AC-4, PET-5, PET-8)`() =
        runTest {
            val repository = PetRepository(api(ID.MOM))

            val saved = repository.update(ID.FAMILY, ID.KONGI, PetSpecies.CAT, " 콩콩 ", "cat2") as PetUpdateOutcome.Saved
            assertEquals("콩콩", saved.pet.name)
            assertEquals(PetSpecies.CAT, saved.pet.species)

            assertEquals(PetUpdateOutcome.DuplicateName, repository.update(ID.FAMILY, ID.KONGI, PetSpecies.CAT, "보리", "cat2"))
        }

    @Test
    fun `별로 보내면 진행 중인 처방이 끝나고 놓침이 아닌 기록 없는 복용이 없어진다 (#64 AC-11, PET-6)`() =
        runTest {
            val api = api()
            val before = api.doses(ID.FAMILY, DesignTime.day).filter { it.petId == ID.KONGI }
            assertTrue(before.any { it.activeRecord == null && it.status != DoseStatus.MISSED })

            api.starPet(ID.FAMILY, ID.KONGI)

            assertEquals(DesignTime.now, api.pets(ID.FAMILY).first { it.id == ID.KONGI }.starredAt)
            assertTrue(api.prescriptions(ID.FAMILY).filter { it.petId == ID.KONGI }.none { it.isOngoing(DesignTime.day) })
            assertEquals(
                before.filter { it.activeRecord != null || it.status == DoseStatus.MISSED },
                api.doses(ID.FAMILY, DesignTime.day).filter { it.petId == ID.KONGI },
            )
        }

    @Test
    fun `되돌리면 별에서 돌아오고 끝난 처방은 그대로다 (#64 AC-13, PET-7)`() =
        runTest {
            val api = api()
            api.starPet(ID.FAMILY, ID.BORI)

            api.unstarPet(ID.FAMILY, ID.BORI)

            assertNull(api.pets(ID.FAMILY).first { it.id == ID.BORI }.starredAt)
            assertTrue(api.prescriptions(ID.FAMILY).filter { it.petId == ID.BORI }.all { it.endedAt != null })
        }

    @Test
    fun `이미 별로 보낸 반려동물을 다시 보내거나 보내지 않은 반려동물을 되돌리면 404다 (109 AC-8)`() =
        runTest {
            expectError(ApiError.NotFound) { api().starPet(ID.FAMILY, ID.CHOCO) }
            expectError(ApiError.NotFound) { api().unstarPet(ID.FAMILY, ID.KONGI) }
        }

    @Test
    fun `별이 된 목록은 별로 보낸 반려동물과 가족장 여부다 (#64 AC-12)`() =
        runTest {
            val starred = PetRepository(api()).starred(ID.FAMILY)

            assertEquals(listOf("초코"), starred.pets.map { it.name })
            assertTrue(starred.isLeader)
        }
}
