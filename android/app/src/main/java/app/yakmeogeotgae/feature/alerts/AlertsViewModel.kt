package app.yakmeogeotgae.feature.alerts

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.account.LoginProviderStore
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.auth.AuthRepository
import app.yakmeogeotgae.core.data.auth.LoginOutcome
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.di.AppVersion
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.platform.NetworkMonitor
import app.yakmeogeotgae.platform.NotificationPermission
import app.yakmeogeotgae.platform.NotificationStatus
import app.yakmeogeotgae.platform.SocialLoginClient
import app.yakmeogeotgae.platform.SocialLoginError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

sealed interface AlertDialogKind {
    data object ForceUpdate : AlertDialogKind

    data object SessionExpired : AlertDialogKind

    data class LoginFailed(
        val provider: SocialProvider,
    ) : AlertDialogKind

    data class TermsChanged(
        val date: LocalDate,
    ) : AlertDialogKind

    data object NotificationsOff : AlertDialogKind
}

/** 같은 다이얼로그를 다시 띄울 때도 값이 바뀌게 한다 */
data class AlertDialogRequest(
    val id: Int,
    val kind: AlertDialogKind,
)

@Immutable
data class AlertsUiState(
    val isOffline: Boolean = false,
    val dialog: AlertDialogRequest? = null,
    val showsPermissionSheet: Boolean = false,
    /** 화면이 시스템 권한 창을 열어야 한다 */
    val requestsPermission: Boolean = false,
    /** 다시 로그인했거나 다시 연결됐다. 화면이 값이 바뀌면 다시 불러온다 */
    val reloadCount: Int = 0,
)

sealed interface AlertsAction {
    /** 앱을 열 때와 앞으로 올 때 */
    data object CheckNotice : AlertsAction

    /** 탭 화면에 들어왔거나 앱이 앞으로 왔다 */
    data object MainBecameActive : AlertsAction

    data object LeftMain : AlertsAction

    /** 처방을 걸었다 */
    data object PrescriptionCreated : AlertsAction

    data object AllowNotifications : AlertsAction

    /** 디버그 상황: 이미 물었어도 시트를 연다 */
    data object ShowPermissionSheet : AlertsAction

    data object ClosePermissionSheet : AlertsAction

    data object PermissionRequestOpened : AlertsAction

    data object PermissionAnswered : AlertsAction

    data object UpdateTapped : AlertsAction

    data object LogIn : AlertsAction

    data object CloseLoginFailure : AlertsAction

    data object CloseTerms : AlertsAction

    data object CloseNotificationsOff : AlertsAction
}

/** 화면에 상관없이 뜨는 것: 오프라인 띠, 로그인 만료, 강제 업데이트, 약관 변경, 알림 권한(#39). iOS `AlertsViewModel`과 같다. */
@HiltViewModel
class AlertsViewModel
    @Inject
    constructor(
        private val auth: AuthRepository,
        private val socialLogin: SocialLoginClient,
        private val providers: LoginProviderStore,
        private val tokenStore: TokenStore,
        network: NetworkMonitor,
        private val permission: NotificationPermission,
        private val store: AlertStore,
        private val clock: Clock,
        private val flow: AppFlow,
        @AppVersion private val appVersion: String,
    ) : ViewModel() {
        private val _state = MutableStateFlow(AlertsUiState())
        val state: StateFlow<AlertsUiState> = _state.asStateFlow()

        private var needsUpdate = false
        private var isExpired = false
        private var failedProvider: SocialProvider? = null
        private var isLoggingIn = false
        private var termsDate: LocalDate? = null
        private var showsOff = false

        /** 탭 화면에서만 약관과 알림 안내를 띄운다 */
        private var isInMain = false
        private var dialogId = 0

        init {
            viewModelScope.launch {
                network.connections().collect { isConnected ->
                    val wasOffline = _state.value.isOffline
                    _state.update { it.copy(isOffline = !isConnected) }
                    if (wasOffline && isConnected) {
                        _state.update { it.copy(reloadCount = it.reloadCount + 1) }
                        checkNotice()
                    }
                }
            }
            viewModelScope.launch {
                auth.sessionExpirations().collect { sessionExpired() }
            }
        }

        fun onAction(action: AlertsAction) {
            when (action) {
                AlertsAction.CheckNotice -> viewModelScope.launch { checkNotice() }
                AlertsAction.MainBecameActive -> viewModelScope.launch { mainBecameActive() }
                AlertsAction.LeftMain -> leftMain()
                AlertsAction.PrescriptionCreated -> viewModelScope.launch { prescriptionCreated() }
                AlertsAction.ShowPermissionSheet -> _state.update { it.copy(showsPermissionSheet = true) }
                AlertsAction.AllowNotifications ->
                    _state.update { it.copy(showsPermissionSheet = false, requestsPermission = true) }
                AlertsAction.ClosePermissionSheet -> _state.update { it.copy(showsPermissionSheet = false) }
                AlertsAction.PermissionRequestOpened -> _state.update { it.copy(requestsPermission = false) }
                AlertsAction.PermissionAnswered -> viewModelScope.launch { permissionAnswered() }
                // 스토어를 연 뒤에도 다이얼로그는 남는다
                AlertsAction.UpdateTapped -> present(reshows = true)
                AlertsAction.LogIn -> logIn()
                AlertsAction.CloseLoginFailure -> {
                    failedProvider = null
                    present(reshows = true)
                }
                AlertsAction.CloseTerms -> closeTerms()
                AlertsAction.CloseNotificationsOff -> {
                    showsOff = false
                    present(reshows = true)
                }
            }
        }

        private fun sessionExpired() {
            if (isExpired) return
            isExpired = true
            present()
        }

        /** 읽지 못하면 다음에 다시 읽는다 */
        private suspend fun checkNotice() {
            val notice =
                try {
                    auth.appNotice()
                } catch (e: AppError) {
                    return
                }
            needsUpdate = notice.requiresUpdate(appVersion)
            termsDate = notice.termsChangesOn?.takeIf { it != store.seenTermsDate() }
            present()
        }

        /** 권한을 거절했으면 하루에 한 번 알린다(10-exceptions 6절) */
        private suspend fun mainBecameActive() {
            isInMain = true
            val today = today()
            if (permission.status() == NotificationStatus.DENIED && store.offDialogDay() != today) {
                store.saveOffDialogDay(today)
                showsOff = true
            }
            present()
        }

        private fun leftMain() {
            isInMain = false
            showsOff = false
            _state.update { it.copy(showsPermissionSheet = false) }
            present()
        }

        /** 이 기기에서 처음이고 아직 묻지 않았으면 시트를 연다(Z6c) */
        private suspend fun prescriptionCreated() {
            if (store.askedPermission() || permission.status() != NotificationStatus.NOT_DETERMINED) return
            store.saveAskedPermission()
            _state.update { it.copy(showsPermissionSheet = true) }
        }

        /** 방금 거절했으면 오늘은 다시 알리지 않는다 */
        private suspend fun permissionAnswered() {
            store.saveRequestedPermission()
            if (permission.status() == NotificationStatus.DENIED) store.saveOffDialogDay(today())
        }

        private fun closeTerms() {
            val date = termsDate ?: return
            termsDate = null
            present(reshows = true)
            viewModelScope.launch { store.saveSeenTermsDate(date) }
        }

        private fun logIn() {
            if (isLoggingIn) return
            isLoggingIn = true
            present(reshows = true)
            viewModelScope.launch {
                try {
                    logInAgain()
                } finally {
                    isLoggingIn = false
                    present()
                }
            }
        }

        private suspend fun logInAgain() {
            val session = flow.session
            val provider = providers.load()
            if (provider == null) {
                signOut()
                return
            }
            try {
                val outcome = auth.login(provider, socialLogin.signIn(provider))
                if (session != flow.session) return
                when (outcome) {
                    is LoginOutcome.SignedIn -> {
                        isExpired = false
                        _state.update { it.copy(reloadCount = it.reloadCount + 1) }
                    }
                    LoginOutcome.NeedsSignup -> signOut()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: SocialLoginError.Canceled) {
                // 취소하면 `다시 로그인해 주세요`가 다시 보인다
            } catch (e: Exception) {
                failedProvider = provider
            }
        }

        /** 로그아웃처럼 로그인 화면으로 간다 */
        private suspend fun signOut() {
            isExpired = false
            try {
                tokenStore.clear()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 지우지 못해도 로그인 화면으로 간다. 다시 로그인하면 덮어쓴다
            }
            providers.clear()
            flow.signOut()
        }

        private fun today(): LocalDate = FamilyCalendar.date(clock.instant())

        /** `reshows`면 같은 다이얼로그도 새로 띄운다. 버튼을 누르면 다이얼로그가 닫히기 때문이다 */
        private fun present(reshows: Boolean = false) {
            val provider = failedProvider
            val date = termsDate
            val kind =
                when {
                    needsUpdate -> AlertDialogKind.ForceUpdate
                    provider != null -> AlertDialogKind.LoginFailed(provider)
                    isExpired -> if (isLoggingIn) null else AlertDialogKind.SessionExpired
                    isInMain && date != null -> AlertDialogKind.TermsChanged(date)
                    isInMain && showsOff -> AlertDialogKind.NotificationsOff
                    else -> null
                }
            if (!reshows && kind == _state.value.dialog?.kind) return
            dialogId += 1
            _state.update { state -> state.copy(dialog = kind?.let { AlertDialogRequest(dialogId, it) }) }
        }
    }
