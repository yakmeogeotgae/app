package app.yakmeogeotgae.core.data.family

import app.yakmeogeotgae.core.domain.model.Family

/** 가족 바꾸기 시트(B7)의 한 줄. 반려동물 수에 별로 보낸 반려동물은 없다(PET-10). */
data class FamilySummary(
    val family: Family,
    val memberCount: Int,
    val petCount: Int,
    val isLeader: Boolean,
) {
    val id: String
        get() = family.id
}
