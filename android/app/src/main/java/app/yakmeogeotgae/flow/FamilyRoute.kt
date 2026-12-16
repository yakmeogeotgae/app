package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.domain.model.InviteCheck
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * 가족 시작 화면(B1)과 가족 바꾸기 시트(B7)에서 여는 흐름의 경로(04 6절). Navigation Compose의 타입 있는 경로다.
 * iOS는 가족 시작 화면이 경로의 뿌리라 `FamilyStart`가 없다. 반려동물 등록은 가족을 만든 뒤라 뒤로 갈 수 없어
 * 경로에 두지 않는다(`AppFlow.petSetupFamily`).
 */
@Serializable
sealed interface FamilyRoute {
    @Serializable
    data object FamilyStart : FamilyRoute

    @Serializable
    data object FamilyName : FamilyRoute

    @Serializable
    data object JoinCode : FamilyRoute

    @Serializable
    data class JoinConfirm(
        val familyId: String,
        val familyName: String,
        val joined: Boolean,
        val code: String,
    ) : FamilyRoute {
        val check: InviteCheck get() = InviteCheck(familyId, familyName, joined)

        /** 초대 코드와 가족 이름을 로그에 남기지 않는다(architecture.md 보안의 기본). */
        override fun toString(): String = "JoinConfirm(<redacted>)"

        companion object {
            fun of(
                check: InviteCheck,
                code: String,
            ) = JoinConfirm(check.familyId, check.familyName, check.joined, code)
        }
    }
}

/** 가족 흐름의 첫 화면. */
enum class FamilyEntry(
    val route: FamilyRoute,
) {
    CREATE(FamilyRoute.FamilyName),
    JOIN(FamilyRoute.JoinCode),
}

/** 초대 코드 화면이 보여 줄 거절(FAM-14, FAM-21). 참여 확인 화면에서 거절되면 초대 코드 화면으로 돌아와 보여 준다. */
sealed interface JoinRejection {
    data object InvalidCode : JoinRejection

    data object Banned : JoinRejection

    data class Limited(
        val until: Instant,
    ) : JoinRejection
}

/** 뷰모델이 정한 다음 화면. `FamilyHost`가 받아 `NavController`에 쌓는다. */
sealed interface FamilyNavRequest {
    data class ShowJoinConfirm(
        val route: FamilyRoute.JoinConfirm,
    ) : FamilyNavRequest

    /** 참여 확인에서 거절됐다. 초대 코드 화면까지 돌아간다 */
    data object BackToJoinCode : FamilyNavRequest
}

/** 탭 화면에 들어가며 보여 줄 토스트. 문구는 화면이 문자열 자원으로 만든다. */
sealed interface FamilyToast {
    /** `탈퇴했어요. 그동안 함께해 줘서 고마워요`. 로그인 화면이 보여 준다(AC-25) */
    data object Withdrawn : FamilyToast

    /** `{가족}에 참여했어요`(AC-28) */
    data class Joined(
        val familyName: String,
    ) : FamilyToast {
        override fun toString(): String = "Joined(<redacted>)"
    }
}
