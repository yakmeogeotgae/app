package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.data.push.NoPushTokens
import app.yakmeogeotgae.core.domain.push.PushPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PushViewModelTest {
    private val api = MockApiClient()
    private val inbox = PushInbox()
    private val flow = AppFlow()
    private val lastFamily = InMemoryLastFamilyStore(MockData.ID.FAMILY)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() =
        PushViewModel(
            inbox,
            flow,
            AuthRepository(api, InMemoryTokenStore()),
            FamilyRepository(api, lastFamily),
            NoPushTokens,
        )

    private suspend fun enterKongine() = flow.enterFamily(api.families().first { it.id == MockData.ID.FAMILY })

    @Test
    fun `다른 가족의 푸시는 그 가족으로 바꾸고 마지막 가족도 바꾼다 (#43 AC-4, NOTI-7)`() =
        runTest {
            enterKongine()
            val payload = PushPayload(PushPayload.Kind.DOSE_GIVEN, MockData.ID.STUDIO)
            inbox.receive(payload)

            viewModel().open(MockData.ID.FAMILY) {}

            assertEquals(MockData.ID.STUDIO, flow.currentFamily.value?.id)
            assertEquals(MockData.ID.STUDIO, lastFamily.load())
            // 그 가족의 오늘 화면이 생기면 마저 연다
            assertEquals(payload, inbox.pending.value)
        }

    @Test
    fun `지금 가족의 푸시는 오늘 탭을 요청하고 오늘 화면에 넘긴다 (#43 AC-4)`() =
        runTest {
            enterKongine()
            val payload = PushPayload(PushPayload.Kind.NUDGE, MockData.ID.FAMILY)
            inbox.receive(payload)
            var opened: PushPayload? = null

            viewModel().open(MockData.ID.FAMILY) { opened = it }

            assertEquals(payload, opened)
            assertNull(inbox.pending.value)
            assertEquals(FamilyTabNavRequest.ShowToday, flow.familyTabNavRequests.first())
        }

    @Test
    fun `로그인이 만료됐으면 다른 가족의 푸시를 남긴다 (#43 AC-10)`() =
        runTest {
            enterKongine()
            val payload = PushPayload(PushPayload.Kind.NUDGE, MockData.ID.STUDIO)
            inbox.receive(payload)
            api.simulateFailure(ApiError.Unauthorized)

            viewModel().open(MockData.ID.FAMILY) {}

            assertEquals(payload, inbox.pending.value)
        }

    @Test
    fun `속하지 않은 가족의 푸시는 화면을 바꾸지 않는다 (#43 AC-9)`() =
        runTest {
            enterKongine()
            inbox.receive(PushPayload(PushPayload.Kind.NUDGE, "family-unknown"))

            viewModel().open(MockData.ID.FAMILY) {}

            assertEquals(MockData.ID.FAMILY, flow.currentFamily.value?.id)
            assertNull(inbox.pending.value)
        }

    @Test
    fun `가족을 읽지 못하면 화면을 바꾸지 않는다 (#43 AC-9)`() =
        runTest {
            enterKongine()
            inbox.receive(PushPayload(PushPayload.Kind.NUDGE, MockData.ID.STUDIO))
            api.simulateFailure(ApiError.Server)

            viewModel().open(MockData.ID.FAMILY) {}

            assertEquals(MockData.ID.FAMILY, flow.currentFamily.value?.id)
            assertNull(inbox.pending.value)
        }

    @Test
    fun `탭 화면에 들어가기 전에는 푸시를 남긴다 (#43 AC-10)`() {
        val payload = PushPayload(PushPayload.Kind.NUDGE, MockData.ID.FAMILY)
        inbox.receive(payload)

        viewModel().open(null) {}

        assertEquals(payload, inbox.pending.value)
    }
}
