package app.yakmeogeotgae.feature.today

import androidx.compose.runtime.Immutable
import app.yakmeogeotgae.core.data.api.NudgeWait
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.domain.model.Dose
import java.time.Duration
import java.time.Instant

/** 잔소리 시트(C2)에 그릴 값 */
@Immutable
data class NudgeUiState(
    val recipients: List<Recipient>,
    /** 준비된 문구(NOTI-17) */
    val messages: List<String>,
    val selectedMessage: Int,
    val isSending: Boolean,
    /** 서버가 받았다. 종이비행기(M6)를 날린다 */
    val isSent: Boolean,
    /** 다른 구성원이 모두 대기 중이거나, 보내기가 429로 거절되었을 때의 안내 */
    val banner: String?,
) {
    data class Recipient(
        val id: String,
        val name: String,
        val icon: MemberIcon?,
        val isSelected: Boolean,
        /** 대기 중이면 남은 분(NOTI-16) */
        val waitMinutes: Int?,
    )

    val sendCount: Int get() = recipients.count { it.isSelected }

    val canSend: Boolean get() = !isSending && sendCount > 0
}

/**
 * 잔소리 시트의 상태(#30). 받는 사람의 선택, 대기 시간, 고른 문구를 가진다.
 * 보내기, 카운트다운, 그 결과는 `TodayViewModel`이 맡고 [uiState]를 화면 상태에 담는다. iOS `NudgeViewModel`과 같다.
 */
class NudgeViewModel(
    dose: Dose,
    snapshot: TodaySnapshot,
    private val text: TodayText,
) {
    private data class Member(
        val id: String,
        val name: String,
        val icon: MemberIcon?,
    )

    val doseId: String = dose.id
    var isSending = false
    var isSent = false

    private val members: List<Member> =
        snapshot.members.mapNotNull { member ->
            val nickname = member.nickname
            if (member.id == snapshot.meId || nickname == null) return@mapNotNull null
            Member(member.id, nickname, MemberIcon.entries.firstOrNull { it.name.equals(member.icon, ignoreCase = true) })
        }
    private val messages: List<String> =
        listOf(
            text.nudgeMessageTime,
            text.nudgeMessagePet(
                snapshot.pets
                    .firstOrNull { it.id == dose.petId }
                    ?.name
                    .orEmpty(),
            ),
            text.nudgeMessageRecord,
        )
    private var selectedMessage = 0
    private val deselected = mutableSetOf<String>()
    private val waitsUntil = mutableMapOf<String, Instant>()

    /** 429로 거절된 사람과, 그때 고른 사람이 모두 대기 중이었는지 */
    private var rejected: Pair<List<String>, Boolean>? = null

    val message: String get() = messages[selectedMessage]

    fun toggle(
        memberId: String,
        now: Instant,
    ) {
        if (waitMinutes(memberId, now) != null) return
        if (!deselected.remove(memberId)) deselected += memberId
    }

    fun selectMessage(index: Int) {
        if (index in messages.indices) selectedMessage = index
    }

    /** 대기 시간. 대기 중인 사람의 선택을 푼다 */
    fun apply(
        waits: List<NudgeWait>,
        now: Instant,
    ) {
        waits.forEach {
            waitsUntil[it.memberId] = now.plusSeconds(it.remainingSeconds.toLong())
            deselected += it.memberId
        }
    }

    /** 429 응답(NOTI-16) */
    fun reject(
        waits: List<NudgeWait>,
        chosen: List<String>,
        now: Instant,
    ) {
        val ids = waits.map { it.memberId }
        rejected = ids to chosen.all { it in ids }
        apply(waits, now)
    }

    /** 남은 분이 다음에 바뀌기까지의 밀리초. 대기가 모두 끝났으면 null이다 */
    fun millisUntilNextMinute(now: Instant): Long? =
        waitsUntil.values
            .map { Duration.between(now, it).toMillis() }
            .filter { it > 0 }
            .minOfOrNull { (it % MILLIS_PER_MINUTE).takeIf { rest -> rest > 0 } ?: MILLIS_PER_MINUTE }

    fun uiState(now: Instant): NudgeUiState {
        val recipients =
            members.map {
                val wait = waitMinutes(it.id, now)
                NudgeUiState.Recipient(it.id, it.name, it.icon, wait == null && it.id !in deselected, wait)
            }
        return NudgeUiState(recipients, messages, selectedMessage, isSending, isSent, banner(recipients))
    }

    private fun banner(recipients: List<NudgeUiState.Recipient>): String? {
        val waiting = recipients.filter { it.waitMinutes != null }
        val allWaiting = waiting.isNotEmpty() && waiting.size == members.size
        val shown = if (allWaiting) waiting else waiting.filter { rejected?.first?.contains(it.id) == true }
        if (shown.isEmpty()) return null
        val sentences = shown.map { text.nudgeBannerWait(it.name, it.waitMinutes ?: 0) }
        val lead = if (allWaiting || rejected?.second == true) listOf(text.nudgeBannerAll) else emptyList()
        return (lead + sentences).joinToString(" ")
    }

    /** 남은 초를 60으로 나눠 올린다 */
    private fun waitMinutes(
        memberId: String,
        now: Instant,
    ): Int? {
        val millis = waitsUntil[memberId]?.let { Duration.between(now, it).toMillis() } ?: return null
        return if (millis > 0) ((millis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE).toInt() else null
    }

    private companion object {
        const val MILLIS_PER_MINUTE = 60_000L
    }
}
