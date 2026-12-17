package app.yakmeogeotgae.feature.family

import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.pet.PetRepository
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.feature.medication.MedicationText
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.FamilyTabNavRequest
import app.yakmeogeotgae.flow.PetExitNotice
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** G3 뷰모델(#64 AC-1~AC-16, #66 AC-19). iOS `PetProfileViewModelTests`와 같다. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PetProfileViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val family = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
    private val flow = AppFlow()

    private class MovingClock(
        var now: Instant,
    ) : Clock() {
        override fun instant(): Instant = now

        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this
    }

    private val clock = MovingClock(MockData.designTime)
    private val mock = MockApiClient(clock)

    /** 보내기, 삭제, 저장, 읽기의 실패를 정하고 요청을 적는다 */
    private class FailingApi(
        val mock: MockApiClient,
    ) : ApiClient by mock {
        var writeError: Exception? = null
        var loadError: Exception? = null
        var gate: CompletableDeferred<Unit>? = null
        val updates = mutableListOf<List<Any>>()
        var stars = 0
        var deletes = 0
        var petLoads = 0

        override suspend fun pets(familyId: String): List<Pet> {
            petLoads++
            loadError?.let { throw it }
            return mock.pets(familyId)
        }

        override suspend fun updatePet(
            familyId: String,
            petId: String,
            species: PetSpecies,
            name: String,
            icon: String,
        ): Pet {
            updates += listOf(species, name, icon)
            gate?.await()
            writeError?.let { throw it }
            return mock.updatePet(familyId, petId, species, name, icon)
        }

        override suspend fun starPet(
            familyId: String,
            petId: String,
        ) {
            stars++
            gate?.await()
            writeError?.let { throw it }
            mock.starPet(familyId, petId)
        }

        override suspend fun deletePet(
            familyId: String,
            petId: String,
        ) {
            deletes++
            writeError?.let { throw it }
            mock.deletePet(familyId, petId)
        }
    }

    private val api = FailingApi(mock)

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(
        petId: String = MockData.ID.KONGI,
        readOnly: Boolean = false,
    ): PetProfileViewModel {
        val viewModel = newViewModel(petId, readOnly)
        viewModel.onAction(PetProfileAction.Load)
        advanceUntilIdle()
        return viewModel
    }

    private fun newViewModel(
        petId: String,
        readOnly: Boolean = false,
    ): PetProfileViewModel =
        PetProfileViewModel(
            family,
            petId,
            readOnly,
            PetRepository(api),
            clock,
            MedicationText(ApplicationProvider.getApplicationContext()),
            flow,
            FamilyRequestGate(CoroutineScope(dispatcher)),
        )

    private suspend fun exit(): FamilyTabNavRequest.PetProfileClosed? =
        withTimeoutOrNull(1) { flow.familyTabNavRequests.first() as FamilyTabNavRequest.PetProfileClosed }

    private suspend fun newPet(): String = mock.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "두부", "dog2").id

    @Test
    fun `처음 불러오면 지금 값이 채워지고 저장이 꺼져 있다 (#64 AC-1·AC-2)`() =
        runTest(dispatcher) {
            val state = viewModel().state.value

            assertEquals("콩이", state.title)
            assertEquals("콩이", state.name.text)
            assertEquals("dog1", state.selectedIcon)
            assertEquals(PetSpecies.DOG, state.species)
            assertFalse(state.canSave)
            assertTrue(state.showsLeaderSection)
            assertFalse(state.canDelete)
        }

    @Test
    fun `종류를 바꾸면 아이콘이 풀려 저장이 꺼지고 고르면 켜진다 (#64 AC-2)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(PetProfileAction.SelectSpecies(PetSpecies.CAT))
            assertNull(viewModel.state.value.selectedIcon)
            assertFalse(viewModel.state.value.canSave)

            viewModel.onAction(PetProfileAction.SelectIcon("cat2"))
            assertTrue(viewModel.state.value.canSave)
        }

    @Test
    fun `먹는 약이 셋 이상이면 외 n개로 접고 누르면 펼친다 (#64 AC-5·AC-6)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            val folded = viewModel.state.value.medications.items

            assertEquals(2, folded.size)
            assertEquals("매일 오전 8:00 0.5정 · 오후 8:00 0.5정", (folded[0] as PetMedicationRow.Medicine).schedule)
            assertTrue(folded[1] is PetMedicationRow.More)

            viewModel.onAction(PetProfileAction.ExpandMedications)

            assertTrue(viewModel.state.value.medications.items.size > 2)
            assertTrue(
                viewModel.state.value.medications.items
                    .all { it is PetMedicationRow.Medicine },
            )
        }

    private suspend fun prescribe(
        petId: String,
        name: String,
        endDate: LocalDate? = null,
    ) {
        val today = FamilyCalendar.date(clock.now)
        val medication = mock.createMedication(MockData.ID.FAMILY, name, DoseUnit.TABLET, null)
        mock.createPrescription(
            petId,
            medication.id,
            PrescriptionDraft(RepeatRule.Daily, listOf(DoseTime(LocalTime.of(23, 0), 1.0)), today, endDate),
        )
    }

    @Test
    fun `처방이 둘이면 둘 다 보이고 셋부터 둘째 줄이 외 n개다 (#64 AC-5)`() =
        runTest(dispatcher) {
            val petId = newPet()
            prescribe(petId, "약1")
            prescribe(petId, "약2")
            assertEquals(
                listOf("약1", "약2"),
                viewModel(petId)
                    .state.value.medications.items
                    .map { (it as PetMedicationRow.Medicine).title },
            )

            prescribe(petId, "약3")
            assertEquals(
                PetMedicationRow.More("약2", 1),
                viewModel(petId)
                    .state.value.medications.items[1],
            )

            prescribe(petId, "약4")
            assertEquals(
                PetMedicationRow.More("약2", 2),
                viewModel(petId)
                    .state.value.medications.items[1],
            )
        }

    @Test
    fun `연 채로 자정이 지나면 오늘 끝난 처방이 먹는 약에서 빠진다`() =
        runTest(dispatcher) {
            val petId = newPet()
            prescribe(petId, "감기약", endDate = FamilyCalendar.date(clock.now))
            val viewModel = newViewModel(petId)
            viewModel.onAction(PetProfileAction.Load)
            runCurrent()
            assertTrue(viewModel.state.value.showsMedications)

            clock.now = clock.now.plusSeconds(86_400)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showsMedications)
        }

    @Test
    fun `연 채로 자정이 두 번 지나면 둘째 날 끝난 처방도 빠진다 (#137)`() =
        runTest(dispatcher) {
            val petId = newPet()
            prescribe(petId, "감기약", endDate = FamilyCalendar.date(clock.now).plusDays(1))
            val viewModel = newViewModel(petId)
            viewModel.onAction(PetProfileAction.Load)
            runCurrent()

            val midnight = FamilyCalendar.instant(FamilyCalendar.date(clock.now).plusDays(1), LocalTime.MIDNIGHT)
            val untilMidnight = Duration.between(clock.now, midnight).toMillis()
            clock.now = clock.now.plusSeconds(86_400)
            advanceTimeBy(untilMidnight)
            runCurrent()
            assertTrue(viewModel.state.value.showsMedications)

            clock.now = clock.now.plusSeconds(86_400)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showsMedications)
        }

    @Test
    fun `자정에 다시 읽기가 실패해도 다음 자정에 다시 읽는다 (#140)`() =
        runTest(dispatcher) {
            val petId = newPet()
            prescribe(petId, "감기약", endDate = FamilyCalendar.date(clock.now))
            val viewModel = newViewModel(petId)
            viewModel.onAction(PetProfileAction.Load)
            runCurrent()
            val midnight = FamilyCalendar.instant(FamilyCalendar.date(clock.now).plusDays(1), LocalTime.MIDNIGHT)
            val untilMidnight = Duration.between(clock.now, midnight).toMillis()

            api.loadError = ApiError.Server
            clock.now = clock.now.plusSeconds(86_400)
            advanceTimeBy(untilMidnight)
            runCurrent()
            assertTrue(viewModel.state.value.showsMedications)

            api.loadError = null
            clock.now = clock.now.plusSeconds(86_400)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showsMedications)
        }

    @Test
    fun `자정 전에 일찍 깨면 다시 기다리지 않는다 (#137)`() =
        runTest(dispatcher) {
            val petId = newPet()
            prescribe(petId, "감기약", endDate = FamilyCalendar.date(clock.now))
            val viewModel = newViewModel(petId)
            viewModel.onAction(PetProfileAction.Load)
            runCurrent()
            val midnight = FamilyCalendar.instant(FamilyCalendar.date(clock.now).plusDays(1), LocalTime.MIDNIGHT)
            val untilMidnight = Duration.between(clock.now, midnight).toMillis()
            val loaded = api.petLoads

            // 시계는 그대로다
            advanceTimeBy(untilMidnight)
            runCurrent()
            advanceTimeBy(untilMidnight)
            runCurrent()

            assertEquals(loaded + 1, api.petLoads)
        }

    @Test
    fun `이름이 규칙 밖이면 저장이 꺼진다 (#64 AC-2)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            listOf("", "콩이!", "가".repeat(31)).forEach {
                viewModel.onAction(PetProfileAction.ChangeName(it))
                assertFalse(viewModel.state.value.canSave)
            }
            viewModel.onAction(PetProfileAction.ChangeName("가".repeat(30)))
            assertTrue(viewModel.state.value.canSave)
        }

    @Test
    fun `삭제가 실패하면 토스트이고 다시 시도하면 다시 삭제한다 (#64 AC-15)`() =
        runTest(dispatcher) {
            val petId = newPet()
            val viewModel = viewModel(petId)

            api.writeError = IOException()
            viewModel.onAction(PetProfileAction.ConfirmDelete)
            advanceUntilIdle()
            assertEquals(
                PetToast.Kind.OFFLINE,
                viewModel.state.value.toast
                    ?.kind,
            )

            api.writeError = ApiError.Forbidden
            viewModel.onAction(PetProfileAction.RetryLastAction)
            advanceUntilIdle()
            assertEquals(
                PetToast.Kind.FORBIDDEN,
                viewModel.state.value.toast
                    ?.kind,
            )
            assertEquals(2, api.deletes)

            api.writeError = ApiError.NotFound
            viewModel.onAction(PetProfileAction.ConfirmDelete)
            advanceUntilIdle()
            assertEquals(PetExitNotice.Gone, exit()?.notice)
        }

    @Test
    fun `화면이 사라진 뒤에 끝난 저장은 닫지 않는다 (#66 AC-19)`() =
        runTest(dispatcher) {
            val store = ViewModelStore()
            val viewModel = viewModel()
            store.put("pet", viewModel)
            api.gate = CompletableDeferred()
            viewModel.onAction(PetProfileAction.ChangeName("콩콩"))
            viewModel.onAction(PetProfileAction.Save)
            runCurrent()

            store.clear()
            api.gate?.complete(Unit)
            advanceUntilIdle()

            assertEquals(false, exit()?.pop)
        }

    @Test
    fun `저장에 성공하면 화면을 닫는다 (#64 AC-3)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(PetProfileAction.ChangeName("콩콩"))

            viewModel.onAction(PetProfileAction.Save)
            advanceUntilIdle()

            assertEquals(FamilyTabNavRequest.PetProfileClosed(MockData.ID.KONGI, pop = true, notice = null), exit())
        }

    @Test
    fun `같은 이름이면 칸 아래 오류이고 별이 된 아이의 이름이면 다른 문구다 (#64 AC-4)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(PetProfileAction.ChangeName("보리"))
            viewModel.onAction(PetProfileAction.Save)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.isDuplicate)
            assertFalse(viewModel.state.value.isStarredDuplicate)
            assertFalse(viewModel.state.value.canSave)

            viewModel.onAction(PetProfileAction.ChangeName("초코"))
            viewModel.onAction(PetProfileAction.Save)
            advanceUntilIdle()
            assertTrue(viewModel.state.value.isStarredDuplicate)
        }

    @Test
    fun `저장이 오프라인으로 실패하면 다이얼로그이고 다시 시도는 같은 값을 보낸다 (#64 AC-3)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(PetProfileAction.ChangeName("콩콩"))
            api.writeError = IOException()

            viewModel.onAction(PetProfileAction.Save)
            advanceUntilIdle()
            assertEquals(PetProfileDialog.SAVE_FAILURE, viewModel.state.value.dialog)

            viewModel.onAction(PetProfileAction.ChangeName("다른이름"))
            viewModel.onAction(PetProfileAction.RetrySave)
            advanceUntilIdle()

            assertEquals(2, api.updates.size)
            assertEquals(api.updates[0], api.updates[1])
        }

    @Test
    fun `저장이 403이면 가족장 토스트이고 404면 안내와 함께 닫는다 (#64 AC-15)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.onAction(PetProfileAction.ChangeName("콩콩"))

            api.writeError = ApiError.Forbidden
            viewModel.onAction(PetProfileAction.Save)
            advanceUntilIdle()
            assertEquals(
                PetToast.Kind.FORBIDDEN,
                viewModel.state.value.toast
                    ?.kind,
            )

            api.writeError = ApiError.NotFound
            viewModel.onAction(PetProfileAction.Save)
            advanceUntilIdle()
            assertEquals(PetExitNotice.Gone, exit()?.notice)
        }

    @Test
    fun `구성원에게는 가족장 절이 없다 (#64 AC-7)`() =
        runTest(dispatcher) {
            val member = MockApiClient(clock, currentMemberId = MockData.ID.MOM)
            val viewModel =
                PetProfileViewModel(
                    family,
                    MockData.ID.KONGI,
                    false,
                    PetRepository(member),
                    clock,
                    MedicationText(ApplicationProvider.getApplicationContext()),
                    flow,
                    FamilyRequestGate(CoroutineScope(dispatcher)),
                )
            viewModel.onAction(PetProfileAction.Load)
            advanceUntilIdle()

            assertFalse(viewModel.state.value.showsLeaderSection)
            viewModel.onAction(PetProfileAction.DeleteTapped)
            assertNull(viewModel.state.value.dialog)
        }

    @Test
    fun `기록이 있는 반려동물의 삭제는 삭제할 수 없어요 다이얼로그다 (#64 AC-8)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(PetProfileAction.DeleteTapped)

            assertEquals(PetProfileDialog.CANNOT_DELETE, viewModel.state.value.dialog)
        }

    @Test
    fun `기록이 없는 반려동물은 삭제하고 닫는다 (#64 AC-9)`() =
        runTest(dispatcher) {
            val petId = newPet()
            val viewModel = viewModel(petId)

            viewModel.onAction(PetProfileAction.DeleteTapped)
            assertEquals(PetProfileDialog.CONFIRM_DELETE, viewModel.state.value.dialog)
            viewModel.onAction(PetProfileAction.ConfirmDelete)
            advanceUntilIdle()

            assertEquals(FamilyTabNavRequest.PetProfileClosed(petId, pop = true, notice = null), exit())
        }

    @Test
    fun `삭제를 서버가 기록이 있다고 거절하면 삭제할 수 없어요를 보인다 (#64 AC-9)`() =
        runTest(dispatcher) {
            val viewModel = viewModel(newPet())
            api.writeError = ApiError.PetHasRecords

            viewModel.onAction(PetProfileAction.DeleteTapped)
            viewModel.onAction(PetProfileAction.ConfirmDelete)
            advanceUntilIdle()

            assertEquals(PetProfileDialog.CANNOT_DELETE, viewModel.state.value.dialog)
            assertNull(exit())
        }

    @Test
    fun `별로 보내면 토스트 안내와 함께 닫는다 (#64 AC-10)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(PetProfileAction.StarTapped)
            viewModel.onAction(PetProfileAction.ConfirmStar)
            advanceUntilIdle()

            assertEquals(PetExitNotice.Starred("콩이를", PetSpecies.DOG), exit()?.notice)
        }

    @Test
    fun `보내기가 실패하면 토스트이고 다시 시도하면 다시 보낸다 (#64 AC-15)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            api.writeError = IOException()

            viewModel.onAction(PetProfileAction.ConfirmStar)
            advanceUntilIdle()
            assertEquals(
                PetToast.Kind.OFFLINE,
                viewModel.state.value.toast
                    ?.kind,
            )
            assertNull(exit())

            api.writeError = null
            viewModel.onAction(PetProfileAction.RetryLastAction)
            advanceUntilIdle()
            assertEquals(2, api.stars)
            assertNotNull(exit())
        }

    @Test
    fun `보내기가 403이면 가족장 토스트이고 404면 안내와 함께 닫는다 (#64 AC-15)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            api.writeError = ApiError.Forbidden
            viewModel.onAction(PetProfileAction.ConfirmStar)
            advanceUntilIdle()
            assertEquals(
                PetToast.Kind.FORBIDDEN,
                viewModel.state.value.toast
                    ?.kind,
            )

            api.writeError = ApiError.NotFound
            viewModel.onAction(PetProfileAction.ConfirmStar)
            advanceUntilIdle()
            assertEquals(PetExitNotice.Gone, exit()?.notice)
        }

    @Test
    fun `보내기가 401, 409, 429면 토스트 없이 다시 불러온다 (#64 AC-15)`() =
        runTest(dispatcher) {
            val errors = listOf(ApiError.Unauthorized, ApiError.Conflict(ApiConflict.Stale), ApiError.NudgeCooldown(emptyList()))
            errors.forEachIndexed { index, error ->
                val viewModel = viewModel()
                val name = "콩이$index"
                mock.updatePet(MockData.ID.FAMILY, MockData.ID.KONGI, PetSpecies.DOG, name, "dog1")
                api.writeError = error

                viewModel.onAction(PetProfileAction.ConfirmStar)
                advanceUntilIdle()

                assertEquals(name, viewModel.state.value.title)
                assertNull(viewModel.state.value.toast)
            }
        }

    @Test
    fun `요청 중에 다시 눌러도 요청은 하나다 (#64 AC-15)`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            api.gate = CompletableDeferred()

            viewModel.onAction(PetProfileAction.ConfirmStar)
            runCurrent()
            viewModel.onAction(PetProfileAction.ConfirmStar)
            runCurrent()

            assertEquals(1, api.stars)
            api.gate?.complete(Unit)
            advanceUntilIdle()
        }

    @Test
    fun `불러오지 못하면 전체 화면 오류이고 없는 반려동물이면 닫는다 (#64 AC-16)`() =
        runTest(dispatcher) {
            api.loadError = IOException()
            assertEquals(LoadState.FAILED, viewModel().state.value.loadState)

            api.loadError = null
            viewModel("pet-none")
            assertEquals(PetExitNotice.Gone, exit()?.notice)
        }

    @Test
    fun `별이 된 아이의 프로필은 읽기만 한다 (#64 AC-14)`() =
        runTest(dispatcher) {
            val viewModel = viewModel(MockData.ID.CHOCO, readOnly = true)

            viewModel.onAction(PetProfileAction.ChangeName("다른이름"))
            viewModel.onAction(PetProfileAction.SelectIcon("dog1"))

            assertEquals("초코", viewModel.state.value.name.text)
            assertEquals("dog3", viewModel.state.value.selectedIcon)
            assertFalse(viewModel.state.value.showsLeaderSection)
            assertFalse(viewModel.state.value.canSave)
        }
}
