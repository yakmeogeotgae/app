package app.yakmeogeotgae.core.data.family

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.core.domain.model.BannedMember
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.LocalDate

/** 초대 코드를 확인한 결과(FAM-13, FAM-14, FAM-21). */
sealed interface InviteCheckOutcome {
    /** 참여하지 않은 가족. 참여 확인 화면으로 간다 */
    data class Found(
        val check: InviteCheck,
    ) : InviteCheckOutcome

    /** 이미 참여한 가족. 그 가족으로 바꾼다 */
    data class AlreadyJoined(
        val family: Family,
    ) : InviteCheckOutcome

    /** 없거나 만료되거나 다시 발급 전의 코드(404) */
    data object InvalidCode : InviteCheckOutcome

    /** 그 가족에서 차단됨(403) */
    data object Banned : InviteCheckOutcome

    /** 여러 번 틀려 [until]까지 막힘(429) */
    data class Limited(
        val until: Instant,
    ) : InviteCheckOutcome
}

/** 초대 코드로 참여한 결과. */
sealed interface JoinOutcome {
    data class Joined(
        val family: Family,
    ) : JoinOutcome

    data object InvalidCode : JoinOutcome

    data object Banned : JoinOutcome

    data class Limited(
        val until: Instant,
    ) : JoinOutcome
}

/**
 * 가족 목록, 지금 가족, 만들기, 참여, 내보내짐 안내. 던지는 오류는 모두 [AppError]다(취소는 그대로 다시 던진다).
 * 지금 가족이 바뀌면 마지막으로 본 가족으로 저장한다(05-prompts 3-Android). iOS `FamilyRepository`와 같다.
 */
class FamilyRepository(
    private val api: ApiClient,
    private val lastFamilyStore: LastFamilyStore,
) {
    suspend fun families(): List<Family> = mapping { api.families() }

    /** 가족 바꾸기 시트의 줄. 반려동물 수에 별로 보낸 반려동물은 없다(B7, PET-10). */
    suspend fun summaries(): List<FamilySummary> {
        val me = mapping { api.me() }
        return families().map { family ->
            val pets = mapping { api.pets(family.id) }
            FamilySummary(
                family = family,
                memberCount = family.members.size,
                petCount = pets.count { it.starredAt == null },
                isLeader = family.leaderId == me.id,
            )
        }
    }

    /** 마지막으로 본 가족에 아직 속해 있으면 그 가족, 아니면 첫 가족이다. 고른 가족을 저장한다. 가족이 없으면 null이다. */
    suspend fun currentFamily(): Family? {
        val session = lastFamilyStore.generation
        val families = families()
        val lastId = lastFamilyStore.load()
        val family = families.firstOrNull { it.id == lastId } ?: families.firstOrNull() ?: return null
        select(family, session)
        return family
    }

    /** 지금 가족을 바꾼다(FAM-3). */
    suspend fun select(family: Family) {
        lastFamilyStore.save(family.id)
    }

    /** [session]은 요청을 시작할 때의 [LastFamilyStore.generation]이다. 그사이 로그아웃했으면 저장하지 않는다. */
    private suspend fun select(
        family: Family,
        session: Int,
    ) {
        if (lastFamilyStore.generation == session) select(family)
    }

    /** 가족을 만들고 지금 가족으로 한다(FAM-8, FAM-10). */
    suspend fun create(name: String): Family {
        val session = lastFamilyStore.generation
        val family = mapping { api.createFamily(NicknameRules.normalize(name)) }
        select(family, session)
        return family
    }

    suspend fun checkInvite(code: String): InviteCheckOutcome =
        try {
            val check = api.checkInvite(code)
            if (!check.joined) {
                InviteCheckOutcome.Found(check)
            } else {
                val family = api.families().firstOrNull { it.id == check.familyId } ?: throw AppError.NotFound
                InviteCheckOutcome.AlreadyJoined(family)
            }
        } catch (e: ApiError.NotFound) {
            InviteCheckOutcome.InvalidCode
        } catch (e: ApiError.FamilyBanned) {
            InviteCheckOutcome.Banned
        } catch (e: ApiError.InviteLimited) {
            InviteCheckOutcome.Limited(e.until)
        } catch (e: Exception) {
            throw AppError.from(e)
        }

    /** 참여하면 그 가족이 지금 가족이다(FAM-13). */
    suspend fun join(
        check: InviteCheck,
        code: String,
    ): JoinOutcome {
        val session = lastFamilyStore.generation
        val family =
            try {
                api.joinFamily(check.familyId, code)
            } catch (e: ApiError.NotFound) {
                return JoinOutcome.InvalidCode
            } catch (e: ApiError.FamilyBanned) {
                return JoinOutcome.Banned
            } catch (e: ApiError.InviteLimited) {
                return JoinOutcome.Limited(e.until)
            } catch (e: Exception) {
                throw AppError.from(e)
            }
        select(family, session)
        return JoinOutcome.Joined(family)
    }

    suspend fun removalNotices(): List<RemovalNotice> = mapping { api.removalNotices() }

    /** 이미 확인한 안내(404)는 확인한 것으로 본다. */
    suspend fun confirmRemoval(notice: RemovalNotice) {
        try {
            api.confirmRemovalNotice(notice.familyId)
        } catch (e: ApiError.NotFound) {
            return
        } catch (e: Exception) {
            throw AppError.from(e)
        }
    }

    // 가족 탭 (#35)

    /** 가족 탭 한 장. 가족장이 아니면 초대 코드와 내보낸 사람을 요청하지 않는다(FAM-9, 백엔드 spec 89·62). */
    suspend fun overview(
        familyId: String,
        today: LocalDate,
    ): FamilyOverview =
        mapping {
            // 서로 기다리지 않는 넷은 함께 보낸다. 하나가 실패하면 나머지는 취소된다.
            coroutineScope {
                val meRequest = async { api.me() }
                val membersRequest = async { api.members(familyId) }
                val petsRequest = async { api.pets(familyId) }
                val prescriptionsRequest = async { api.prescriptions(familyId) }
                val me = meRequest.await()
                val members = membersRequest.await()
                val pets = petsRequest.await()
                val prescriptions = prescriptionsRequest.await()
                val isLeader = members.any { it.id == me.id && it.leader }
                val invite = if (isLeader) api.invite(familyId) else null
                val bannedCount = if (isLeader) api.bans(familyId).size else 0
                FamilyOverview(
                    meId = me.id,
                    members = members,
                    invite = invite,
                    bannedCount = bannedCount,
                    pets =
                        pets
                            .filter { it.starredAt == null }
                            .map { PetOverview(it, FamilyOverview.medicationCount(it.id, prescriptions, today)) },
                    starredCount = pets.count { it.starredAt != null },
                )
            }
        }

    /** 새 초대 코드. 이전 코드는 쓸 수 없다(FAM-12). */
    suspend fun createInvite(familyId: String): Invite = mapping { api.createInvite(familyId) }

    /** 구성원을 내보내고 차단한다(FAM-14). */
    suspend fun remove(
        familyId: String,
        memberId: String,
    ) = mapping { api.removeMember(familyId, memberId) }

    suspend fun bans(familyId: String): List<BannedMember> = mapping { api.bans(familyId) }

    /** 차단을 푼다(FAM-15). */
    suspend fun unban(
        familyId: String,
        memberId: String,
    ) = mapping { api.unban(familyId, memberId) }

    /** 가족 이름을 바꾼다(FAM-10). */
    suspend fun rename(
        familyId: String,
        name: String,
    ): Family = mapping { api.renameFamily(familyId, NicknameRules.normalize(name)) }

    /** 가족을 삭제한다(FAM-16). 이미 없는 가족(404)은 삭제한 것으로 본다. */
    suspend fun delete(familyId: String) {
        try {
            api.deleteFamily(familyId)
        } catch (e: ApiError.NotFound) {
            return
        } catch (e: Exception) {
            throw AppError.from(e)
        }
    }

    private suspend fun <T> mapping(block: suspend () -> T): T =
        try {
            block()
        } catch (e: Exception) {
            throw AppError.from(e)
        }
}
