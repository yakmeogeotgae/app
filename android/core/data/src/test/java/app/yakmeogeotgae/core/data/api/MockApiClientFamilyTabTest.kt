package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.MockData.Code
import app.yakmeogeotgae.core.data.api.MockData.ID
import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.MutableClock
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.domain.model.BannedMember
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** 가족 탭의 목 API. iOS `MockApiClientFamilyTabTests`와 같다. */
class MockApiClientFamilyTabTest {
    private val clock = MutableClock(DesignTime.now)

    private fun api(member: String = ID.TAEPUNG) = MockApiClient(clock = clock, currentMemberId = member)

    private fun daysAgoAt10(days: Long) = FamilyCalendar.instant(DesignTime.day.minusDays(days), LocalTime.of(10, 0))

    // 구성원

    @Test
    fun `콩이네 구성원은 가족장 태풍이 표시되고 아빠는 14일 전에 참여했다 (#35 AC-11·AC-13, FAM-20)`() =
        runTest {
            val members = api().members(ID.FAMILY)

            assertEquals(listOf("태풍", "누나", "엄마", "아빠"), members.map { it.nickname })
            assertEquals(listOf("cloud", "sun", "flower", "leaf"), members.map { it.icon })
            assertEquals(listOf(true, false, false, false), members.map { it.leader })
            assertEquals(daysAgoAt10(14), members.last().joinedAt)
        }

    @Test
    fun `구성원이 아니면 구성원 목록이 404다 (백엔드 spec 59 AC-3)`() =
        runTest {
            expectError(ApiError.NotFound) { api().members(ID.PARENTS) }
        }

    // 초대 코드

    @Test
    fun `만료된 코드는 null이다 (#35 AC-5, 백엔드 spec 89 AC-2)`() =
        runTest {
            assertNull(api(ID.MOM).invite(ID.STUDIO))
        }

    @Test
    fun `가족장이 아니면 초대 코드를 보거나 만들 때 403이다 (#35 AC-10, FAM-9)`() =
        runTest {
            val api = api(ID.MOM)

            expectError(ApiError.Forbidden) { api.invite(ID.FAMILY) }
            expectError(ApiError.Forbidden) { api.createInvite(ID.FAMILY) }
        }

    @Test
    fun `새 코드는 영문 대문자와 숫자 6자리이고 24시간 뒤에 만료되며 이전 코드는 쓸 수 없다 (#35 AC-6·AC-9, FAM-5, FAM-11, FAM-12)`() =
        runTest {
            val leader = api()

            val invite = leader.createInvite(ID.FAMILY)

            assertTrue(Regex("[A-Z0-9]{6}").matches(invite.code))
            assertNotEquals(Code.KONGINE, invite.code)
            assertEquals(DesignTime.now.plusSeconds(24 * 3600L), invite.expiresAt)
            assertEquals(invite, leader.invite(ID.FAMILY))
            leader.switchMember(ID.DAD)
            expectError(ApiError.NotFound) { leader.checkInvite(Code.KONGINE) }
        }

    // 내보내기

    @Test
    fun `가족장이 아빠를 내보내면 구성원에서 빠지고 차단과 안내가 남는다 (#35 AC-15, FAM-14, NOTI-6)`() =
        runTest {
            val api = api()

            api.removeMember(ID.FAMILY, ID.DAD)

            assertEquals(listOf(ID.TAEPUNG, ID.SISTER, ID.MOM), api.members(ID.FAMILY).map { it.id })
            val bans = api.bans(ID.FAMILY)
            assertEquals(listOf(ID.MINSU, ID.DAD), bans.map { it.id })
            assertEquals(DesignTime.now, bans.last().bannedAt)
            api.switchMember(ID.DAD)
            assertEquals(listOf("콩이네"), api.removalNotices().map { it.familyName })
        }

    @Test
    fun `가족장이 자신을 내보내면 409다 (#35 AC-16, 백엔드 spec 62 AC-2)`() =
        runTest {
            expectError(ApiError.Conflict(ApiConflict.Stale)) { api().removeMember(ID.FAMILY, ID.TAEPUNG) }
        }

    @Test
    fun `구성원이 아닌 사람을 내보내면 404다 (#35 AC-16, 백엔드 spec 62 AC-3)`() =
        runTest {
            expectError(ApiError.NotFound) { api().removeMember(ID.FAMILY, ID.MINSU) }
        }

    @Test
    fun `가족장이 아니면 내보낼 때 403이다 (#35 AC-16, FAM-9, 백엔드 spec 62 AC-4)`() =
        runTest {
            expectError(ApiError.Forbidden) { api(ID.MOM).removeMember(ID.FAMILY, ID.DAD) }
        }

    // 내보낸 사람

    @Test
    fun `콩이네에서 내보낸 사람은 3일 전에 내보낸 민수다 (#35 AC-21, G8, FAM-20)`() =
        runTest {
            val bans = api().bans(ID.FAMILY)

            assertEquals(listOf(BannedMember(ID.MINSU, "민수", "star", daysAgoAt10(3))), bans)
        }

    @Test
    fun `차단을 풀면 목록에서 빠지고 코드로 다시 참여할 수 있다 (#35 AC-22, FAM-15, 백엔드 spec 62 AC-9)`() =
        runTest {
            val api = api()

            api.unban(ID.FAMILY, ID.MINSU)

            assertTrue(api.bans(ID.FAMILY).isEmpty())
            api.switchMember(ID.MINSU)
            assertFalse(api.checkInvite(Code.KONGINE).joined)
        }

    @Test
    fun `차단되지 않은 사람의 차단을 풀면 404다 (백엔드 spec 62 AC-10)`() =
        runTest {
            val api = api()
            api.unban(ID.FAMILY, ID.MINSU)

            expectError(ApiError.NotFound) { api.unban(ID.FAMILY, ID.MINSU) }
        }

    @Test
    fun `가족장이 아니면 내보낸 사람을 보거나 풀 때 403이다 (#35 AC-10, FAM-9, FAM-20)`() =
        runTest {
            val api = api(ID.MOM)

            expectError(ApiError.Forbidden) { api.bans(ID.FAMILY) }
            expectError(ApiError.Forbidden) { api.unban(ID.FAMILY, ID.MINSU) }
        }

    // 다른 가족의 약과 처방

    @Test
    fun `콩이네가 아닌 가족의 약과 처방은 빈 목록이다 (#35 AC-17)`() =
        runTest {
            val api = api()

            assertTrue(api.prescriptions(ID.STUDIO).isEmpty())
            assertTrue(api.medications(ID.STUDIO).isEmpty())
        }

    // 디버그

    @Test
    fun `새 가족 상태는 태풍 혼자, 반려동물 없음, 코드 없음이다 (#35 AC-5·AC-18, App-5-FamilyNew)`() =
        runTest {
            val api = api()

            api.simulateFreshFamily()

            assertEquals(listOf(ID.TAEPUNG), api.members(ID.FAMILY).map { it.id })
            assertTrue(api.pets(ID.FAMILY).isEmpty())
            assertNull(api.invite(ID.FAMILY))
        }

    // 로그 (AC-25)

    @Test
    fun `구성원과 내보낸 사람의 문자열에 닉네임이 없다 (#35 AC-25)`() {
        val member = FamilyMember("m", nickname = "누나", icon = "sun", leader = false, joinedAt = null)
        val banned = BannedMember("m", nickname = "민수", icon = "star", bannedAt = null)

        assertFalse(member.toString().contains("누나"))
        assertFalse(banned.toString().contains("민수"))
    }
}
