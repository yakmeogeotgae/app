package app.yakmeogeotgae.feature.family

import app.yakmeogeotgae.core.domain.member.NicknameError
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.feature.start.StartTiming
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 가족 이름과 반려동물 이름의 칸. 규칙은 닉네임과 같다(FAM-10, PET-8, MEM-7, MEM-8). iOS `NameField`와 같다.
 * 빈 이름의 문구는 문구 문서에 없어 보여 주지 않는다.
 */
data class NameFieldState(
    val text: String = "",
    /** 칸 아래에 보이는 형식 오류. 입력을 멈추고 0.4초 뒤에 바뀐다(10-exceptions 0절) */
    val visibleError: NicknameError? = null,
) {
    /** 줄인 이름의 글자 수(MEM-7) */
    val count: Int get() = NicknameRules.count(text)

    val maxLength: Int get() = NicknameRules.MAX_LENGTH

    val isValid: Boolean get() = NicknameRules.validate(text) == null

    val normalized: String get() = NicknameRules.normalize(text)

    /** 이름을 로그에 남기지 않는다. */
    override fun toString(): String = "NameFieldState(<redacted>, error=$visibleError)"
}

/** [NameFieldState]의 글자를 바꾸고 오류를 0.4초 뒤에 보여 준다. 뷰모델의 범위에서 돈다. */
class NameFieldEditor(
    private val scope: CoroutineScope,
    private val update: ((NameFieldState) -> NameFieldState) -> Unit,
) {
    private var job: Job? = null

    fun change(text: String) {
        job?.cancel()
        val error = NicknameRules.validate(text)?.takeIf { it != NicknameError.EMPTY }
        update { it.copy(text = text, visibleError = if (error == null) null else it.visibleError) }
        if (error == null) return
        job =
            scope.launch {
                delay(StartTiming.ERROR_DELAY_MS)
                update { it.copy(visibleError = error) }
            }
    }
}
