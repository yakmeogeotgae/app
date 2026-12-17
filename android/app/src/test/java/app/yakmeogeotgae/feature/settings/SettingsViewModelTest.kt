package app.yakmeogeotgae.feature.settings

import app.yakmeogeotgae.core.data.account.AccountRepository
import app.yakmeogeotgae.core.data.account.InMemoryLoginProviderStore
import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.data.family.InMemoryLastFamilyStore
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.NextLeader
import app.yakmeogeotgae.core.domain.model.WithdrawDraft
import app.yakmeogeotgae.core.domain.model.WithdrawalPlan
import app.yakmeogeotgae.feature.family.FamilyNameAction
import app.yakmeogeotgae.feature.family.FamilyNameViewModel
import app.yakmeogeotgae.feature.family.LoadState
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.flow.FamilyToast
import app.yakmeogeotgae.flow.SettingsNavRequest
import app.yakmeogeotgae.launch.LaunchOptionsStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 설정, 내 프로필, 다음 가족장, 탈퇴의 뷰모델. iOS `SettingsViewModelTests`와 같다. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule(StandardTestDispatcher())

    private val api = MockApiClient()
    private val tokens = InMemoryTokenStore(AuthTokens("access", "refresh"))
    private val lastFamily = InMemoryLastFamilyStore(MockData.ID.FAMILY)
    private val account = AccountRepository(api, tokens, lastFamily, InMemoryLoginProviderStore(SocialProvider.KAKAO))
    private val flow = AppFlow().apply { go(LaunchDestination.MAIN) }
    private val gate by lazy { FamilyRequestGate(CoroutineScope(main.dispatcher)) }

    private fun settings() = SettingsViewModel(account, flow, gate)

    private fun accountWith(api: ApiClient) = AccountRepository(api, tokens, lastFamily, InMemoryLoginProviderStore())

    @Test
    fun `설정은 내 정보와 로그인 수단을 보이고, 실패하면 불러오기 오류다 (#36 AC-2·AC-6)`() =
        runTest(main.dispatcher) {
            api.simulateFailure(ApiError.Server)
            val viewModel =
                SettingsViewModel(AccountRepository(FailingMe(api), tokens, lastFamily, InMemoryLoginProviderStore()), flow, gate)
            viewModel.onAction(SettingsAction.Load)
            advanceUntilIdle()
            assertEquals(LoadState.FAILED, viewModel.state.value.loadState)

            api.simulateFailure(null)
            val loaded = settings()
            loaded.onAction(SettingsAction.Load)
            advanceUntilIdle()
            assertEquals(
                "태풍",
                loaded.state.value.member
                    ?.nickname,
            )
            assertEquals(SocialProvider.KAKAO, loaded.state.value.provider)
        }

    @Test
    fun `로그아웃하면 로그인 화면으로 가고 이 기기의 값을 지운다 (#36 AC-14)`() =
        runTest(main.dispatcher) {
            val viewModel = settings()
            viewModel.onAction(SettingsAction.RequestLogout)
            assertTrue(viewModel.state.value.showsLogoutDialog)

            viewModel.onAction(SettingsAction.ConfirmLogout)
            advanceUntilIdle()

            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
            assertNull(tokens.load())
            assertNull(lastFamily.load())
        }

    @Test
    fun `로그아웃한 뒤에 늦게 끝난 가족 만들기는 마지막 가족을 다시 쓰지 않는다 (#36 AC-15)`() =
        runTest(main.dispatcher) {
            val slow = SlowCreate(api)
            val repository = FamilyRepository(slow, lastFamily)
            val session = flow.session
            gate.detach { repository.create("새 가족") }
            runCurrent()

            settings().onAction(SettingsAction.ConfirmLogout)
            advanceUntilIdle()
            slow.gate.complete(Unit)
            advanceUntilIdle()

            assertNull(lastFamily.load())
            assertTrue(flow.session != session)
        }

    @Test
    fun `가족장이 탈퇴하면 다음 가족장 화면을 요청하고, 빠르게 두 번 눌러도 한 번이다 (#36 AC-16·AC-18)`() =
        runTest(main.dispatcher) {
            val counting = Counting(api)
            val viewModel = SettingsViewModel(accountWith(counting), flow, gate)
            viewModel.onAction(SettingsAction.Withdraw)
            viewModel.onAction(SettingsAction.Withdraw)
            advanceUntilIdle()
            assertEquals(1, counting.families)

            val request = flow.settingsNavRequests.first() as SettingsNavRequest.ShowWithdraw
            assertEquals(
                "콩이네",
                request.draft.pendingChoice
                    ?.family
                    ?.name,
            )
            assertFalse(viewModel.state.value.isPreparingWithdraw)
        }

    @Test
    fun `가족을 불러오지 못하면 관리 실패 토스트다 (#36 AC-18)`() =
        runTest(main.dispatcher) {
            api.simulateFailure(ApiError.Server)
            val viewModel = settings()

            viewModel.onAction(SettingsAction.Withdraw)
            advanceUntilIdle()

            assertNotNull(viewModel.state.value.offlineToast)
        }

    @Test
    fun `내 프로필은 바뀐 값이 규칙에 맞을 때만 저장하고, 오류는 0_4초 뒤에 보인다 (#36 AC-9·AC-10·AC-11)`() =
        runTest(main.dispatcher) {
            flow.showMyProfile(api.me())
            val counting = Counting(api)
            val viewModel = MyProfileViewModel(accountWith(counting), flow, gate)
            assertFalse(viewModel.state.value.canSave)

            viewModel.onAction(MyProfileAction.ChangeNickname("  태풍 "))
            assertFalse(viewModel.state.value.canSave)
            viewModel.onAction(MyProfileAction.ChangeNickname("태풍!"))
            assertFalse(viewModel.state.value.canSave)
            advanceTimeBy(399)
            assertNull(viewModel.state.value.visibleError)
            advanceTimeBy(2)
            assertEquals(NicknameError.INVALID_CHARACTERS, viewModel.state.value.visibleError)

            viewModel.onAction(MyProfileAction.ChangeNickname("새 태풍"))
            assertTrue(viewModel.state.value.canSave)
            viewModel.onAction(MyProfileAction.Save)
            viewModel.onAction(MyProfileAction.Save)
            advanceUntilIdle()

            assertEquals("새 태풍", api.me().nickname)
            assertEquals(1, counting.updates.size)
            assertFalse(viewModel.state.value.isSaving)
        }

    @Test
    fun `저장이 실패하면 적은 값을 두고 다이얼로그를 띄운다 (#36 AC-12)`() =
        runTest(main.dispatcher) {
            flow.showMyProfile(api.me())
            val viewModel = MyProfileViewModel(account, flow, gate)
            api.simulateFailure(ApiError.Server)

            viewModel.onAction(MyProfileAction.ChangeNickname("새 태풍"))
            viewModel.onAction(MyProfileAction.Save)
            advanceUntilIdle()

            assertTrue(viewModel.state.value.showsSaveFailure)
            assertEquals("새 태풍", viewModel.state.value.nickname)

            // 그사이 칸을 바꿔도 다시 시도는 실패한 값을 보낸다.
            viewModel.onAction(MyProfileAction.ChangeNickname("다른 이름!"))
            api.simulateFailure(null)
            viewModel.onAction(MyProfileAction.Retry)
            advanceUntilIdle()
            assertEquals("새 태풍", api.me().nickname)
        }

    @Test
    fun `다음 가족장은 첫 구성원이 골라져 있고 고른 사람을 담아 넘긴다 (#36 AC-19·AC-20·AC-21)`() =
        runTest(main.dispatcher) {
            flow.showWithdraw(WithdrawDraft(account.withdrawalPlan()))
            flow.settingsNavRequests.first()
            val viewModel = NextLeaderViewModel(flow)
            assertEquals("누나", viewModel.state.value.selectedName)

            viewModel.onAction(NextLeaderAction.Select(MockData.ID.MOM))
            viewModel.onAction(NextLeaderAction.Continue)

            assertEquals(listOf(NextLeader(MockData.ID.FAMILY, MockData.ID.MOM)), flow.withdrawDraft?.nextLeaders)
        }

    @Test
    fun `체크해야 탈퇴하고, 성공하면 로그인 화면과 토스트다 (#36 AC-23·AC-25)`() =
        runTest(main.dispatcher) {
            flow.showWithdraw(WithdrawDraft(account.withdrawalPlan()).choosing(MockData.ID.SISTER))
            val viewModel = WithdrawViewModel(account, flow, gate, LaunchOptionsStore())
            viewModel.onAction(WithdrawAction.Withdraw)
            advanceUntilIdle()
            assertEquals(AppPhase.MAIN, flow.phase.value)

            viewModel.onAction(WithdrawAction.ToggleConfirm)
            viewModel.onAction(WithdrawAction.Withdraw)
            advanceUntilIdle()

            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
            assertEquals(FamilyToast.Withdrawn, flow.consumeToast())
            assertNull(tokens.load())
        }

    @Test
    fun `탈퇴가 실패하면 관리 실패 토스트이고, 다시 시도는 같은 요청을 보낸다 (#36 AC-26)`() =
        runTest(main.dispatcher) {
            flow.showWithdraw(WithdrawDraft(account.withdrawalPlan()).choosing(MockData.ID.SISTER))
            val viewModel = WithdrawViewModel(account, flow, gate, LaunchOptionsStore())
            api.simulateFailure(ApiError.Server)
            viewModel.onAction(WithdrawAction.ToggleConfirm)

            viewModel.onAction(WithdrawAction.Withdraw)
            advanceUntilIdle()
            assertNotNull(viewModel.state.value.offlineToast)
            assertEquals(AppPhase.MAIN, flow.phase.value)

            api.simulateFailure(null)
            viewModel.onAction(WithdrawAction.ToggleConfirm)
            viewModel.onAction(WithdrawAction.Retry)
            advanceUntilIdle()
            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
        }

    @Test
    fun `그사이 구성원이 바뀌었으면 처음부터 다시 고른다 (#36 AC-26)`() =
        runTest(main.dispatcher) {
            flow.showWithdraw(
                WithdrawDraft(
                    app.yakmeogeotgae.core.domain.model
                        .WithdrawalPlan(emptyList()),
                ),
            )
            flow.settingsNavRequests.first()
            val viewModel = WithdrawViewModel(account, flow, gate, LaunchOptionsStore())

            viewModel.onAction(WithdrawAction.ToggleConfirm)
            viewModel.onAction(WithdrawAction.Withdraw)
            advanceUntilIdle()

            assertTrue(flow.settingsNavRequests.first() is SettingsNavRequest.RestartWithdraw)
            assertNotNull(tokens.load())
        }

    @Test
    fun `탈퇴 준비 중에 내 프로필로 가면 늦게 온 계획은 화면을 열지 않는다 (#36 AC-18)`() =
        runTest(main.dispatcher) {
            val slow = SlowFamilies(api)
            val viewModel = SettingsViewModel(accountWith(slow), flow, gate)
            viewModel.onAction(SettingsAction.Load)
            advanceUntilIdle()

            viewModel.onAction(SettingsAction.Withdraw)
            runCurrent()
            viewModel.onAction(SettingsAction.EditProfile)
            slow.gate.complete(Unit)
            advanceUntilIdle()
            flow.finishMyProfile()

            assertEquals(SettingsNavRequest.ShowMyProfile, flow.settingsNavRequests.first())
            assertEquals(SettingsNavRequest.ProfileSaved, flow.settingsNavRequests.first())
            assertFalse(viewModel.state.value.isPreparingWithdraw)
            assertNull(viewModel.state.value.offlineToast)
        }

    @Test
    fun `로그아웃한 뒤에 늦게 끝난 참여, 가족 만들기, 가족 고르기는 화면을 열지 않는다 (#36 AC-15)`() =
        runTest(main.dispatcher) {
            val slow = SlowCreate(api)
            val name = FamilyNameViewModel(FamilyRepository(slow, lastFamily), flow, gate, LaunchOptionsStore())
            flow.go(LaunchDestination.FAMILY_START)
            name.onAction(FamilyNameAction.ChangeName("새 가족"))
            name.onAction(FamilyNameAction.Submit)
            runCurrent()

            flow.signOut()
            slow.gate.complete(Unit)
            advanceUntilIdle()

            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
            assertNull(flow.petSetupFamily.value)
        }

    @Test
    fun `참여와 지금 가족 불러오기가 로그아웃 뒤에 끝나면 마지막 가족을 쓰지 않는다 (#36 AC-15)`() =
        runTest(main.dispatcher) {
            val slow = SlowFamilies(api)
            val repository = FamilyRepository(slow, lastFamily)
            gate.detach { repository.currentFamily() }
            runCurrent()

            lastFamily.clear()
            slow.gate.complete(Unit)
            advanceUntilIdle()

            assertNull(lastFamily.load())
        }

    @Test
    fun `다음 가족장이 필요한 가족이 둘이면 앞에서 고른 값을 두고 차례로 고른다 (#36 AC-21)`() {
        val family = { id: String -> Family(id, id, "me", listOf(Member("me", "나", "sun"), Member("other", "너", "moon"))) }
        val draft = WithdrawDraft(WithdrawalPlan.of(Member("me", "나", "sun"), listOf(family("a"), family("b"))))

        val first = draft.choosing("other")

        assertEquals("b", first.pendingChoice?.family?.id)
        assertEquals(listOf("a", "b"), first.choosing("other").nextLeaders.map { it.familyId })
        assertNull(first.choosing("other").pendingChoice)
        assertEquals("a", draft.pendingChoice?.family?.id)
    }

    private class Counting(
        private val mock: MockApiClient,
    ) : ApiClient by mock {
        var families = 0
            private set
        val updates = mutableListOf<String>()

        override suspend fun families(): List<Family> {
            families += 1
            return mock.families()
        }

        override suspend fun updateProfile(
            nickname: String,
            icon: String,
        ): Member {
            updates += nickname
            return mock.updateProfile(nickname, icon)
        }
    }

    private class SlowFamilies(
        private val mock: MockApiClient,
    ) : ApiClient by mock {
        val gate = CompletableDeferred<Unit>()

        override suspend fun families(): List<Family> {
            gate.await()
            return mock.families()
        }
    }

    private class FailingMe(
        private val mock: MockApiClient,
    ) : ApiClient by mock {
        override suspend fun me(): Member = throw ApiError.Server
    }

    private class SlowCreate(
        private val mock: MockApiClient,
    ) : ApiClient by mock {
        val gate = CompletableDeferred<Unit>()

        override suspend fun createFamily(name: String): Family {
            gate.await()
            return mock.createFamily(name)
        }
    }
}
