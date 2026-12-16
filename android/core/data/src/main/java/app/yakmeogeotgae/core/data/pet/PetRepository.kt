package app.yakmeogeotgae.core.data.pet

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.isOngoing
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate

/** 반려동물을 등록한 결과(PET-8). */
sealed interface PetRegisterOutcome {
    data class Registered(
        val pet: Pet,
    ) : PetRegisterOutcome

    /** 같은 가족에 같은 이름(영문 대소문자만 다른 이름 포함)이 있다(409) */
    data object DuplicateName : PetRegisterOutcome
}

/** G3의 `먹는 약` 한 줄: 진행 중인 처방과 그 약. */
data class PetMedication(
    val medication: Medication,
    val prescription: Prescription,
) {
    val id: String get() = prescription.id
}

/** G3-PetProfile 한 장. */
data class PetProfile(
    val pet: Pet,
    val isLeader: Boolean,
    val medications: List<PetMedication>,
    /** 먹임이나 건너뛰기 기록이 있는 처방이 없다(PET-9). 서버가 주지 않으면(null) 켜고 서버의 거절을 따른다 */
    val canDelete: Boolean,
    /** 별로 보낸 반려동물의 이름. 같은 이름 오류의 문구를 가른다(PET-8) */
    val starredNames: List<String>,
) {
    /** 반려동물 이름을 로그에 남기지 않는다. */
    override fun toString(): String = "PetProfile(<redacted>)"
}

/** G7-StarPets 한 장. */
data class StarredPets(
    val pets: List<Pet>,
    val isLeader: Boolean,
)

sealed interface PetUpdateOutcome {
    data class Saved(
        val pet: Pet,
    ) : PetUpdateOutcome

    /** 같은 가족에 같은 이름이 있다(409) */
    data object DuplicateName : PetUpdateOutcome
}

sealed interface PetDeleteOutcome {
    data object Deleted : PetDeleteOutcome

    /** 먹임이나 건너뛰기 기록이 있다(409, PET-9) */
    data object HasRecords : PetDeleteOutcome
}

/** 반려동물 등록, 프로필, 별로 보내기. 던지는 오류는 모두 [AppError]다. iOS `PetRepository`와 같다. */
class PetRepository(
    private val api: ApiClient,
) {
    suspend fun register(
        familyId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): PetRegisterOutcome =
        try {
            PetRegisterOutcome.Registered(api.registerPet(familyId, species, NicknameRules.normalize(name), icon))
        } catch (e: ApiError.PetNameDuplicated) {
            PetRegisterOutcome.DuplicateName
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    /** G3. 반려동물이 없으면 `NotFound`다 */
    suspend fun profile(
        familyId: String,
        petId: String,
        today: LocalDate,
    ): PetProfile =
        call {
            coroutineScope {
                val me = async { api.me() }
                val members = async { api.members(familyId) }
                val pets = async { api.pets(familyId) }
                val medications = async { api.medications(familyId) }
                val prescriptions = async { api.prescriptions(familyId) }
                val petList = pets.await()
                val pet = petList.firstOrNull { it.id == petId } ?: throw ApiError.NotFound
                val medicationById = medications.await().associateBy { it.id }
                val own = prescriptions.await().filter { it.petId == petId }
                val myId = me.await().id
                PetProfile(
                    pet = pet,
                    isLeader = members.await().any { it.id == myId && it.leader },
                    medications =
                        own.filter { it.isOngoing(today) }.mapNotNull { prescription ->
                            medicationById[prescription.medicationId]?.let { PetMedication(it, prescription) }
                        },
                    canDelete = own.none { it.hasRecords == true },
                    starredNames = petList.filter { it.starredAt != null && it.id != petId }.map { it.name },
                )
            }
        }

    /** G7. 별로 보낸 반려동물(PET-10) */
    suspend fun starred(familyId: String): StarredPets =
        call {
            coroutineScope {
                val me = async { api.me() }
                val members = async { api.members(familyId) }
                val pets = async { api.pets(familyId) }
                val myId = me.await().id
                StarredPets(
                    pets = pets.await().filter { it.starredAt != null },
                    isLeader = members.await().any { it.id == myId && it.leader },
                )
            }
        }

    suspend fun update(
        familyId: String,
        petId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): PetUpdateOutcome =
        try {
            PetUpdateOutcome.Saved(api.updatePet(familyId, petId, species, NicknameRules.normalize(name), icon))
        } catch (e: ApiError.PetNameDuplicated) {
            PetUpdateOutcome.DuplicateName
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    suspend fun delete(
        familyId: String,
        petId: String,
    ): PetDeleteOutcome =
        try {
            api.deletePet(familyId, petId)
            PetDeleteOutcome.Deleted
        } catch (e: ApiError.PetHasRecords) {
            PetDeleteOutcome.HasRecords
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    suspend fun star(
        familyId: String,
        petId: String,
    ) = call { api.starPet(familyId, petId) }

    suspend fun unstar(
        familyId: String,
        petId: String,
    ) = call { api.unstarPet(familyId, petId) }

    private suspend fun <T> call(body: suspend () -> T): T =
        try {
            body()
        } catch (e: Exception) {
            throw AppError.from(e)
        }
}
