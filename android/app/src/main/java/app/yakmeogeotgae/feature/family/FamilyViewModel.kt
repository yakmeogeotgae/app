package app.yakmeogeotgae.feature.family

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.family.FamilyOverview
import app.yakmeogeotgae.core.data.family.FamilyRepository
import app.yakmeogeotgae.core.designsystem.component.MascotRefreshState
import app.yakmeogeotgae.core.domain.Josa
import app.yakmeogeotgae.core.domain.family.InviteCountdown
import app.yakmeogeotgae.core.domain.family.InviteRemaining
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.flow.AppFlow
import app.yakmeogeotgae.flow.FamilyRequestGate
import app.yakmeogeotgae.launch.LaunchDialog
import app.yakmeogeotgae.launch.LaunchOptionsStore
import app.yakmeogeotgae.launch.LaunchScreen
import app.yakmeogeotgae.platform.InviteSender
import app.yakmeogeotgae.runRefresh
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Duration
import java.time.LocalDate

/** 화면을 불러오는 상태. */
enum class LoadState {
    LOADING,
    LOADED,

    /** 전체 화면 오류(#35 AC-23) */
    FAILED,
}

/** 가족 탭 위의 초대 칸(App-5-Family, App-5-FamilyNew, App-5-FamilyMember). iOS `InviteCardState`와 같다. */
sealed interface InviteCardState {
    /** 가족장이 아님. 배너 `초대 코드는 가족장 {닉네임}이 만들고 보내 줘요.`(FAM-9). [leaderWithParticle]은 `이`/`가`가 붙은 이름이다 */
    data class MemberNote(
        val leaderWithParticle: String,
    ) : InviteCardState {
        override fun toString(): String = "MemberNote(<redacted>)"
    }

    /** 쓸 수 있는 코드가 없음. 연 채 만료됐으면 [expired]다(FAM-5, FAM-12) */
    data class Empty(
        val expired: Boolean,
    ) : InviteCardState

    /** 코드와 남은 시간(AC-3) */
    data class Code(
        val code: String,
        val remaining: InviteRemaining,
    ) : InviteCardState {
        /** 1시간 아래면 warn 색이다 */
        val urgent: Boolean get() = remaining is InviteRemaining.Minutes

        override fun toString(): String = "Code(<redacted>, remaining=$remaining)"
    }
}

/** 구성원 한 줄(App-5-Family). */
data class FamilyMemberItem(
    val member: FamilyMember,
    val name: String,
    /** 나면 ` (나)`가 붙는다 */
    val isMe: Boolean,
    /** 가족장에게만, 자기 줄이 아닌 줄에 `⋯`가 있다(FAM-9) */
    val showsMenu: Boolean,
) {
    val id: String get() = member.id

    override fun toString(): String = "FamilyMemberItem(id=$id, menu=$showsMenu)"
}

/** 반려동물 한 줄(App-5-Family). `강아지 · 약 3개` */
data class FamilyPetItem(
    val id: String,
    val name: String,
    val icon: String,
    val species: PetSpecies,
    val medicationCount: Int,
) {
    override fun toString(): String = "FamilyPetItem(id=$id)"
}

/** 구성원 줄 목록. 만든 뒤 바꾸지 않는다(.claude/rules/android.md Compose와 성능). */
@Immutable
data class FamilyMemberItems(
    val items: List<FamilyMemberItem> = emptyList(),
)

@Immutable
data class FamilyPetItems(
    val items: List<FamilyPetItem> = emptyList(),
)

/** 구성원 메뉴 시트(G9). [joined]는 참여한 날(가족 시간대)이고 없으면 줄을 보이지 않는다. */
data class MemberMenuItem(
    val member: FamilyMember,
    val name: String,
    val joined: LocalDate?,
) {
    override fun toString(): String = "MemberMenuItem(id=${member.id})"
}

/** 가족 탭의 다이얼로그(Z3). 조사는 뷰모델이 받침에 맞춰 붙인다. */
sealed interface FamilyDialog {
    /** `{닉네임}을 내보낼까요?` / `{닉네임}은 {가족}을 더 볼 수 없고, … {닉네임}이 남긴 기록은 남아요.` */
    data class Kick(
        val member: FamilyMember,
        val nameObject: String,
        val nameTopic: String,
        val familyObject: String,
        val nameSubject: String,
    ) : FamilyDialog {
        override fun toString(): String = "Kick(id=${member.id})"
    }

    /** `새 코드를 만들까요?` / `지금 코드 {코드}는 바로 쓸 수 없게 돼요.` */
    data class NewCode(
        val code: String,
    ) : FamilyDialog {
        val codeTopic: String get() = Josa.attachToCode(code, Josa.Particle.EUN_NEUN)

        override fun toString(): String = "NewCode(<redacted>)"
    }

    /** `{가족}을 삭제할까요?` 혼자일 때의 확인(FAM-16) */
    data class Delete(
        val familyObject: String,
    ) : FamilyDialog {
        override fun toString(): String = "Delete(<redacted>)"
    }

    /** `아직 가족이 남아 있어요` 구성원이 있어 삭제할 수 없음(FAM-16) */
    data object HasMembers : FamilyDialog
}

/** 가족 탭의 토스트 문구(10-exceptions 2절, 7절). */
sealed interface FamilyTabToastMessage {
    /** `초대 코드를 복사했어요` */
    data object Copied : FamilyTabToastMessage

    /** `{닉네임}을 내보냈어요` */
    data class Kicked(
        val nameObject: String,
    ) : FamilyTabToastMessage {
        override fun toString(): String = "Kicked(<redacted>)"
    }

    /** 관리 실패 `인터넷 연결을 확인해 주세요`와 `다시 시도` */
    data object Offline : FamilyTabToastMessage

    /** `가족장만 할 수 있어요` */
    data object Forbidden : FamilyTabToastMessage
}

/** 화면이 띄울 토스트. 같은 문구를 다시 띄워도 [id]가 달라 다시 뜬다. */
data class FamilyTabToast(
    val message: FamilyTabToastMessage,
    val id: Long,
) {
    /** `다시 시도`가 [FamilyAction.RetryLastAction]을 보낸다 */
    val retry: Boolean get() = message == FamilyTabToastMessage.Offline
}

data class FamilyUiState(
    val familyName: String,
    val loadState: LoadState = LoadState.LOADING,
    val isLeader: Boolean = false,
    val invite: InviteCardState = InviteCardState.Empty(expired = false),
    val members: FamilyMemberItems = FamilyMemberItems(),
    val pets: FamilyPetItems = FamilyPetItems(),
    val starredCount: Int = 0,
    val bannedCount: Int = 0,
    val isCreatingInvite: Boolean = false,
    /** 내보내기 요청 중. `⋯`를 끈다 */
    val isRemoving: Boolean = false,
    /** 가족 삭제 요청 중 */
    val isDeleting: Boolean = false,
    val menu: MemberMenuItem? = null,
    val dialog: FamilyDialog? = null,
    val toast: FamilyTabToast? = null,
    /** 당겨서 새로고침(M10) */
    val refresh: MascotRefreshState = MascotRefreshState.IDLE,
) {
    /** 가족 이름과 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "FamilyUiState(load=$loadState, leader=$isLeader, invite=$invite, dialog=$dialog)"
}

sealed interface FamilyAction {
    /** 탭을 열 때, 앱이 앞으로 올 때, 다른 화면에서 돌아올 때, 다시 시도(AC-23, AC-24) */
    data object Load : FamilyAction

    /** 목록을 당김(M10) */
    data object Refresh : FamilyAction

    data object CreateInvite : FamilyAction

    /** `가족 삭제` 줄 */
    data object RequestDelete : FamilyAction

    /** 이름 바꾸기가 끝나 지금 가족의 이름이 달라졌다 */
    data class FamilyRenamed(
        val name: String,
    ) : FamilyAction {
        override fun toString(): String = "FamilyRenamed(<redacted>)"
    }

    data object RequestNewCode : FamilyAction

    data object CopyCode : FamilyAction

    data object ShareCode : FamilyAction

    data class OpenMenu(
        val member: FamilyMember,
    ) : FamilyAction

    data object CloseMenu : FamilyAction

    data object RequestKick : FamilyAction

    data object DismissDialog : FamilyAction

    data object ConfirmDialog : FamilyAction

    /** 관리 실패 토스트의 `다시 시도`(AC-16) */
    data object RetryLastAction : FamilyAction

    data class ToastShown(
        val id: Long,
    ) : FamilyAction
}

/**
 * App-5-Family. 가족장만 초대 코드, 내보내기, 내보낸 사람을 본다(FAM-9, FAM-12, FAM-14, FAM-20). iOS `FamilyViewModel`과 같다.
 * 클립보드와 공유는 [InviteSender]에, 내보낸 사람의 403 알림은 [AppFlow]에서 받는다.
 */
@HiltViewModel(assistedFactory = FamilyViewModel.Factory::class)
class FamilyViewModel
    @AssistedInject
    constructor(
        @Assisted private val family: Family,
        private val repository: FamilyRepository,
        private val flow: AppFlow,
        private val clock: Clock,
        private val sender: InviteSender,
        private val requests: FamilyRequestGate,
        launch: LaunchOptionsStore,
    ) : ViewModel() {
        @AssistedFactory
        interface Factory {
            fun create(family: Family): FamilyViewModel
        }

        private enum class LaunchAction { MEMBER_MENU, KICK_DIALOG, NEW_CODE_DIALOG, DELETE_DIALOG }

        private sealed interface LastAction {
            data class Kick(
                val member: FamilyMember,
            ) : LastAction

            data object CreateInvite : LastAction

            data object Delete : LastAction
        }

        private val _state = MutableStateFlow(FamilyUiState(familyName = family.name))
        val state: StateFlow<FamilyUiState> = _state.asStateFlow()

        private var familyName = family.name
        private var overview: FamilyOverview? = null
        private var loadJob: Job? = null

        /** 마지막으로 시작한 불러오기의 번호. 늦게 온 옛 응답을 버린다 */
        private var loadSequence = 0
        private var pullJob: Job? = null
        private var countdownJob: Job? = null
        private var lastAction: LastAction? = null
        private var nextToastId = 0L

        /** 디버그 시작 화면(`yakScreen memberMenu`, `yakDialog`)이 첫 불러오기 뒤에 열 것 */
        private var launchAction: LaunchAction? =
            when {
                launch.options.screen == LaunchScreen.MEMBER_MENU -> LaunchAction.MEMBER_MENU
                launch.options.dialog == LaunchDialog.KICK -> LaunchAction.KICK_DIALOG
                launch.options.dialog == LaunchDialog.NEW_CODE -> LaunchAction.NEW_CODE_DIALOG
                launch.options.dialog == LaunchDialog.DELETE_FAMILY -> LaunchAction.DELETE_DIALOG
                else -> null
            }

        init {
            // 이름 바꾸기의 403은 그 화면을 떠난 뒤에 와도 바로 알린다(#65 AC-4).
            viewModelScope.launch {
                flow.renameRejected.collect {
                    if (flow.consumeRenameRejected()) {
                        showToast(FamilyTabToastMessage.Forbidden)
                        load()
                    }
                }
            }
        }

        fun onAction(action: FamilyAction) {
            when (action) {
                FamilyAction.Load -> load()
                FamilyAction.Refresh -> pull()
                FamilyAction.CreateInvite -> createInvite()
                FamilyAction.RequestDelete -> requestDelete()
                is FamilyAction.FamilyRenamed -> {
                    familyName = action.name
                    _state.update { it.copy(familyName = action.name) }
                }
                FamilyAction.RequestNewCode -> currentCode()?.let { code -> _state.update { it.copy(dialog = FamilyDialog.NewCode(code)) } }
                FamilyAction.CopyCode -> copyCode()
                FamilyAction.ShareCode -> shareCode()
                is FamilyAction.OpenMenu -> openMenu(action.member)
                FamilyAction.CloseMenu -> _state.update { it.copy(menu = null) }
                FamilyAction.RequestKick -> requestKick()
                FamilyAction.DismissDialog -> _state.update { it.copy(dialog = null) }
                FamilyAction.ConfirmDialog -> confirmDialog()
                FamilyAction.RetryLastAction -> retry()
                is FamilyAction.ToastShown -> _state.update { if (it.toast?.id == action.id) it.copy(toast = null) else it }
            }
        }

        /** 가족 탭을 불러온다. 이미 보이는 내용이 있으면 불러오는 동안 그대로 둔다(AC-24). */
        private fun load() {
            if (flow.consumeFamilyTabForbidden()) showToast(FamilyTabToastMessage.Forbidden)
            if (overview == null) _state.update { it.copy(loadState = LoadState.LOADING) }
            loadJob?.cancel()
            loadJob = viewModelScope.launch { reload() }
        }

        /** 당겨서 새로고침. 이미 하고 있으면 무시한다. */
        private fun pull() {
            if (pullJob?.isActive == true) return
            pullJob =
                viewModelScope.launch {
                    runRefresh({ state -> _state.update { it.copy(refresh = state) } }, ::reload)
                }
        }

        private suspend fun reload(): Boolean {
            loadSequence += 1
            val sequence = loadSequence
            try {
                val loaded = repository.overview(family.id, FamilyCalendar.date(clock.instant()))
                // 뒤에 시작한 불러오기가 있으면 그 결과를 쓴다.
                if (sequence != loadSequence) return false
                show(loaded)
                _state.update { it.copy(loadState = LoadState.LOADED) }
                showInvite(loaded.invite)
                performLaunchAction()
                return true
            } catch (e: AppError) {
                if (sequence != loadSequence) return false
                if (overview == null) _state.update { it.copy(loadState = LoadState.FAILED) }
                return false
            }
        }

        // 초대 코드

        /** `초대 코드 만들기`(AC-6). 요청 중에 다시 눌러도 요청은 하나다. */
        private fun createInvite() {
            if (_state.value.isCreatingInvite) return
            _state.update { it.copy(isCreatingInvite = true) }
            lastAction = LastAction.CreateInvite
            viewModelScope.launch {
                try {
                    showInvite(repository.createInvite(family.id))
                } catch (e: AppError) {
                    handle(e)
                } finally {
                    _state.update { it.copy(isCreatingInvite = false) }
                }
            }
        }

        private fun copyCode() {
            val code = currentCode() ?: return
            sender.copy(code)
            showToast(FamilyTabToastMessage.Copied)
        }

        /** 카카오 SDK가 붙기 전에는 시스템 공유 고르기 창으로 보낸다(AC-8). */
        private fun shareCode() {
            val code = currentCode() ?: return
            val current = overview ?: return
            val me = current.members.firstOrNull { it.id == current.meId }?.nickname ?: return
            sender.share(Josa.attach(me, Josa.Particle.I_GA), familyName, code)
        }

        private fun currentCode(): String? = (_state.value.invite as? InviteCardState.Code)?.code

        // 내보내기

        private fun openMenu(member: FamilyMember) {
            val current = overview ?: return
            if (!current.isLeader || member.id == current.meId) return
            val joined = member.joinedAt?.let(FamilyCalendar::date)
            _state.update { it.copy(menu = MemberMenuItem(member, member.nickname.orEmpty(), joined)) }
        }

        /** 시트를 닫고 다이얼로그로 확인한다(AC-14). */
        private fun requestKick() {
            val member = _state.value.menu?.member ?: return
            _state.update { it.copy(menu = null, dialog = kickDialog(member)) }
        }

        private fun kickDialog(member: FamilyMember): FamilyDialog.Kick {
            val name = member.nickname.orEmpty()
            return FamilyDialog.Kick(
                member = member,
                nameObject = Josa.attach(name, Josa.Particle.EUL_REUL),
                nameTopic = Josa.attach(name, Josa.Particle.EUN_NEUN),
                familyObject = Josa.attach(familyName, Josa.Particle.EUL_REUL),
                nameSubject = Josa.attach(name, Josa.Particle.I_GA),
            )
        }

        private fun confirmDialog() {
            val dialog = _state.value.dialog ?: return
            _state.update { it.copy(dialog = null) }
            when (dialog) {
                is FamilyDialog.Kick -> kick(dialog.member)
                is FamilyDialog.NewCode -> createInvite()
                is FamilyDialog.Delete -> delete()
                FamilyDialog.HasMembers -> Unit
            }
        }

        private fun retry() {
            when (val action = lastAction) {
                is LastAction.Kick -> kick(action.member)
                LastAction.CreateInvite -> createInvite()
                LastAction.Delete -> delete()
                null -> Unit
            }
        }

        /**
         * 줄을 바로 지우고, 실패하면 되돌린다(AC-15, AC-16, architecture.md).
         * 앞 내보내기가 끝나기 전에는 새 내보내기를 받지 않는다. 되돌림이 서로 덮지 않게 한다.
         */
        private fun kick(member: FamilyMember) {
            val before = overview ?: return
            if (_state.value.isRemoving) return
            _state.update { it.copy(isRemoving = true) }
            lastAction = LastAction.Kick(member)
            show(before.copy(members = before.members.filterNot { it.id == member.id }, bannedCount = before.bannedCount + 1))
            viewModelScope.launch {
                try {
                    repository.remove(family.id, member.id)
                    _state.update { it.copy(isRemoving = false) }
                    showToast(FamilyTabToastMessage.Kicked(Josa.attach(member.nickname.orEmpty(), Josa.Particle.EUL_REUL)))
                    // 그사이 끝난 불러오기가 줄을 되살렸을 수 있어 서버 값으로 맞춘다.
                    reload()
                } catch (e: AppError) {
                    _state.update { it.copy(isRemoving = false) }
                    show(before)
                    handle(e)
                }
            }
        }

        // 가족 삭제

        /** 다른 구성원이 있으면 할 수 없다고 알리고, 혼자면 한 번 더 확인받는다(FAM-16, #65 AC-5·AC-6). */
        private fun requestDelete() {
            val current = overview ?: return
            if (!current.isLeader || _state.value.isDeleting) return
            val dialog =
                if (current.members.size > 1) {
                    FamilyDialog.HasMembers
                } else {
                    FamilyDialog.Delete(Josa.attach(familyName, Josa.Particle.EUL_REUL))
                }
            _state.update { it.copy(dialog = dialog) }
        }

        /**
         * 되돌릴 수 없어 응답을 받은 뒤에 화면을 옮긴다(spec #65 "AI가 정한 것").
         * 화면이 사라져도 끝까지 보낸다. 서버에서 지워진 가족을 앱이 계속 보여 주지 않게 한다(#67 AC-11).
         */
        private fun delete() {
            if (_state.value.isDeleting) return
            _state.update { it.copy(isDeleting = true) }
            lastAction = LastAction.Delete
            val session = flow.session
            requests.detach {
                try {
                    repository.delete(family.id)
                    if (flow.session == session) flow.leaveFamily(family.id)
                } catch (e: AppError) {
                    viewModelScope.launch { handleDelete(e) }
                } finally {
                    _state.update { it.copy(isDeleting = false) }
                }
            }
        }

        private suspend fun handleDelete(error: AppError) {
            if (error is AppError.Conflict) {
                _state.update { it.copy(dialog = FamilyDialog.HasMembers) }
                reload()
            } else {
                handle(error)
            }
        }

        /** 오프라인·5xx는 다시 시도 토스트, 403은 토스트 뒤 다시 불러오기, 그 밖은 다시 불러오기다(AC-16, spec #33 "AI가 정한 것"). */
        private suspend fun handle(error: AppError) {
            when (error) {
                AppError.Offline, AppError.Server -> showToast(FamilyTabToastMessage.Offline)
                AppError.Forbidden -> {
                    showToast(FamilyTabToastMessage.Forbidden)
                    reload()
                }
                AppError.NotFound, AppError.Unauthorized, is AppError.Conflict, is AppError.Cooldown -> reload()
            }
        }

        private fun showToast(message: FamilyTabToastMessage) {
            nextToastId += 1
            _state.update { it.copy(toast = FamilyTabToast(message, nextToastId)) }
        }

        private fun performLaunchAction() {
            val action = launchAction ?: return
            val current = overview ?: return
            launchAction = null
            val target = current.members.lastOrNull { it.id != current.meId }
            when (action) {
                LaunchAction.MEMBER_MENU -> target?.let(::openMenu)
                LaunchAction.DELETE_DIALOG -> requestDelete()
                LaunchAction.KICK_DIALOG -> target?.let { member -> _state.update { it.copy(dialog = kickDialog(member)) } }
                LaunchAction.NEW_CODE_DIALOG ->
                    current.invite?.let { invite ->
                        _state.update { it.copy(dialog = FamilyDialog.NewCode(invite.code)) }
                    }
            }
        }

        private fun showInvite(code: Invite?) {
            countdownJob?.cancel()
            val current = overview
            when {
                current == null || !current.isLeader -> {
                    val leader = Josa.attach(current?.leaderNickname.orEmpty(), Josa.Particle.I_GA)
                    _state.update { it.copy(invite = InviteCardState.MemberNote(leader)) }
                }
                code == null -> _state.update { it.copy(invite = InviteCardState.Empty(expired = false)) }
                else -> countdownJob = viewModelScope.launch { countDown(code) }
            }
        }

        /** 남은 시간 글자를 바뀔 때마다 바꾸고, 만료되면 코드 만들기 전 모양이다(AC-3, AC-4). */
        private suspend fun countDown(code: Invite) {
            while (true) {
                val now = clock.instant()
                when (val remaining = InviteCountdown.remaining(code.expiresAt, now)) {
                    InviteRemaining.Expired -> {
                        _state.update { it.copy(invite = InviteCardState.Empty(expired = true)) }
                        return
                    }
                    else -> _state.update { it.copy(invite = InviteCardState.Code(code.code, remaining)) }
                }
                val next = InviteCountdown.nextChange(code.expiresAt, now) ?: return
                delay(Duration.between(clock.instant(), next).toMillis().coerceAtLeast(0))
            }
        }

        /** 한 장을 줄로 바꿔 보여 준다. */
        private fun show(loaded: FamilyOverview) {
            overview = loaded
            val members =
                loaded.members.map { member ->
                    val isMe = member.id == loaded.meId
                    FamilyMemberItem(member, member.nickname.orEmpty(), isMe = isMe, showsMenu = loaded.isLeader && !isMe)
                }
            val pets = loaded.pets.map { FamilyPetItem(it.pet.id, it.pet.name, it.pet.icon, it.pet.species, it.medicationCount) }
            _state.update {
                it.copy(
                    isLeader = loaded.isLeader,
                    members = FamilyMemberItems(members),
                    pets = FamilyPetItems(pets),
                    starredCount = loaded.starredCount,
                    bannedCount = loaded.bannedCount,
                    // 가족장이 아니게 됐으면 열린 메뉴를 닫는다.
                    menu = it.menu?.takeIf { loaded.isLeader },
                )
            }
        }
    }
