package app.yakmeogeotgae.core.data.medication

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.medication.MedicationRules
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.isOngoing
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate

/** 약 탭이 읽는 한 가족의 약, 처방, 반려동물. iOS `MedicationSnapshot`과 같다. */
data class MedicationSnapshot(
    val medications: List<Medication>,
    val prescriptions: List<Prescription>,
    val pets: List<Pet>,
    /** 내가 가족장인지(RX-18) */
    val isLeader: Boolean,
    /** 오늘의 복용. 오늘 처리한 약인지 본다(RX-12) */
    val todayDoses: List<Dose> = emptyList(),
) {
    fun prescription(id: String): Prescription? = prescriptions.firstOrNull { it.id == id }

    /** 그 반려동물에게 같은 약의 진행 중인 처방(RX-17) */
    fun ongoingPrescription(
        petId: String,
        medicationId: String,
        today: LocalDate,
    ): Prescription? = prescriptions.firstOrNull { it.petId == petId && it.medicationId == medicationId && it.isOngoing(today) }

    /** 오늘 그 반려동물에게 같은 약을 먹였거나 건너뛴 기록. 먹임이 있으면 먹임이다(RX-12). */
    fun handledToday(
        petId: String,
        medicationId: String,
    ): DoseRecordKind? {
        val kinds =
            todayDoses
                .filter { it.petId == petId && it.medicationId == medicationId }
                .mapNotNull { it.activeRecord?.kind }
        return if (DoseRecordKind.GIVEN in kinds) DoseRecordKind.GIVEN else kinds.firstOrNull()
    }

    fun medication(id: String): Medication? = medications.firstOrNull { it.id == id }

    fun pet(id: String): Pet? = pets.firstOrNull { it.id == id }

    /** 처방한 적이 있는 약은 이름과 단위를 바꾸지 못하고 지우지 못한다(RX-19, RX-22). */
    fun isPrescribed(medicationId: String): Boolean = prescriptions.any { it.medicationId == medicationId }

    /** 먹이는 중인 처방. 종료하지 않았고, 끝나는 날이 지나지 않았고, 별이 되지 않은 반려동물의 것이다(RX-6, RX-13, PET-6). */
    fun isActive(
        prescription: Prescription,
        today: LocalDate,
    ): Boolean {
        val pet = pet(prescription.petId)
        return pet != null && pet.starredAt == null && prescription.isOngoing(today)
    }

    /** 저장한 약을 넣거나 바꾼 값. 다시 불러오기가 실패해도 화면에 남는다. */
    fun saving(medication: Medication): MedicationSnapshot =
        copy(
            medications =
                if (medications.any { it.id == medication.id }) {
                    medications.map { if (it.id == medication.id) medication else it }
                } else {
                    medications + medication
                },
        )

    fun removing(medicationId: String): MedicationSnapshot = copy(medications = medications.filterNot { it.id == medicationId })

    /** 약과 반려동물 이름을 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "MedicationSnapshot(medications=${medications.size})"
}

/** 약을 저장한 결과(RX-16). */
sealed interface MedicationSaveOutcome {
    data class Saved(
        val medication: Medication,
    ) : MedicationSaveOutcome {
        override fun toString(): String = "Saved(<redacted>)"
    }

    data object DuplicateName : MedicationSaveOutcome
}

/** 처방을 걸거나 다시 먹인 결과(RX-17). */
enum class PrescriptionSaveOutcome {
    SAVED,
    ALREADY_ACTIVE,
}

/** 약 목록의 읽기와 쓰기. 던지는 오류는 모두 [AppError]다. iOS `MedicationRepository`와 같다. */
class MedicationRepository(
    private val api: ApiClient,
) {
    suspend fun load(
        familyId: String,
        today: LocalDate,
    ): MedicationSnapshot =
        call {
            coroutineScope {
                val me = async { api.me() }
                val families = async { api.families() }
                val pets = async { api.pets(familyId) }
                val medications = async { api.medications(familyId) }
                val prescriptions = async { api.prescriptions(familyId) }
                val doses = async { api.doses(familyId, today) }
                val family = families.await().firstOrNull { it.id == familyId } ?: throw AppError.NotFound
                MedicationSnapshot(
                    medications = medications.await(),
                    prescriptions = prescriptions.await(),
                    pets = pets.await(),
                    isLeader = family.leaderId == me.await().id,
                    todayDoses = doses.await(),
                )
            }
        }

    suspend fun create(
        familyId: String,
        name: String,
        unit: DoseUnit,
        memo: String,
    ): MedicationSaveOutcome = save { api.createMedication(familyId, MedicationRules.normalize(name), unit, memo.ifEmpty { null }) }

    suspend fun update(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String,
    ): MedicationSaveOutcome = save { api.updateMedication(medicationId, MedicationRules.normalize(name), unit, memo.ifEmpty { null }) }

    suspend fun delete(medicationId: String) = call { api.deleteMedication(medicationId) }

    suspend fun prescribe(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft,
    ): PrescriptionSaveOutcome = savePrescription { api.createPrescription(petId, medicationId, draft) }

    suspend fun updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?,
    ) {
        call { api.updatePrescription(prescriptionId, draft, nextDoseDate) }
    }

    suspend fun endPrescription(prescriptionId: String) = call { api.endPrescription(prescriptionId) }

    suspend fun reactivatePrescription(
        prescriptionId: String,
        endDate: LocalDate?,
    ): PrescriptionSaveOutcome = savePrescription { api.reactivatePrescription(prescriptionId, endDate) }

    suspend fun deletePrescription(prescriptionId: String) = call { api.deletePrescription(prescriptionId) }

    private suspend fun savePrescription(block: suspend () -> Unit): PrescriptionSaveOutcome =
        try {
            block()
            PrescriptionSaveOutcome.SAVED
        } catch (e: ApiError.PrescriptionAlreadyActive) {
            PrescriptionSaveOutcome.ALREADY_ACTIVE
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    private suspend fun save(block: suspend () -> Medication): MedicationSaveOutcome =
        try {
            MedicationSaveOutcome.Saved(block())
        } catch (e: ApiError.MedicationNameDuplicated) {
            MedicationSaveOutcome.DuplicateName
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    private suspend fun <T> call(block: suspend () -> T): T =
        try {
            block()
        } catch (e: Exception) {
            throw AppError.from(e)
        }
}
