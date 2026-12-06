package app.yakmeogeotgae.launch

import javax.inject.Inject
import javax.inject.Singleton

/** 디버그 빌드의 `yakSession`. */
enum class LaunchSession(
    val value: String,
) {
    /** 저장된 토큰을 지운다 */
    SIGNED_OUT("none"),

    /** 목 토큰을 저장한다 */
    MEMBER("member"),
    ;

    companion object {
        fun of(value: String?): LaunchSession? = entries.firstOrNull { it.value == value }
    }
}

/** 디버그 빌드의 `yakScreen`. 스크린샷을 위해 그 화면으로 바로 연다. */
enum class LaunchScreen(
    val value: String,
) {
    /** 넘어가지 않는 스플래시 */
    SPLASH("splash"),
    LOGIN("login"),
    TERMS("terms"),
    SIGNUP_PROFILE("signupProfile"),
    ;

    companion object {
        fun of(value: String?): LaunchScreen? = entries.firstOrNull { it.value == value }
    }
}

/**
 * 디버그 빌드의 시작 상태(spec #19 "AI가 정한 것"). iOS `LaunchOptions`와 같다.
 * 인텐트를 읽는 `LaunchOptionsReader`는 `src/debug`에 있고, 릴리스 빌드는 기본값만 쓴다.
 */
data class LaunchOptions(
    val session: LaunchSession? = null,
    val socialAccountSignedUp: Boolean = false,
    val screen: LaunchScreen? = null,
    /** 시안처럼 채워 연다: 약관 모두 체크, 구름 아이콘과 닉네임 `태풍` */
    val fillsDesignSample: Boolean = false,
    /** 가입 프로필의 닉네임 칸에 넣어 연다. 오류 상태를 스크린샷으로 보려고 쓴다 */
    val sampleNickname: String? = null,
) {
    /** 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "LaunchOptions(session=$session, screen=$screen)"

    /** 인텐트 추가 값의 이름. `adb shell am start ... --es yakScreen terms` */
    object Extras {
        const val SESSION = "yakSession"
        const val SOCIAL_SIGNED_UP = "yakSocialSignedUp"
        const val SCREEN = "yakScreen"
        const val FILL_SAMPLE = "yakFillSample"
        const val NICKNAME = "yakNickname"
    }
}

/** 이번 실행의 [LaunchOptions]. `MainActivity`가 처음 만들어질 때 인텐트에서 한 번 넣는다. */
@Singleton
class LaunchOptionsStore
    @Inject
    constructor() {
        var options: LaunchOptions = LaunchOptions()
    }
