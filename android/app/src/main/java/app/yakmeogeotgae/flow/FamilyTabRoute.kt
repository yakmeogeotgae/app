package app.yakmeogeotgae.flow

import app.yakmeogeotgae.core.domain.model.PetSpecies
import kotlinx.serialization.Serializable

/**
 * 가족 탭에서 쌓는 화면(#35, #66). iOS `FamilyTabRoute`에
 * Navigation Compose가 요구하는 시작 경로 [Tabs](탭 화면)를 더했다(spec #35 "AI가 정한 것").
 */
@Serializable
sealed interface FamilyTabRoute {
    @Serializable
    data object Tabs : FamilyTabRoute

    @Serializable
    data object Blocked : FamilyTabRoute

    @Serializable
    data object PetRegister : FamilyTabRoute

    /** 가족 이름 바꾸기(#67) */
    @Serializable
    data object Rename : FamilyTabRoute

    /** G3-PetProfile. 별이 된 아이의 프로필은 읽기만 한다(#64 AC-14) */
    @Serializable
    data class PetProfile(
        val petId: String,
        val readOnly: Boolean = false,
    ) : FamilyTabRoute

    /** G7-StarPets */
    @Serializable
    data object StarPets : FamilyTabRoute
}

/** 반려동물 프로필을 닫으며 띄울 안내 */
sealed interface PetExitNotice {
    /** `{이름}를 {강아지/고양이}별로 보냈어요` */
    data class Starred(
        val nameObject: String,
        val species: PetSpecies,
    ) : PetExitNotice {
        /** 이름을 로그에 남기지 않는다. */
        override fun toString(): String = "Starred(<redacted>)"
    }

    /** `이미 삭제된 반려동물이에요` */
    data object Gone : PetExitNotice
}

/** 뷰모델이 정한 가족 탭의 이동. `FamilyTabHost`가 받는다. */
sealed interface FamilyTabNavRequest {
    /** 반려동물 등록이 끝났다. 맨 위가 반려동물 등록일 때만 꺼낸다 */
    data object PetRegistered : FamilyTabNavRequest

    /** 누른 푸시를 연다(#43 AC-4). 쌓은 화면을 닫고 오늘 탭을 켠다 */
    data object ShowToday : FamilyTabNavRequest

    /** 이름을 바꿨거나 403을 받았다. 맨 위가 이름 바꾸기일 때만 꺼낸다 */
    data class RenameClosed(
        val familyId: String,
    ) : FamilyTabNavRequest

    /** 내보낸 사람이 403을 받았다. 맨 위가 내보낸 사람일 때만 꺼낸다 */
    data object BlockedForbidden : FamilyTabNavRequest

    /** 반려동물 프로필이 끝났다. [pop]이고 맨 위가 그 반려동물의 프로필일 때만 꺼내고, [notice]는 늘 띄운다(#66 AC-19) */
    data class PetProfileClosed(
        val petId: String,
        val pop: Boolean,
        val notice: PetExitNotice?,
    ) : FamilyTabNavRequest
}
