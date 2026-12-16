package app.yakmeogeotgae.launch

import app.yakmeogeotgae.core.data.api.MockScenario
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import app.yakmeogeotgae.core.domain.time.ShiftedClock
import java.time.Clock
import java.time.LocalTime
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

    // 가족 시작 (#20)
    FAMILY_START("familyStart"),
    FAMILY_NAME("familyName"),
    PET_REGISTER("petRegister"),
    JOIN_CODE("joinCode"),
    JOIN_CONFIRM("joinConfirm"),

    /** 스플래시 뒤 내보내짐 안내. 지금 회원을 콩이네에서 내보낸다 */
    KICKED("kicked"),

    /** 탭 화면에서 가족 바꾸기 시트를 연 채로 시작한다 */
    FAMILY_SWITCH("familySwitch"),

    // 기록 탭 (#32)

    /** App-4-History */
    HISTORY("history"),

    /** 콩이를 고르고 어제를 연 기록 탭(App-4-HistoryPet) */
    HISTORY_PET("historyPet"),

    // 가족 탭 (#35)

    /** 가족 탭(App-5-Family). `yakMember mom`이면 App-5-FamilyMember다 */
    FAMILY("family"),

    /** 태풍 혼자, 반려동물과 코드가 없는 콩이네(App-5-FamilyNew) */
    FAMILY_NEW("familyNew"),

    /** 가족 탭에서 아빠의 구성원 메뉴(G9)를 연다 */
    MEMBER_MENU("memberMenu"),

    /** 내보낸 사람(G8) */
    BLOCKED("blocked"),

    /** 가족 이름 바꾸기(#67) */
    FAMILY_RENAME("familyRename"),

    /** 콩이 프로필(G3, #66) */
    PET_PROFILE("petProfile"),

    /** 별이 된 아이들(G7, #66) */
    STAR_PETS("starPets"),

    // 설정 (#36). 가족 탭 위에 쌓아 연다

    /** G1-Settings */
    SETTINGS("settings"),

    /** G4-MyProfile */
    MY_PROFILE("myProfile"),

    /** 콩이네의 G5-NextLeader */
    NEXT_LEADER("nextLeader"),

    /** G6-Withdraw. `yakFillSample`이면 체크해 둔다 */
    WITHDRAW("withdraw"),
    ;

    /** 가족 탭에서 시작하는 화면 */
    val opensFamilyTab: Boolean
        get() =
            this in
                setOf(
                    FAMILY,
                    FAMILY_NEW,
                    MEMBER_MENU,
                    FAMILY_RENAME,
                    BLOCKED,
                    PET_PROFILE,
                    STAR_PETS,
                    SETTINGS,
                    MY_PROFILE,
                    NEXT_LEADER,
                    WITHDRAW,
                )

    /** 기록 탭에서 시작하는 화면 */
    val opensHistoryTab: Boolean
        get() = this == HISTORY || this == HISTORY_PET

    companion object {
        fun of(value: String?): LaunchScreen? = entries.firstOrNull { it.value == value }
    }
}

/** 디버그 빌드의 `yakDialog`. 화면을 연 뒤 띄울 다이얼로그(Z3)다. */
enum class LaunchDialog(
    val value: String,
) {
    KICK("kick"),
    UNBAN("unban"),
    NEW_CODE("newCode"),
    DELETE_FAMILY("deleteFamily"),
    ;

    companion object {
        fun of(value: String?): LaunchDialog? = entries.firstOrNull { it.value == value }
    }
}

/** 갤러리의 `상황` 쪽과 `yakSituation`이 일으키는 상황(#39 AC-12). iOS `DebugSituation`과 같다. */
enum class DebugSituation(
    val value: String,
    val title: String,
) {
    OFFLINE("offline", "오프라인"),
    SERVER_ERROR("serverError", "서버 오류"),
    SESSION_EXPIRED("sessionExpired", "로그인 만료 (401)"),
    FORCE_UPDATE("forceUpdate", "강제 업데이트"),
    TERMS_CHANGED("termsChanged", "약관 변경"),
    PERMISSION_SHEET("permissionSheet", "알림 권한 시트"),
    NOTIFICATIONS_OFF("notificationsOff", "알림 꺼짐"),
    ;

    companion object {
        fun of(value: String?): DebugSituation? = entries.firstOrNull { it.value == value }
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
    /** 시안처럼 채워 연다: 약관 모두 체크, 구름 아이콘과 닉네임 `태풍`, 가족 이름 콩이네, 반려동물 콩이, 코드 `KG4A2` */
    val fillsDesignSample: Boolean = false,
    /** 가입 프로필의 닉네임 칸에 넣어 연다. 오류 상태를 스크린샷으로 보려고 쓴다 */
    val sampleNickname: String? = null,
    /** 목의 지금 회원(`sister`, `mom`, `dad`). 없으면 태풍이다 */
    val member: String? = null,
    /** 목의 요청이 모두 5xx로 실패한다. 저장 실패 다이얼로그를 스크린샷으로 보려고 쓴다 */
    val failsRequests: Boolean = false,
    /** 화면을 연 뒤 띄울 다이얼로그 */
    val dialog: LaunchDialog? = null,
    /** 목의 오늘 복용의 시작 상태(#21). 정하면 그 시나리오의 시각에서 흘러가는 시계로 연다 */
    val scenario: MockScenario? = null,
    /** 오늘의 이 시각(`HH:mm`, 서울)에서 흘러가는 시계로 연다. 경계 시각의 다시 불러오기를 보려고 쓴다 */
    val startTime: LocalTime? = null,
    /** 화면을 연 뒤 일으킬 상황 */
    val situation: DebugSituation? = null,
) {
    /** 앱의 시계. 시나리오나 시작 시각이 있으면 오늘(서울) 그 시각에서 흘러가는 시계다. */
    fun clock(base: Clock): Clock {
        val time = startTime ?: scenario?.startTime ?: return base
        return ShiftedClock(FamilyCalendar.instant(FamilyCalendar.date(base.instant()), time), base)
    }

    /** 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "LaunchOptions(session=$session, screen=$screen)"

    /** 인텐트 추가 값의 이름. `adb shell am start ... --es yakScreen terms` */
    object Extras {
        const val SESSION = "yakSession"
        const val SOCIAL_SIGNED_UP = "yakSocialSignedUp"
        const val SCREEN = "yakScreen"
        const val FILL_SAMPLE = "yakFillSample"
        const val NICKNAME = "yakNickname"
        const val MEMBER = "yakMember"
        const val FAIL = "yakFail"
        const val DIALOG = "yakDialog"
        const val SCENARIO = "yakScenario"
        const val NOW = "yakNow"
        const val SITUATION = "yakSituation"
    }
}

/** 이번 실행의 [LaunchOptions]. `MainActivity`가 처음 만들어질 때 인텐트에서 한 번 넣는다. */
@Singleton
class LaunchOptionsStore
    @Inject
    constructor() {
        var options: LaunchOptions = LaunchOptions()
    }
