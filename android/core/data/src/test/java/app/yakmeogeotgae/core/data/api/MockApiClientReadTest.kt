package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.RepeatRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class MockApiClientReadTest {
    private val api = MockApiClient(clock = DesignTime.fixed())

    @Test
    fun `지금 회원은 기본으로 가족장 태풍이다 (#16 AC-11)`() =
        runTest {
            assertEquals("태풍", api.me().nickname)
        }

    @Test
    fun `가족 콩이네의 가족장은 태풍이고 구성원은 태풍, 누나, 엄마, 아빠다 (#16 AC-11)`() =
        runTest {
            val families = api.families()

            // 태풍은 자취방(#20)에도 속한다. 첫 가족이 콩이네다
            assertEquals(listOf(MockData.ID.FAMILY, MockData.ID.STUDIO), families.map { it.id })
            val family = families.first()
            assertEquals("콩이네", family.name)
            assertEquals(listOf("태풍", "누나", "엄마", "아빠"), family.members.map { it.nickname })
            assertEquals("태풍", family.members.first { it.id == family.leaderId }.nickname)
            assertEquals(listOf("cloud", "sun", "flower", "leaf"), family.members.map { it.icon })
        }

    @Test
    fun `반려동물은 콩이(강아지), 보리(고양이), 별이 된 초코다 (#16 AC-11)`() =
        runTest {
            val pets = api.pets(ID.FAMILY)

            assertEquals(listOf("콩이", "보리", "초코"), pets.map { it.name })
            assertEquals(listOf(PetSpecies.DOG, PetSpecies.CAT, PetSpecies.DOG), pets.map { it.species })
            assertEquals(listOf(false, false, true), pets.map { it.starredAt != null })
            assertEquals(listOf("dog1", "cat1", "dog2"), pets.map { it.icon })
        }

    @Test
    fun `약은 6개이고 아포퀠 5_4mg에만 처방이 없다 (#16 AC-11, D1-MedList)`() =
        runTest {
            val medications = api.medications(ID.FAMILY)
            val prescriptions = api.prescriptions(ID.FAMILY)

            assertEquals(listOf("심장약", "관절 영양제", "신장 영양제", "눈약", "귀약", "아포퀠 5.4mg"), medications.map { it.name })
            assertEquals(
                listOf(DoseUnit.TABLET, DoseUnit.PIECE, DoseUnit.ML, DoseUnit.DROP, DoseUnit.DROP, DoseUnit.TABLET),
                medications.map { it.unit },
            )
            val prescribed = prescriptions.map { it.medicationId }.toSet()
            assertEquals(listOf("아포퀠 5.4mg"), medications.filter { it.id !in prescribed }.map { it.name })
        }

    @Test
    fun `처방 5개의 약, 반려동물, 반복, 시각과 양이 D1-MedList와 같다 (#16 AC-11, D1-MedList)`() =
        runTest {
            val prescriptions = api.prescriptions(ID.FAMILY)

            fun time(
                hour: Int,
                amount: Double,
            ) = DoseTime(LocalTime.of(hour, 0), amount)

            assertEquals(
                listOf(
                    listOf(ID.HEART, ID.KONGI, RepeatRule.Daily, listOf(time(8, 0.5), time(20, 0.5)), null),
                    listOf(ID.JOINT, ID.KONGI, RepeatRule.Daily, listOf(time(13, 1.0)), null),
                    listOf(ID.KIDNEY, ID.KONGI, RepeatRule.Daily, listOf(time(22, 2.0)), null),
                    listOf(ID.EYE_DROP, ID.BORI, RepeatRule.Daily, listOf(time(8, 1.0)), null),
                    listOf(ID.EAR_DROP, ID.BORI, RepeatRule.EveryNDays(2), listOf(time(19, 3.0)), LocalDate.of(2026, 12, 10)),
                ),
                prescriptions.map { listOf(it.medicationId, it.petId, it.repeat, it.times, it.endDate) },
            )
            assertTrue(prescriptions.all { it.endedAt == null })
        }

    @Test
    fun `시안의 시각에 오늘 복용 6개 중 3개는 먹임, 귀약은 놓침, 나머지는 아직이다 (#16 AC-12, App-2-Home, DOSE-5)`() =
        runTest {
            val doses = api.doses(ID.FAMILY, DesignTime.day)

            assertEquals(
                listOf(8, 8, 13, 19, 20, 22).map { DesignTime.at(it, 0) },
                doses.map { it.scheduledAt },
            )
            assertEquals(listOf(ID.HEART, ID.EYE_DROP, ID.JOINT, ID.EAR_DROP, ID.HEART, ID.KIDNEY), doses.map { it.medicationId })
            assertEquals(
                listOf(DoseStatus.GIVEN, DoseStatus.GIVEN, DoseStatus.GIVEN, DoseStatus.MISSED, DoseStatus.PENDING, DoseStatus.PENDING),
                doses.map { it.status },
            )
            assertEquals(listOf(0.5, 1.0, 1.0, 3.0, 0.5, 2.0), doses.map { it.amount })
            assertEquals(ID.MOM, doses[0].recordedBy)
            assertEquals(DesignTime.at(8, 3), doses[0].recordedAt)
            assertEquals(ID.MOM, doses[1].recordedBy)
            assertEquals(DesignTime.at(8, 4), doses[1].recordedAt)
            assertEquals(ID.SISTER, doses[2].recordedBy)
            assertEquals(DesignTime.at(13, 10), doses[2].recordedAt)
        }

    @Test
    fun `내일은 매일 처방의 복용만 있다 (#23 AC-1)`() =
        runTest {
            assertEquals(5, api.doses(ID.FAMILY, DesignTime.day.plusDays(1)).size)
        }

    @Test
    fun `초대 코드는 K7Q2MX이고 18시간 뒤에 만료된다 (#16 AC-11, FAM-5)`() =
        runTest {
            assertEquals(Invite("K7Q2MX", DesignTime.now.plusSeconds(18 * 3600)), api.invite(ID.FAMILY))
        }

    @Test
    fun `없는 가족을 읽으면 404다 (#16 AC-24)`() =
        runTest {
            expectError(ApiError.NotFound) { api.pets("family-none") }
            expectError(ApiError.NotFound) { api.medications("family-none") }
            expectError(ApiError.NotFound) { api.prescriptions("family-none") }
            expectError(ApiError.NotFound) { api.doses("family-none", DesignTime.day) }
            expectError(ApiError.NotFound) { api.invite("family-none") }
        }

    @Test
    fun `없는 복용과 약을 부르면 404다 (#16 AC-24)`() =
        runTest {
            expectError(ApiError.NotFound) { api.give("dose-none", givenAt = null) }
            expectError(ApiError.NotFound) { api.skip("dose-none", reason = null) }
            expectError(ApiError.NotFound) { api.cancelRecord("dose-none") }
            expectError(ApiError.NotFound) { api.nudge("dose-none", listOf(ID.DAD), "약 주세요") }
            expectError(ApiError.NotFound) { api.deleteMedication("med-none") }
        }
}
