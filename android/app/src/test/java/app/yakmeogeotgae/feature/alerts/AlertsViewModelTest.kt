package app.yakmeogeotgae.feature.alerts

import app.yakmeogeotgae.core.data.account.InMemoryLoginProviderStore
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.MockApiClient
import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.InMemoryTokenStore
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.AppNotice
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.feature.start.FakeSocialLoginClient
import app.yakmeogeotgae.feature.start.MainDispatcherRule
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.AppPhase
import app.yakmeogeotgae.platform.NotificationStatus
import app.yakmeogeotgae.platform.SimulatedNetworkMonitor
import app.yakmeogeotgae.platform.SimulatedNotificationPermission
import app.yakmeogeotgae.platform.SocialLoginClient
import app.yakmeogeotgae.platform.SocialLoginError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.ZoneOffset

class AlertsViewModelTest {
    @get:Rule
    val main = MainDispatcherRule()

    private val clock = Clock.fixed(MockData.designTime, ZoneOffset.UTC)
    private val today = FamilyCalendar.date(MockData.designTime)
    private val api = MockApiClient(clock)
    private val tokens = InMemoryTokenStore()
    private val providers = InMemoryLoginProviderStore(SocialProvider.KAKAO)
    private val network = SimulatedNetworkMonitor()
    private val permission = SimulatedNotificationPermission()
    private val store = InMemoryAlertStore()
    private val flow = AppFlow()

    private fun viewModel(
        social: SocialLoginClient = FakeSocialLoginClient(),
        api: MockApiClient = this.api,
    ) = AlertsViewModel(
        AuthRepository(api, tokens, providers),
        social,
        providers,
        tokens,
        network,
        permission,
        store,
        clock,
        flow,
        "1.0.0",
    )

    private val AlertsViewModel.dialog get() = state.value.dialog?.kind

    @Test
    fun `끊기면 오프라인이고 다시 이어지면 다시 불러오라고 한다 (AC-1, AC-2)`() {
        val viewModel = viewModel()

        network.set(false)
        assertTrue(viewModel.state.value.isOffline)
        assertEquals(0, viewModel.state.value.reloadCount)

        network.set(true)
        assertFalse(viewModel.state.value.isOffline)
        assertEquals(1, viewModel.state.value.reloadCount)
    }

    @Test
    fun `401이면 다시 로그인 다이얼로그고 성공하면 닫고 다시 불러온다 (AC-3, AC-4)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()
            api.simulateSessionExpiry()
            assertEquals(AlertDialogKind.SessionExpired, viewModel.dialog)

            viewModel.onAction(AlertsAction.LogIn)

            assertNull(viewModel.dialog)
            assertEquals(1, viewModel.state.value.reloadCount)
        }

    @Test
    fun `로그인을 취소하면 다시 보이고 실패하면 알린 뒤 다시 보인다 (AC-4)`() =
        runTest(main.dispatcher) {
            api.simulateSessionExpiry()
            val canceled = viewModel(FakeSocialLoginClient(SocialLoginError.Canceled))
            val first =
                canceled.state.value.dialog
                    ?.id

            canceled.onAction(AlertsAction.LogIn)
            assertEquals(AlertDialogKind.SessionExpired, canceled.dialog)
            assertTrue(
                canceled.state.value.dialog
                    ?.id != first,
            )

            val failing = viewModel(FakeSocialLoginClient(SocialLoginError.Failed))
            failing.onAction(AlertsAction.LogIn)
            assertEquals(AlertDialogKind.LoginFailed(SocialProvider.KAKAO), failing.dialog)

            failing.onAction(AlertsAction.CloseLoginFailure)
            assertEquals(AlertDialogKind.SessionExpired, failing.dialog)
        }

    @Test
    fun `서버가 실패해도 로그인 실패를 알린다 (AC-4)`() =
        runTest(main.dispatcher) {
            api.simulateSessionExpiry()
            val viewModel = viewModel()
            api.simulateFailure(ApiError.Server)

            viewModel.onAction(AlertsAction.LogIn)

            assertEquals(AlertDialogKind.LoginFailed(SocialProvider.KAKAO), viewModel.dialog)
        }

    @Test
    fun `저장한 로그인 수단이 없으면 로그인 화면으로 간다 (AC-4)`() =
        runTest(main.dispatcher) {
            tokens.save(AuthTokens("a", "r"))
            providers.clear()
            api.simulateSessionExpiry()
            val viewModel = viewModel()

            viewModel.onAction(AlertsAction.LogIn)

            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
            assertNull(tokens.load())
            assertNull(viewModel.dialog)
        }

    @Test
    fun `최소 버전이 높으면 업데이트를 눌러도 다이얼로그가 남는다 (AC-5)`() =
        runTest(main.dispatcher) {
            api.simulateNotice(AppNotice(minimumVersion = "1.0.1"))
            val viewModel = viewModel()
            viewModel.onAction(AlertsAction.CheckNotice)
            val first =
                viewModel.state.value.dialog
                    ?.id

            viewModel.onAction(AlertsAction.UpdateTapped)

            assertEquals(AlertDialogKind.ForceUpdate, viewModel.dialog)
            assertTrue(
                viewModel.state.value.dialog
                    ?.id != first,
            )
        }

    @Test
    fun `버전은 자리마다 수로 견준다 (AC-5)`() {
        assertTrue(AppNotice(minimumVersion = "1.2.10").requiresUpdate("1.2.9"))
        assertFalse(AppNotice(minimumVersion = "1.0").requiresUpdate("1.0.0"))
        assertFalse(AppNotice().requiresUpdate("0"))
    }

    @Test
    fun `약관 변경은 탭 화면에서 같은 날짜를 한 번만 보인다 (AC-6)`() =
        runTest(main.dispatcher) {
            val date = today.plusDays(14)
            api.simulateNotice(AppNotice(termsChangesOn = date))
            val viewModel = viewModel()
            viewModel.onAction(AlertsAction.CheckNotice)
            assertNull(viewModel.dialog)

            viewModel.onAction(AlertsAction.MainBecameActive)
            assertEquals(AlertDialogKind.TermsChanged(date), viewModel.dialog)

            viewModel.onAction(AlertsAction.CloseTerms)
            viewModel.onAction(AlertsAction.CheckNotice)
            assertNull(viewModel.dialog)
            assertEquals(date, store.seenTermsDate())
        }

    @Test
    fun `처음 처방을 걸면 시트를 한 번만 열고 받기를 누르면 권한 창을 연다 (AC-7)`() =
        runTest(main.dispatcher) {
            val viewModel = viewModel()

            viewModel.onAction(AlertsAction.PrescriptionCreated)
            assertTrue(viewModel.state.value.showsPermissionSheet)

            viewModel.onAction(AlertsAction.AllowNotifications)
            assertFalse(viewModel.state.value.showsPermissionSheet)
            assertTrue(viewModel.state.value.requestsPermission)

            viewModel.onAction(AlertsAction.PermissionRequestOpened)
            permission.set(NotificationStatus.DENIED)
            viewModel.onAction(AlertsAction.PermissionAnswered)
            // 방금 거절했으면 오늘은 다시 알리지 않는다
            viewModel.onAction(AlertsAction.MainBecameActive)
            assertNull(viewModel.dialog)

            permission.set(NotificationStatus.NOT_DETERMINED)
            viewModel.onAction(AlertsAction.PrescriptionCreated)
            assertFalse(viewModel.state.value.showsPermissionSheet)
        }

    @Test
    fun `권한 창이 없는 기기는 시트를 열지 않는다 (AC-7a)`() {
        permission.set(NotificationStatus.AUTHORIZED)
        val viewModel = viewModel()

        viewModel.onAction(AlertsAction.PrescriptionCreated)

        assertFalse(viewModel.state.value.showsPermissionSheet)
    }

    @Test
    fun `알림이 꺼져 있으면 하루에 한 번만 알린다 (AC-8)`() =
        runTest(main.dispatcher) {
            permission.set(NotificationStatus.DENIED)
            val viewModel = viewModel()

            viewModel.onAction(AlertsAction.MainBecameActive)
            assertEquals(AlertDialogKind.NotificationsOff, viewModel.dialog)
            assertEquals(today, store.offDialogDay())

            viewModel.onAction(AlertsAction.CloseNotificationsOff)
            viewModel.onAction(AlertsAction.MainBecameActive)
            assertNull(viewModel.dialog)
        }

    @Test
    fun `회원이 아니면 로그인 화면으로 간다 (AC-4)`() =
        runTest(main.dispatcher) {
            val guest = MockApiClient(clock, socialAccountSignedUp = false)
            guest.simulateSessionExpiry()
            val viewModel = viewModel(api = guest)

            viewModel.onAction(AlertsAction.LogIn)

            assertEquals(AppPhase.ONBOARDING, flow.phase.value)
        }

    @Test
    fun `다음 날에는 알림 꺼짐을 다시 알린다 (AC-8)`() =
        runTest(main.dispatcher) {
            permission.set(NotificationStatus.DENIED)
            store.saveOffDialogDay(today.minusDays(1))
            val viewModel = viewModel()

            viewModel.onAction(AlertsAction.MainBecameActive)

            assertEquals(AlertDialogKind.NotificationsOff, viewModel.dialog)
        }
}
