package app.yakmeogeotgae.core.data.pet

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies

/** 반려동물을 등록한 결과(PET-8). */
sealed interface PetRegisterOutcome {
    data class Registered(
        val pet: Pet,
    ) : PetRegisterOutcome

    /** 같은 가족에 같은 이름(영문 대소문자만 다른 이름 포함)이 있다(409) */
    data object DuplicateName : PetRegisterOutcome
}

/** 반려동물 등록. 던지는 오류는 모두 [AppError]다. iOS `PetRepository`와 같다. */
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
}
