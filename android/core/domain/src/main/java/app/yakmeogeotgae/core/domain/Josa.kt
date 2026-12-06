package app.yakmeogeotgae.core.domain

/**
 * 이름 뒤에 받침에 맞는 조사를 붙인다(10-exceptions 3절: 콩이가, 초코를, 보리는).
 * 이름은 한글, 영문, 숫자, 띄어쓰기만 받는다(MEM-8, PET-8).
 */
object Josa {
    enum class Particle(
        private val withFinal: String,
        private val withoutFinal: String,
    ) {
        /** 이/가 */
        I_GA("이", "가"),

        /** 을/를 */
        EUL_REUL("을", "를"),

        /** 은/는 */
        EUN_NEUN("은", "는"),

        /** 이에요/예요 */
        IEYO_YEYO("이에요", "예요"),
        ;

        internal fun text(hasFinalConsonant: Boolean): String = if (hasFinalConsonant) withFinal else withoutFinal
    }

    /** 이름의 끝 공백을 지우고 조사를 붙인다. */
    fun attach(
        word: String,
        particle: Particle,
    ): String {
        val trimmed = word.trimEnd()
        return trimmed + particle.text(hasFinalConsonant(trimmed))
    }

    /** 끝 글자에 받침이 있는지. 영문과 숫자는 한국어로 읽은 소리를 따른다. */
    internal fun hasFinalConsonant(word: String): Boolean {
        val last = word.lastOrNull() ?: return false
        return if (last in HANGUL_FIRST..HANGUL_LAST) {
            (last - HANGUL_FIRST) % FINALS_PER_VOWEL != 0
        } else {
            last.lowercaseChar() in finalConsonantEndings
        }
    }

    private const val HANGUL_FIRST = '가'
    private const val HANGUL_LAST = '힣'
    private const val FINALS_PER_VOWEL = 28

    /** 0 영, 1 일, 3 삼, 6 육, 7 칠, 8 팔, L 엘, M 엠, N 엔, R 알 */
    private val finalConsonantEndings: Set<Char> = setOf('0', '1', '3', '6', '7', '8', 'l', 'm', 'n', 'r')
}
