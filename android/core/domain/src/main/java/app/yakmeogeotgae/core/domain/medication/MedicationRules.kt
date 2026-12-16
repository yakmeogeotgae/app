package app.yakmeogeotgae.core.domain.medication

import app.yakmeogeotgae.core.domain.member.NicknameRules

/** 약 이름의 형식 오류(RX-16). */
enum class MedicationNameError {
    EMPTY,

    /** 줄바꿈 같은 제어 문자 */
    CONTROL_CHARACTER,
    TOO_LONG,
}

/** 약 이름과 메모의 규칙(RX-10, RX-16). iOS `MedicationRules`와 같다. */
object MedicationRules {
    const val NAME_MAX_LENGTH = 30
    const val MEMO_MAX_LENGTH = 200

    /** 앞뒤 띄어쓰기를 지우고 연속한 띄어쓰기를 한 칸으로 줄인다. */
    fun normalize(name: String): String = NicknameRules.normalize(name)

    /** 줄인 이름의 유니코드 코드 포인트 수 */
    fun nameCount(name: String): Int = normalize(name).codePointLength()

    fun memoCount(memo: String): Int = memo.codePointLength()

    fun validateName(name: String): MedicationNameError? {
        val normalized = normalize(name)
        return when {
            normalized.isEmpty() -> MedicationNameError.EMPTY
            normalized.any { it.isISOControl() } -> MedicationNameError.CONTROL_CHARACTER
            normalized.codePointLength() > NAME_MAX_LENGTH -> MedicationNameError.TOO_LONG
            else -> null
        }
    }

    fun isValidMemo(memo: String): Boolean = memoCount(memo) <= MEMO_MAX_LENGTH

    /** 영문 대소문자만 다르면 같은 이름이다. */
    fun isSameName(
        lhs: String,
        rhs: String,
    ): Boolean = normalize(lhs).lowercase() == normalize(rhs).lowercase()

    private fun String.codePointLength(): Int = codePointCount(0, length)
}
