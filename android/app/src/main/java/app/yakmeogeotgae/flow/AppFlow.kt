package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.data.api.MockData
import app.yakmeogeotgae.core.data.auth.LaunchDestination
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import app.yakmeogeotgae.core.domain.model.WithdrawDraft
import app.yakmeogeotgae.launch.LaunchScreen
import dagger.hilt.android.scopes.ActivityRetainedScoped
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** 앱이 지금 보여 주는 큰 단계. */
enum class AppPhase {
    SPLASH,

    /** 로그인 화면과 그 위의 약관, 가입 프로필 */
    ONBOARDING,

    /** 내보내짐 안내(B6, NOTI-6) */
    KICKED,
    FAMILY_START,
    MAIN,
}

/** 시작 흐름의 경로(04 6절). Navigation Compose의 타입 있는 경로다. iOS는 `Login`이 경로의 뿌리라 없다. */
@Serializable
sealed interface OnboardingRoute {
    @Serializable
    data object Login : OnboardingRoute

    @Serializable
    data object Terms : OnboardingRoute

    @Serializable
    data object SignupProfile : OnboardingRoute
}

/** 가입에 쓸 소셜 로그인 결과. 메모리에만 두고 가입이 끝나면 지운다(MEM-3). */
data class SignupDraft(
    val provider: SocialProvider,
    val providerToken: String,
) {
    /** 소셜 토큰을 로그에 남기지 않는다. */
    override fun toString(): String = "SignupDraft(provider=$provider, <redacted>)"
}

/**
 * 시작 흐름의 단계, 가입 초안, 지금 가족과 가족 흐름(04 6절). 뷰모델은 이동을 요청만 한다(architecture.md 화면 이동).
 * 경로를 쌓는 일은 `OnboardingHost`와 `FamilyHost`의 `NavController`가 한다. iOS `AppFlow`와 같다.
 * 메인 스레드에서만 부른다.
 */
@ActivityRetainedScoped
class AppFlow
    @Inject
    constructor() {
        private val _phase = MutableStateFlow(AppPhase.SPLASH)
        val phase: StateFlow<AppPhase> = _phase.asStateFlow()

        var signupDraft: SignupDraft? = null
            private set

        /**
         * 로그인 세션의 세대 값. 로그아웃과 탈퇴에서 하나 올린다. 가족 요청을 보내기 전에 읽어 두고,
         * 결과가 왔을 때 값이 다르면 화면을 열지 않는다(spec #36 AC-15).
         */
        var session = 0
            private set

        /** 설정이 내 프로필에 넘기는 지금 회원. 닉네임을 저장 상태에 남기지 않으려고 메모리에만 둔다 */
        var profileToEdit: Member? = null
            private set

        /** 탈퇴 흐름에서 지금까지 고른 값(FAM-22) */
        var withdrawDraft: WithdrawDraft? = null
            private set

        private val settingsChannel = Channel<SettingsNavRequest>(Channel.BUFFERED)

        /** 설정과 그 위 화면의 이동 요청. 지금 단계의 호스트가 받는다 */
        val settingsNavRequests: Flow<SettingsNavRequest> = settingsChannel.receiveAsFlow()

        /** 디버그 시작 화면이 설정을 불러온 뒤 갈 곳. 한 번만 쓴다 */
        private var settingsLaunchAction: LaunchScreen? = null

        fun consumeSettingsLaunchAction(): LaunchScreen? = settingsLaunchAction.also { settingsLaunchAction = null }

        /** 시작 경로가 처음 그려질 때 로그인 위에 쌓을 경로. 디버그 시작 화면만 쓴다 */
        var initialPath: List<OnboardingRoute> = emptyList()
            private set

        /** [initialPath]를 한 번만 꺼낸다. 화면이 다시 만들어져도 다시 쌓지 않는다. */
        fun consumeInitialPath(): List<OnboardingRoute> = initialPath.also { initialPath = emptyList() }

        /** 지금 보는 가족. 탭 화면에 들어왔는데 null이면 탭 화면이 마지막으로 본 가족을 불러온다(#20 AC-36) */
        private val _currentFamily = MutableStateFlow<Family?>(null)
        val currentFamily: StateFlow<Family?> = _currentFamily.asStateFlow()

        /** 가족을 만든 직후 반려동물 등록. 뒤로 가면 가족이 둘 생겨 경로 밖에서 보여 준다(spec #18 "AI가 정한 것") */
        private val _petSetupFamily = MutableStateFlow<Family?>(null)
        val petSetupFamily: StateFlow<Family?> = _petSetupFamily.asStateFlow()

        /** B7에서 덮어 연 가족 흐름(#20 AC-35) */
        private val _familyCover = MutableStateFlow<FamilyEntry?>(null)
        val familyCover: StateFlow<FamilyEntry?> = _familyCover.asStateFlow()

        /** 가족 바꾸기 시트(B7) */
        private val _showsFamilySwitch = MutableStateFlow(false)
        val showsFamilySwitch: StateFlow<Boolean> = _showsFamilySwitch.asStateFlow()

        /** 확인하지 않은 내보내짐 안내. 첫 안내를 보여 준다(NOTI-6) */
        var removalNotices: List<RemovalNotice> = emptyList()
            private set

        /** 참여 확인에서 거절돼 초대 코드 화면이 보여 줄 것 */
        private val _pendingJoinRejection = MutableStateFlow<JoinRejection?>(null)
        val pendingJoinRejection: StateFlow<JoinRejection?> = _pendingJoinRejection.asStateFlow()

        /** 탭 화면에 들어가며 보여 줄 토스트 */
        var pendingToast: FamilyToast? = null
            private set

        private val navChannel = Channel<FamilyNavRequest>(Channel.BUFFERED)

        /** 가족 탭에 쌓은 화면의 이동 요청(#35). 지금 가족의 `FamilyTabHost`가 받는다 */
        private val familyTabChannel = Channel<FamilyTabNavRequest>(Channel.BUFFERED)
        val familyTabNavRequests: Flow<FamilyTabNavRequest> = familyTabChannel.receiveAsFlow()

        /** 내보낸 사람이 403을 받았다. 가족 탭이 다시 불러올 때 `가족장만 할 수 있어요`를 띄운다 */
        private var familyTabForbidden = false

        private val _renameRejected = MutableStateFlow(false)
        val renameRejected: StateFlow<Boolean> = _renameRejected.asStateFlow()

        /** 가족 탭이 처음 그려질 때 탭 화면 위에 쌓을 경로. 디버그 시작 화면만 쓴다 */
        private var initialFamilyTabPath: List<Any> = emptyList()

        fun consumeInitialFamilyTabPath(): List<Any> = initialFamilyTabPath.also { initialFamilyTabPath = emptyList() }

        /** 디버그 시작 화면이 가족 탭이면 처음 켤 탭이 가족 탭이다 */
        private var opensFamilyTab = false

        fun consumeOpensFamilyTab(): Boolean = opensFamilyTab.also { opensFamilyTab = false }

        /** 디버그 시작 화면이 기록 탭이면 처음 켤 탭이 기록 탭이다 */
        private var opensHistoryTab = false

        fun consumeOpensHistoryTab(): Boolean = opensHistoryTab.also { opensHistoryTab = false }

        /** `yakScreen historyPet`이면 콩이를 고르고 어제를 연다 */
        private var opensHistoryPet = false

        fun consumeOpensHistoryPet(): Boolean = opensHistoryPet.also { opensHistoryPet = false }

        /** 뷰모델이 정한 다음 화면. 열린 `FamilyHost`가 받는다 */
        val familyNavRequests: Flow<FamilyNavRequest> = navChannel.receiveAsFlow()

        /** 가족 흐름이 처음 그려질 때 가족 시작 위에 쌓을 경로. 디버그 시작 화면만 쓴다 */
        private var initialFamilyPath: List<FamilyRoute> = emptyList()

        fun consumeInitialFamilyPath(): List<FamilyRoute> = initialFamilyPath.also { initialFamilyPath = emptyList() }

        /** 디버그 시작 화면(`yakScreen`)으로 연다. 없으면 스플래시다. */
        fun start(screen: LaunchScreen?) {
            val draft = SignupDraft(SocialProvider.KAKAO, "PLACEHOLDER_KAKAO_TOKEN")
            _phase.value =
                when (screen) {
                    null, LaunchScreen.SPLASH, LaunchScreen.KICKED -> return
                    LaunchScreen.LOGIN -> AppPhase.ONBOARDING
                    LaunchScreen.TERMS -> {
                        signupDraft = draft
                        initialPath = listOf(OnboardingRoute.Terms)
                        AppPhase.ONBOARDING
                    }
                    LaunchScreen.SIGNUP_PROFILE -> {
                        signupDraft = draft
                        initialPath = listOf(OnboardingRoute.Terms, OnboardingRoute.SignupProfile)
                        AppPhase.ONBOARDING
                    }
                    LaunchScreen.FAMILY_START -> AppPhase.FAMILY_START
                    LaunchScreen.FAMILY_NAME -> {
                        initialFamilyPath = listOf(FamilyRoute.FamilyName)
                        AppPhase.FAMILY_START
                    }
                    LaunchScreen.PET_REGISTER -> {
                        _petSetupFamily.value = Family(MockData.ID.FAMILY, "콩이네", MockData.ID.TAEPUNG, emptyList())
                        AppPhase.FAMILY_START
                    }
                    LaunchScreen.JOIN_CODE -> {
                        initialFamilyPath = listOf(FamilyRoute.JoinCode)
                        AppPhase.FAMILY_START
                    }
                    LaunchScreen.JOIN_CONFIRM -> {
                        // B5 시안의 값(콩이네, KG4A2P). 참여하면 목의 본가에 참여한다.
                        val check = InviteCheck(MockData.ID.PARENTS, "콩이네", joined = false)
                        initialFamilyPath = listOf(FamilyRoute.JoinCode, FamilyRoute.JoinConfirm.of(check, MockData.Code.PARENTS))
                        AppPhase.FAMILY_START
                    }
                    LaunchScreen.FAMILY_SWITCH -> {
                        _showsFamilySwitch.value = true
                        AppPhase.MAIN
                    }
                    // 목을 준비(스플래시)한 뒤 가족 탭으로 간다.
                    LaunchScreen.FAMILY, LaunchScreen.FAMILY_NEW, LaunchScreen.MEMBER_MENU -> {
                        opensFamilyTab = true
                        return
                    }
                    LaunchScreen.HISTORY, LaunchScreen.HISTORY_PET -> {
                        opensHistoryTab = true
                        opensHistoryPet = screen == LaunchScreen.HISTORY_PET
                        return
                    }
                    LaunchScreen.PET_PROFILE -> {
                        opensFamilyTab = true
                        initialFamilyTabPath = listOf(FamilyTabRoute.PetProfile(MockData.ID.KONGI))
                        return
                    }
                    LaunchScreen.STAR_PETS -> {
                        opensFamilyTab = true
                        initialFamilyTabPath = listOf(FamilyTabRoute.StarPets)
                        return
                    }
                    LaunchScreen.FAMILY_RENAME -> {
                        opensFamilyTab = true
                        initialFamilyTabPath = listOf(FamilyTabRoute.Rename)
                        return
                    }
                    LaunchScreen.BLOCKED -> {
                        opensFamilyTab = true
                        initialFamilyTabPath = listOf(FamilyTabRoute.Blocked)
                        return
                    }
                    LaunchScreen.SETTINGS, LaunchScreen.MY_PROFILE, LaunchScreen.NEXT_LEADER, LaunchScreen.WITHDRAW -> {
                        opensFamilyTab = true
                        initialFamilyTabPath = listOf(SettingsRoute.Settings)
                        settingsLaunchAction = screen
                        return
                    }
                }
        }

        /** 로그인 상태 확인, 로그인, 가입이 정한 곳으로 간다. 가입 초안은 지운다. */
        fun go(destination: LaunchDestination) {
            signupDraft = null
            initialPath = emptyList()
            resetFamilyFlow()
            _currentFamily.value = null
            _phase.value =
                when (destination) {
                    LaunchDestination.LOGIN -> AppPhase.ONBOARDING
                    LaunchDestination.FAMILY_START -> AppPhase.FAMILY_START
                    LaunchDestination.MAIN -> AppPhase.MAIN
                }
        }

        /** 회원이 아닌 소셜 계정이다. 약관부터 가입한다(MEM-3). */
        fun startSignup(
            provider: SocialProvider,
            providerToken: String,
        ) {
            signupDraft = SignupDraft(provider, providerToken)
        }

        /** 로그인 화면으로 돌아왔다. 가입 초안의 소셜 토큰을 지운다. */
        fun clearDraft() {
            signupDraft = null
        }

        // 가족 (#20)

        /** 앱을 열 때 확인하지 않은 내보내짐 안내가 있다(NOTI-6). */
        fun showRemovalNotices(notices: List<RemovalNotice>) {
            if (notices.isEmpty()) return
            removalNotices = notices
            _phase.value = AppPhase.KICKED
        }

        /** 안내를 모두 확인했다. 속한 가족이 있으면 그 가족, 없으면 가족 시작이다(10-exceptions 2절). */
        fun finishRemovalNotices(next: Family?) {
            removalNotices = emptyList()
            if (next != null) enterFamily(next) else go(LaunchDestination.FAMILY_START)
        }

        fun openFamilySwitch() {
            _showsFamilySwitch.value = true
        }

        fun closeFamilySwitch() {
            _showsFamilySwitch.value = false
        }

        /** 탭 화면(B7)에서 가족 흐름을 덮어 연다. 가족 시작 화면에서는 `FamilyHost`가 경로에 쌓는다. */
        fun startFamily(entry: FamilyEntry) {
            _pendingJoinRejection.value = null
            _petSetupFamily.value = null
            _showsFamilySwitch.value = false
            _familyCover.value = entry
        }

        /** B7에서 연 흐름의 첫 화면에서 뒤로 간다. */
        fun closeFamilyCover() {
            _familyCover.value = null
            _petSetupFamily.value = null
            _pendingJoinRejection.value = null
            drainNavRequests()
        }

        /**
         * 가족을 만들었다. 반려동물 등록으로 간다(`features/family.md` 가족을 만든다).
         * B7에서 덮어 연 흐름이 그새 닫혔으면 다시 열어 반려동물 등록을 보여 준다.
         */
        fun familyCreated(family: Family) {
            _petSetupFamily.value = family
            if (_phase.value == AppPhase.MAIN && _familyCover.value == null) _familyCover.value = FamilyEntry.CREATE
        }

        /** 코드의 가족이 참여하지 않은 가족이다(FAM-13). */
        fun showJoinConfirm(
            check: InviteCheck,
            code: String,
        ) {
            if (!isFamilyFlowOpen) return
            navChannel.trySend(FamilyNavRequest.ShowJoinConfirm(FamilyRoute.JoinConfirm.of(check, code)))
        }

        /** 참여 확인에서 거절됐다. 초대 코드 화면으로 돌아가 거절을 보여 준다. */
        fun rejectJoin(rejection: JoinRejection) {
            if (!isFamilyFlowOpen) return
            _pendingJoinRejection.value = rejection
            navChannel.trySend(FamilyNavRequest.BackToJoinCode)
        }

        fun consumeJoinRejection(): JoinRejection? = _pendingJoinRejection.value.also { _pendingJoinRejection.value = null }

        /** 그 가족의 오늘 화면으로 간다. 가족 흐름은 모두 닫는다. */
        fun enterFamily(
            family: Family,
            toast: FamilyToast? = null,
        ) {
            resetFamilyFlow()
            if (_currentFamily.value?.id != family.id) {
                // 앞 가족의 가족 탭에 보낸 요청이 새 가족의 가족 탭에 닿지 않게 한다(AC-24).
                while (familyTabChannel.tryReceive().isSuccess) Unit
                familyTabForbidden = false
                _renameRejected.value = false
            }
            _currentFamily.value = family
            pendingToast = toast
            _phase.value = AppPhase.MAIN
        }

        /** 누른 푸시의 가족 오늘 화면을 연다(#43 AC-4). 덮어 연 화면과 가족 탭에 쌓은 화면은 닫는다. */
        fun showPushTarget(family: Family) {
            enterFamily(family)
            familyTabChannel.trySend(FamilyTabNavRequest.ShowToday)
        }

        /** 초대 코드로 참여했다. 그 가족으로 들어가고 `{가족}에 참여했어요`를 보여 준다(AC-28). */
        fun joined(family: Family) {
            enterFamily(family, FamilyToast.Joined(family.name))
        }

        fun consumeToast(): FamilyToast? = pendingToast.also { pendingToast = null }

        // 가족 탭 (#35)

        /** 가족 탭에서 연 반려동물 등록이 끝났다. 가족 탭으로 돌아간다(AC-19). */
        fun petRegisteredFromFamilyTab() {
            familyTabChannel.trySend(FamilyTabNavRequest.PetRegistered)
        }

        /** 내보낸 사람이 403을 받았다. 맨 위가 내보낸 사람이면 가족 탭으로 돌아가 다시 불러온다(AC-22, spec #35 "AI가 정한 것"). */
        fun blockedForbidden() {
            familyTabForbidden = true
            familyTabChannel.trySend(FamilyTabNavRequest.BlockedForbidden)
        }

        /** 반려동물 프로필이 저장, 삭제, 보내기를 마쳤거나 반려동물이 없어졌다(#64 AC-3·AC-9·AC-10) */
        fun closePetProfile(
            petId: String,
            pop: Boolean,
            notice: PetExitNotice?,
        ) {
            familyTabChannel.trySend(FamilyTabNavRequest.PetProfileClosed(petId, pop, notice))
        }

        /**
         * 지금 가족의 이름을 바꿨다. 그새 가족을 바꿨으면 그대로 둔다(#65 AC-3).
         * [closesScreen]은 요청을 보낸 화면이 아직 있다는 뜻이다. 떠난 화면의 응답은 다시 연 화면을 닫지 않는다(#67 AC-11).
         */
        fun familyRenamed(
            family: Family,
            closesScreen: Boolean,
        ) {
            if (_currentFamily.value?.id != family.id) return
            _currentFamily.value = family
            if (closesScreen) familyTabChannel.trySend(FamilyTabNavRequest.RenameClosed(family.id))
        }

        /** 이름 바꾸기가 403을 받았다. 가족 탭이 바로 `가족장만 할 수 있어요`를 띄우고 다시 불러온다(#65 AC-4). */
        fun rejectRename(
            familyId: String,
            closesScreen: Boolean,
        ) {
            if (_currentFamily.value?.id != familyId) return
            _renameRejected.value = true
            if (closesScreen) familyTabChannel.trySend(FamilyTabNavRequest.RenameClosed(familyId))
        }

        fun consumeRenameRejected(): Boolean = _renameRejected.value.also { _renameRejected.value = false }

        /** 지금 가족이 없어졌다. 비우면 탭 화면이 남은 가족을 불러오고, 없으면 가족 시작이다(FAM-16, FAM-19). */
        fun leaveFamily(familyId: String) {
            if (_currentFamily.value?.id != familyId) return
            resetFamilyFlow()
            while (familyTabChannel.tryReceive().isSuccess) Unit
            familyTabForbidden = false
            _renameRejected.value = false
            _currentFamily.value = null
        }

        fun consumeFamilyTabForbidden(): Boolean = familyTabForbidden.also { familyTabForbidden = false }

        // 설정 (#36)

        fun showMyProfile(member: Member) {
            profileToEdit = member
            settingsChannel.trySend(SettingsNavRequest.ShowMyProfile)
        }

        /** 내 프로필을 저장했다. 맨 위가 내 프로필일 때만 닫는다(AC-11) */
        fun finishMyProfile() {
            settingsChannel.trySend(SettingsNavRequest.ProfileSaved)
        }

        /** 고를 가족이 있으면 다음 G5, 없으면 G6(AC-16, AC-17, AC-21) */
        fun showWithdraw(draft: WithdrawDraft) {
            withdrawDraft = draft
            settingsChannel.trySend(SettingsNavRequest.ShowWithdraw(draft))
        }

        /** 그사이 구성원이 바뀌었다(409). 탈퇴 화면을 지우고 처음부터 쌓는다(AC-26) */
        fun restartWithdraw(draft: WithdrawDraft) {
            withdrawDraft = draft
            settingsChannel.trySend(SettingsNavRequest.RestartWithdraw(draft))
        }

        /** 로그아웃하거나 탈퇴했다. 세션 세대 값을 올려 그 전 요청의 결과를 버리고 로그인 화면으로 간다(AC-14, AC-25) */
        fun signOut(toast: FamilyToast? = null) {
            session += 1
            profileToEdit = null
            withdrawDraft = null
            settingsLaunchAction = null
            removalNotices = emptyList()
            familyTabForbidden = false
            _renameRejected.value = false
            while (familyTabChannel.tryReceive().isSuccess) Unit
            while (settingsChannel.tryReceive().isSuccess) Unit
            go(LaunchDestination.LOGIN)
            pendingToast = toast
        }

        /** 가족 흐름이 열려 있다. 닫힌 흐름의 늦은 결과는 버린다 */
        private val isFamilyFlowOpen: Boolean
            get() = _phase.value == AppPhase.FAMILY_START || _familyCover.value != null

        private fun resetFamilyFlow() {
            initialFamilyPath = emptyList()
            _familyCover.value = null
            _petSetupFamily.value = null
            _pendingJoinRejection.value = null
            _showsFamilySwitch.value = false
            drainNavRequests()
        }

        /** 닫힌 흐름에 남은 경로 요청을 버린다. 다음에 연 흐름에 쌓이지 않게 한다. */
        private fun drainNavRequests() {
            while (navChannel.tryReceive().isSuccess) Unit
        }
    }
