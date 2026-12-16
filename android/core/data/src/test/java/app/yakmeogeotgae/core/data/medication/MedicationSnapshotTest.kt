package app.yakmeogeotgae.core.data.medication

import app.yakmeogeotgae.core.domain.medication.MedicationNameError
import app.yakmeogeotgae.core.domain.medication.MedicationRules
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class MedicationSnapshotTest {
    private val today = LocalDate.of(2026, 12, 4)

    private fun prescription(endDate: LocalDate?) =
        Prescription("rx", "pet", "med", RepeatRule.Daily, emptyList(), today.minusDays(3), endDate, endedAt = null)

    private fun snapshot(starredAt: Instant? = null) =
        MedicationSnapshot(
            medications = emptyList(),
            prescriptions = emptyList(),
            pets = listOf(Pet("pet", "family", PetSpecies.DOG, "콩이", "dog1", starredAt)),
            isLeader = true,
        )

    @Test
    fun `끝나는 날이 어제면 끝났고 오늘과 내일은 먹이는 중이다 (RX-13)`() {
        val actual = (-1L..1L).map { snapshot().isActive(prescription(today.plusDays(it)), today) }
        assertEquals(listOf(false, true, true), actual)
    }

    @Test
    fun `별이 된 반려동물의 처방은 먹이는 중이 아니다 (PET-6)`() {
        assertEquals(false, snapshot(starredAt = Instant.EPOCH).isActive(prescription(null), today))
    }

    @Test
    fun `이름의 규칙 (RX-16)`() {
        assertEquals(MedicationNameError.EMPTY, MedicationRules.validateName("  "))
        assertEquals(MedicationNameError.CONTROL_CHARACTER, MedicationRules.validateName("심장\n약"))
        assertEquals(listOf(null, null, MedicationNameError.TOO_LONG), (29..31).map { MedicationRules.validateName("가".repeat(it)) })
        assertEquals(listOf(true, true, false), (199..201).map { MedicationRules.isValidMemo("가".repeat(it)) })
        assertEquals(true, MedicationRules.isSameName(" Heart  Pill ", "heart pill"))
    }
}
