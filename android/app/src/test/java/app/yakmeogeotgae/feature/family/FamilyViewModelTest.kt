package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.LoadState
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.family.InviteRemaining
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.launch.LaunchDialog
import app.yakmeogeotgae.launch.LaunchOptions
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.launch.LaunchScreen
import app.yakmeogeotgae.platform.InviteSender
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** 클립보드와 공유의 가짜. 받은 값을 모은다. */
class RecordingInviteSender : InviteSender {
    val copied = mutableListOf<String>()
    val shared = mutableListOf<List<String>>()

    override fun copy(code: String) {
        copied += code
    }

    override fun share(
        inviterWithParticle: String,
        familyName: String,
        code: String,
    ) {
        shared += listOf(inviterWithParticle, familyName, code)
    }
}

/** App-5-Family 가족 탭. iOS `FamilyTabViewModelTests`와 같다. */
@OptIn(ExperimentalCoroutinesApi::class)
class FamilyViewModelTest {
    @Test
    fun `새 코드 확인 문구의 조사는 코드의 끝 소리를 따른다 (#68)`() {
        assertEquals("K7Q2MX는", FamilyDialog.NewCode("K7Q2MX").codeTopic)
        assertEquals("K7Q2XM은", FamilyDialog.NewCode("K7Q2XM").codeTopic)
        assertEquals("K7Q22G는", FamilyDialog.NewCode("K7Q22G").codeTopic)
        assertEquals("K7Q4ML은", FamilyDialog.NewCode("K7Q4ML").codeTopic)
    }

    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val clock = SchedulerClock(main.dispatcher.scheduler, MockData.designTime)
    private val flow = AppFlow()
    private val sender = RecordingInviteSender()
    private val kongine = Family(ID.FAMILY, "콩이네", ID.TAEPUNG, emptyList())

    private fun api(member: String = ID.TAEPUNG) = MockApiClient(clock = clock, currentMemberId = member)

    private fun viewModel(
        api: MockApiClient,
        launch: LaunchOptions = LaunchOptions(),
    ) = FamilyViewModel(
        family = kongine,
        repository = FamilyRepository(api, InMemoryLastFamilyStore()),
        flow = flow,
        clock = clock,
        sender = sender,
        requests = FamilyRequestGate(CoroutineScope(main.dispatcher)),
        launch = LaunchOptionsStore().apply { options = launch },
    )

    /** 불러오기까지 돌린다. 남은 시간의 기다림은 시간을 옮기지 않으면 끝나지 않는다. */
    private fun TestScope.loaded(viewModel: FamilyViewModel): FamilyViewModel {
        viewModel.onAction(FamilyAction.Load)
        runCurrent()
        return viewModel
    }

    private val FamilyViewModel.titles: List<String>
        get() =
            state.value.members.items
                .map { if (it.isMe) "${it.name} (나)" else it.name }

    // 불러오기와 줄

    @Test
    fun `가족장이 열면 구성원 4명의 줄에 나와 메뉴가 붙고 반려동물 줄에 종류와 약 수가 있다 (#35 AC-11·AC-12·AC-17·AC-20)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))
            val state = viewModel.state.value

            assertEquals(LoadState.LOADED, state.loadState)
            assertEquals(listOf("태풍 (나)", "누나", "엄마", "아빠"), viewModel.titles)
            assertEquals(listOf(false, true, true, true), state.members.items.map { it.showsMenu })
            assertEquals(listOf(PetSpecies.DOG to 3, PetSpecies.CAT to 2), state.pets.items.map { it.species to it.medicationCount })
            assertEquals(1, state.starredCount)
            assertEquals(1, state.bannedCount)
            assertTrue(state.isLeader)
        }

    @Test
    fun `가족장이 아니면 가족장 이름의 배너가 있고 메뉴가 없고 열리지 않는다 (#35 AC-10, FAM-9)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api(ID.MOM)))

            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )

            val state = viewModel.state.value
            assertEquals(InviteCardState.MemberNote("태풍이"), state.invite)
            assertEquals(listOf("태풍", "누나", "엄마 (나)", "아빠"), viewModel.titles)
            assertTrue(state.members.items.none { it.showsMenu })
            assertNull(state.menu)
            assertFalse(state.isLeader)
        }

    @Test
    fun `불러오지 못하면 전체 화면 오류이고, 다시 불러오면 보인다 (#35 AC-23)`() =
        runTest(main.dispatcher) {
            val api = api()
            api.simulateFailure(ApiError.Server)
            val viewModel = loaded(viewModel(api))
            assertEquals(LoadState.FAILED, viewModel.state.value.loadState)

            api.simulateFailure(null)
            loaded(viewModel)

            assertEquals(LoadState.LOADED, viewModel.state.value.loadState)
        }

    @Test
    fun `다시 불러오는 동안 보이던 내용을 그대로 둔다 (#35 AC-24)`() =
        runTest(main.dispatcher) {
            val api = api()
            val viewModel = loaded(viewModel(api))
            api.simulateFailure(ApiError.Server)

            loaded(viewModel)

            assertEquals(LoadState.LOADED, viewModel.state.value.loadState)
            assertEquals(4, viewModel.state.value.members.items.size)
        }

    @Test
    fun `늦게 온 옛 불러오기는 새 값을 덮지 않는다 (#140)`() =
        runTest(main.dispatcher) {
            val mock = api()
            val held = HeldMembersApi(mock)
            val viewModel =
                FamilyViewModel(
                    kongine,
                    FamilyRepository(held, InMemoryLastFamilyStore()),
                    flow,
                    clock,
                    sender,
                    FamilyRequestGate(CoroutineScope(main.dispatcher)),
                    LaunchOptionsStore(),
                )
            val gate = CompletableDeferred<Unit>()
            held.gate = gate
            viewModel.onAction(FamilyAction.Refresh)
            runCurrent()
            mock.removeMember(ID.FAMILY, ID.MOM)
            loaded(viewModel)
            assertEquals(3, viewModel.state.value.members.items.size)

            gate.complete(Unit)
            runCurrent()

            assertEquals(3, viewModel.state.value.members.items.size)
        }

    /** 다음 구성원 읽기 하나가 [gate]가 끝날 때까지 기다린다. 읽기는 기다리기 전에 한다 */
    private class HeldMembersApi(
        private val mock: MockApiClient,
    ) : ApiClient by mock {
        var gate: CompletableDeferred<Unit>? = null

        override suspend fun members(familyId: String): List<FamilyMember> {
            val held = gate
            gate = null
            val members = mock.members(familyId)
            held?.await()
            return members
        }
    }

    // 초대 코드

    @Test
    fun `코드가 18시간 남으면 시와 분이고, 1시간 아래가 되면 분만 warn이며, 만료되면 만료 문구의 만들기 카드다 (#35 AC-2·AC-3·AC-4)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))
            assertEquals(InviteCardState.Code("K7Q2MX", InviteRemaining.HoursAndMinutes(18, 0)), viewModel.state.value.invite)

            advanceTimeBy((18 * 3600L - 3540) * 1_000)
            runCurrent()
            val urgent = viewModel.state.value.invite
            assertEquals(InviteCardState.Code("K7Q2MX", InviteRemaining.Minutes(59)), urgent)
            assertTrue((urgent as InviteCardState.Code).urgent)

            advanceTimeBy(3540 * 1_000L)
            runCurrent()
            assertEquals(InviteCardState.Empty(expired = true), viewModel.state.value.invite)
        }

    @Test
    fun `코드가 없으면 만들기 카드이고, 만들면 새 코드가 24시간 남고 두 번 눌러도 요청은 하나다 (#35 AC-5·AC-6)`() =
        runTest(main.dispatcher) {
            val mock = api()
            mock.simulateFreshFamily()
            val counting = CountingInviteApi(mock)
            val viewModel =
                FamilyViewModel(
                    kongine,
                    FamilyRepository(counting, InMemoryLastFamilyStore()),
                    flow,
                    clock,
                    sender,
                    FamilyRequestGate(CoroutineScope(main.dispatcher)),
                    LaunchOptionsStore(),
                )
            loaded(viewModel)
            assertEquals(InviteCardState.Empty(expired = false), viewModel.state.value.invite)

            viewModel.onAction(FamilyAction.CreateInvite)
            viewModel.onAction(FamilyAction.CreateInvite)
            runCurrent()

            assertEquals(1, counting.creates)
            val card = viewModel.state.value.invite as InviteCardState.Code
            assertEquals(InviteRemaining.HoursAndMinutes(24, 0), card.remaining)
            assertEquals(mock.invite(ID.FAMILY)?.code, card.code)
        }

    @Test
    fun `새 코드 만들기는 지금 코드를 담은 다이얼로그로 묻고, 그만두면 그대로다 (#35 AC-9)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))

            viewModel.onAction(FamilyAction.RequestNewCode)
            assertEquals(FamilyDialog.NewCode("K7Q2MX"), viewModel.state.value.dialog)
            viewModel.onAction(FamilyAction.DismissDialog)
            runCurrent()

            assertNull(viewModel.state.value.dialog)
            assertEquals("K7Q2MX", (viewModel.state.value.invite as InviteCardState.Code).code)
        }

    @Test
    fun `새 코드 다이얼로그에서 확인하면 새 코드다 (#35 AC-9, FAM-12)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))

            viewModel.onAction(FamilyAction.RequestNewCode)
            viewModel.onAction(FamilyAction.ConfirmDialog)
            runCurrent()

            assertNotEquals("K7Q2MX", (viewModel.state.value.invite as InviteCardState.Code).code)
        }

    @Test
    fun `복사는 코드를 넣고 토스트를 띄우고, 카카오톡으로 보내기는 나와 가족과 코드로 초대 메시지를 보낸다 (#35 AC-7·AC-8)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))

            viewModel.onAction(FamilyAction.CopyCode)
            viewModel.onAction(FamilyAction.ShareCode)

            assertEquals(listOf("K7Q2MX"), sender.copied)
            assertEquals(
                FamilyTabToastMessage.Copied,
                viewModel.state.value.toast
                    ?.message,
            )
            assertEquals(listOf(listOf("태풍이", "콩이네", "K7Q2MX")), sender.shared)
        }

    @Test
    fun `코드 만들기가 5xx로 실패하면 다시 시도 토스트이고 다시 시도하면 만든다 (#35 AC-16)`() =
        runTest(main.dispatcher) {
            val api = api()
            api.simulateFreshFamily()
            val viewModel = loaded(viewModel(api))
            api.simulateFailure(ApiError.Server)

            viewModel.onAction(FamilyAction.CreateInvite)
            runCurrent()
            val toast = viewModel.state.value.toast
            assertEquals(FamilyTabToastMessage.Offline, toast?.message)
            assertTrue(toast?.retry == true)

            api.simulateFailure(null)
            viewModel.onAction(FamilyAction.RetryLastAction)
            runCurrent()
            assertTrue(viewModel.state.value.invite is InviteCardState.Code)
        }

    @Test
    fun `토스트를 띄웠다고 알리면 지운다`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))
            viewModel.onAction(FamilyAction.CopyCode)
            val toast = viewModel.state.value.toast

            viewModel.onAction(FamilyAction.ToastShown(toast?.id ?: -1))

            assertNull(viewModel.state.value.toast)
        }

    // 내보내기

    @Test
    fun `메뉴를 열고 내보내기를 누르면 시트를 닫고 다이얼로그로 묻는다 (#35 AC-12·AC-14)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))
            val dad =
                viewModel.state.value.members.items[3]
                    .member

            viewModel.onAction(FamilyAction.OpenMenu(dad))
            assertEquals(
                dad,
                viewModel.state.value.menu
                    ?.member,
            )
            viewModel.onAction(FamilyAction.RequestKick)

            assertNull(viewModel.state.value.menu)
            assertEquals(
                FamilyDialog.Kick(dad, nameObject = "아빠를", nameTopic = "아빠는", familyObject = "콩이네를", nameSubject = "아빠가"),
                viewModel.state.value.dialog,
            )
        }

    @Test
    fun `가족장은 자기 메뉴를 열 수 없다 (#35 AC-12, FAM-14)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))

            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[0]
                        .member,
                ),
            )

            assertNull(viewModel.state.value.menu)
        }

    @Test
    fun `메뉴를 열면 이름과 참여한 날이 있다 (#35 AC-13)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))

            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )

            assertEquals(
                "아빠",
                viewModel.state.value.menu
                    ?.name,
            )
            assertEquals(
                LocalDate.of(2026, 11, 20),
                viewModel.state.value.menu
                    ?.joined,
            )
        }

    @Test
    fun `메뉴를 닫으면 시트가 사라진다 (#35 AC-13)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))
            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )

            viewModel.onAction(FamilyAction.CloseMenu)

            assertNull(viewModel.state.value.menu)
        }

    @Test
    fun `내보내면 줄이 바로 사라지고 내보낸 수가 늘며 토스트가 뜬다 (#35 AC-15, FAM-14)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))
            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )
            viewModel.onAction(FamilyAction.RequestKick)

            viewModel.onAction(FamilyAction.ConfirmDialog)
            assertEquals(listOf("태풍 (나)", "누나", "엄마"), viewModel.titles)
            assertEquals(2, viewModel.state.value.bannedCount)
            runCurrent()

            assertEquals(
                FamilyTabToastMessage.Kicked("아빠를"),
                viewModel.state.value.toast
                    ?.message,
            )
            assertEquals(3, viewModel.state.value.members.items.size)
        }

    @Test
    fun `내보내기가 5xx로 실패하면 줄을 되돌리고 다시 시도 토스트이고 다시 시도하면 내보낸다 (#35 AC-16)`() =
        runTest(main.dispatcher) {
            val api = api()
            val viewModel = loaded(viewModel(api))
            api.simulateFailure(ApiError.Server)
            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )
            viewModel.onAction(FamilyAction.RequestKick)

            viewModel.onAction(FamilyAction.ConfirmDialog)
            runCurrent()

            assertEquals(listOf("태풍 (나)", "누나", "엄마", "아빠"), viewModel.titles)
            assertEquals(1, viewModel.state.value.bannedCount)
            assertTrue(
                viewModel.state.value.toast
                    ?.retry == true,
            )

            api.simulateFailure(null)
            viewModel.onAction(FamilyAction.RetryLastAction)
            runCurrent()
            assertEquals(3, viewModel.state.value.members.items.size)
        }

    @Test
    fun `내보낼 사람이 이미 없으면(404) 토스트 없이 다시 불러온다 (#35 AC-16)`() =
        runTest(main.dispatcher) {
            // lint-vm: covers AppError.notFound
            val api = api()
            val viewModel = loaded(viewModel(api))
            api.removeMember(ID.FAMILY, ID.DAD)
            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )
            viewModel.onAction(FamilyAction.RequestKick)

            viewModel.onAction(FamilyAction.ConfirmDialog)
            runCurrent()

            assertNull(viewModel.state.value.toast)
            assertEquals(3, viewModel.state.value.members.items.size)
            assertEquals(2, viewModel.state.value.bannedCount)
        }

    @Test
    fun `가족장이 아니게 된 뒤 내보내면(403) 가족장 토스트 뒤 다시 불러와 메뉴가 사라진다 (#35 AC-16, FAM-9)`() =
        runTest(main.dispatcher) {
            // lint-vm: covers AppError.forbidden
            val api = api()
            val viewModel = loaded(viewModel(api))
            api.switchMember(ID.MOM)
            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )
            viewModel.onAction(FamilyAction.RequestKick)

            viewModel.onAction(FamilyAction.ConfirmDialog)
            runCurrent()

            val state = viewModel.state.value
            assertEquals(FamilyTabToastMessage.Forbidden, state.toast?.message)
            assertFalse(state.toast?.retry == true)
            assertFalse(state.isLeader)
            assertEquals(4, state.members.items.size)
            assertTrue(state.members.items.none { it.showsMenu })
        }

    @Test
    fun `내보내는 중에는 다른 사람을 내보내지 않는다 (#35 AC-15·AC-16)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))
            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[3]
                        .member,
                ),
            )
            viewModel.onAction(FamilyAction.RequestKick)
            viewModel.onAction(FamilyAction.ConfirmDialog)

            viewModel.onAction(
                FamilyAction.OpenMenu(
                    viewModel.state.value.members.items[2]
                        .member,
                ),
            )
            viewModel.onAction(FamilyAction.RequestKick)
            viewModel.onAction(FamilyAction.ConfirmDialog)
            assertEquals(listOf("태풍 (나)", "누나", "엄마"), viewModel.titles)
            runCurrent()

            assertEquals(listOf("태풍 (나)", "누나", "엄마"), viewModel.titles)
        }

    // 내보낸 사람에서 돌아옴

    @Test
    fun `내보낸 사람이 403을 받아 돌아오면 다시 불러오며 가족장 토스트를 띄운다 (#35 AC-22·AC-24)`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api()))

            flow.blockedForbidden()
            loaded(viewModel)

            assertEquals(
                FamilyTabToastMessage.Forbidden,
                viewModel.state.value.toast
                    ?.message,
            )
        }

    // 디버그 시작 화면

    @Test
    fun `디버그 시작 화면 memberMenu는 불러온 뒤 아빠의 메뉴를 연다`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api(), LaunchOptions(screen = LaunchScreen.MEMBER_MENU)))

            assertEquals(
                ID.DAD,
                viewModel.state.value.menu
                    ?.member
                    ?.id,
            )
        }

    @Test
    fun `디버그 다이얼로그 newCode는 불러온 뒤 새 코드 다이얼로그를 연다`() =
        runTest(main.dispatcher) {
            val viewModel = loaded(viewModel(api(), LaunchOptions(screen = LaunchScreen.FAMILY, dialog = LaunchDialog.NEW_CODE)))

            assertEquals(FamilyDialog.NewCode("K7Q2MX"), viewModel.state.value.dialog)
        }
}
