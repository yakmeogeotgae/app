package app.yakmeogeotgae.flow

import kotlinx.serialization.Serializable

/** 약 탭에서 쌓는 화면. 탭 바까지 덮는다. iOS `MedicationRoute`와 같다. */
@Serializable
sealed interface MedicationRoute {
    @Serializable
    data object Add : MedicationRoute

    @Serializable
    data class Edit(
        val medicationId: String,
    ) : MedicationRoute

    @Serializable
    data class Detail(
        val medicationId: String,
    ) : MedicationRoute

    @Serializable
    data class Prescribe(
        val medicationId: String,
    ) : MedicationRoute

    @Serializable
    data class EditPrescription(
        val prescriptionId: String,
    ) : MedicationRoute
}

/** 뷰모델이 정한 약 화면의 이동. 맨 위가 [from]일 때만 한다(그사이 뒤로 갔으면 옮기지 않는다). */
sealed interface MedicationNavRequest {
    val from: MedicationRoute

    /** 앞 화면으로 */
    data class Pop(
        override val from: MedicationRoute,
    ) : MedicationNavRequest

    /** [from]을 새 약의 상세로 바꾸고 걸기 화면을 연다 */
    data class OpenDetail(
        override val from: MedicationRoute,
        val medicationId: String,
    ) : MedicationNavRequest

    /** [from] 위에 [to]를 쌓는다 */
    data class Push(
        override val from: MedicationRoute,
        val to: MedicationRoute,
    ) : MedicationNavRequest

    /** [from]을 [to]로 바꾼다 */
    data class Replace(
        override val from: MedicationRoute,
        val to: MedicationRoute,
    ) : MedicationNavRequest

    /** 약 목록까지 돌아간다 */
    data class ToList(
        override val from: MedicationRoute,
    ) : MedicationNavRequest
}
