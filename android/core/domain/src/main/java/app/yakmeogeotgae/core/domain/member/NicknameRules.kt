package app.yakmeogeotgae.core.domain.member

/** 닉네임이 규칙에 맞지 않는 이유. 화면은 하나만 보여 준다. */
enum class NicknameError {
    /** 줄인 뒤 0자(MEM-7) */
    EMPTY,

    /** 완성된 한글, 영문, 숫자, 띄어쓰기가 아닌 문자(MEM-8) */
    INVALID_CHARACTERS,

    /** 줄인 뒤 31자 이상(MEM-7) */
    TOO_LONG,
}

/** 닉네임의 규칙(MEM-7, MEM-8). 서버도 같은 규칙으로 다시 검사한다. iOS `NicknameRules`와 같다. */
object NicknameRules {
    /** 줄인 뒤의 최대 글자 수(MEM-7) */
    const val MAX_LENGTH = 30

    /**
     * 앞뒤 띄어쓰기를 지우고 글자 사이의 연속한 띄어쓰기를 한 칸으로 줄인다(MEM-7).
     * 띄어쓰기는 U+0020만이다. 다른 공백 문자는 MEM-8의 보이지 않는 문자로 거절한다.
     */
    fun normalize(input: String): String = input.split(' ').filter { it.isNotEmpty() }.joinToString(" ")

    /** 줄인 값의 유니코드 코드 포인트 수(MEM-7). */
    fun count(input: String): Int {
        val normalized = normalize(input)
        return normalized.codePointCount(0, normalized.length)
    }

    /** 규칙에 맞으면 null이다. 오류가 여럿이면 빈 값, 문자, 길이 순서로 하나만 준다. */
    fun validate(input: String): NicknameError? {
        val normalized = normalize(input)
        return when {
            normalized.isEmpty() -> NicknameError.EMPTY
            !normalized.codePoints().allMatch(::isAllowed) -> NicknameError.INVALID_CHARACTERS
            normalized.codePointCount(0, normalized.length) > MAX_LENGTH -> NicknameError.TOO_LONG
            else -> null
        }
    }

    private fun isAllowed(codePoint: Int): Boolean =
        when (codePoint) {
            0x20 -> true // 띄어쓰기
            in 0x30..0x39 -> true // 0-9
            in 0x41..0x5A, in 0x61..0x7A -> true // A-Z, a-z
            in 0xAC00..0xD7A3 -> true // 가-힣
            else -> false
        }
}

