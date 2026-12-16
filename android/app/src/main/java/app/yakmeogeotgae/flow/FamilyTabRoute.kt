package app.yakmeogeotgae.flow

import kotlinx.serialization.Serializable

/**
 * 가족 탭에서 쌓는 화면(#35). iOS `FamilyTabRoute`(`blocked`, `petRegister`)에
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
}

/** 뷰모델이 정한 가족 탭의 이동. `FamilyTabHost`가 받는다. */
sealed interface FamilyTabNavRequest {
    /** 반려동물 등록이 끝났다. 맨 위가 반려동물 등록일 때만 꺼낸다 */
    data object PetRegistered : FamilyTabNavRequest

    /** 내보낸 사람이 403을 받았다. 맨 위가 내보낸 사람일 때만 꺼낸다 */
    data object BlockedForbidden : FamilyTabNavRequest
}
