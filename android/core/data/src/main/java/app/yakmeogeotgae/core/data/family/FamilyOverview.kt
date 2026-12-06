package app.yakmeogeotgae.core.data.family

import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.Prescription
import java.time.LocalDate

/** 가족 탭의 반려동물 한 줄(App-5-Family). iOS `PetOverview`와 같다. */
data class PetOverview(
    val pet: Pet,
    /** 끝나지 않은 처방 수(spec #33 "AI가 정한 것") */
    val medicationCount: Int,
) {
    val id: String
        get() = pet.id
}

/**
 * 가족 탭 한 장(App-5-Family). 초대 코드와 내보낸 사람은 가족장만 받는다(FAM-9, FAM-20). iOS `FamilyOverview`와 같다.
 * [members]는 가족장이 첫 줄이고 나머지는 서버 순서다.
 */
class FamilyOverview(
    val meId: String,
    members: List<FamilyMember>,
    /** 쓸 수 있는 코드. 가족장이 아니면 null이다 */
    val invite: Invite?,
    /** 내보낸 사람 수. 가족장이 아니면 0이다 */
    val bannedCount: Int,
    /** 별로 보내지 않은 반려동물(PET-10) */
    val pets: List<PetOverview>,
    val starredCount: Int,
) {
    val members: List<FamilyMember> = members.filter { it.leader } + members.filterNot { it.leader }
    val isLeader: Boolean = members.any { it.leader && it.id == meId }
    val leaderNickname: String? = members.firstOrNull { it.leader }?.nickname

    /** 같은 내용에서 일부만 바꾼 한 장. 낙관적 반영에 쓴다. */
    fun copy(
        members: List<FamilyMember> = this.members,
        invite: Invite? = this.invite,
        bannedCount: Int = this.bannedCount,
    ): FamilyOverview = FamilyOverview(meId, members, invite, bannedCount, pets, starredCount)

    override fun equals(other: Any?): Boolean =
        other is FamilyOverview &&
            meId == other.meId &&
            members == other.members &&
            invite == other.invite &&
            bannedCount == other.bannedCount &&
            pets == other.pets &&
            starredCount == other.starredCount

    override fun hashCode(): Int = listOf(meId, members, invite, bannedCount, pets, starredCount).hashCode()

    /** 닉네임과 반려동물 이름을 로그에 남기지 않는다(architecture.md 보안의 기본). */
    override fun toString(): String = "FamilyOverview(members=${members.size}, pets=${pets.size}, leader=$isLeader)"

    companion object {
        /** 그 반려동물의 처방 중 `endedAt`이 없고, 끝나는 날이 없거나 오늘(가족 시간대)이나 그 뒤인 것의 수. */
        fun medicationCount(
            petId: String,
            prescriptions: List<Prescription>,
            today: LocalDate,
        ): Int =
            prescriptions.count { rx ->
                rx.petId == petId && rx.endedAt == null && (rx.endDate?.let { it >= today } ?: true)
            }
    }
}
