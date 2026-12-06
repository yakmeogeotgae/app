package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.api.support.DesignTime
import app.yakmeogeotgae.core.data.api.support.MutableClock
import app.yakmeogeotgae.core.data.api.support.expectError
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockApiClientFamilyTest {
    private val clock = MutableClock(DesignTime.now)

    private fun api(member: String = MockData.ID.TAEPUNG) = MockApiClient(clock = clock, currentMemberId = member)

    @Test
    fun `태풍은 콩이네와 자취방에 속하고 본가에는 속하지 않는다`() =
        runTest {
            val ids = api().families().map { it.id }

            assertEquals(listOf(MockData.ID.FAMILY, MockData.ID.STUDIO), ids)
        }

    @Test
    fun `가족 만들기는 줄인 이름으로 만들고 만든 회원이 가족장이다 (#20 AC-8, FAM-8)`() =
        runTest {
            val api = api()

            val family = api.createFamily("  우리   집 ")

            assertEquals("우리 집", family.name)
            assertEquals(MockData.ID.TAEPUNG, family.leaderId)
            assertEquals(listOf(MockData.ID.TAEPUNG), family.members.map { it.id })
            assertTrue(api.families().any { it.id == family.id })
        }

    @Test
    fun `규칙 밖의 가족 이름은 400이다 (FAM-10)`() =
        runTest {
            expectError(ApiError.BadRequest) { api().createFamily("우리집!") }
            expectError(ApiError.BadRequest) { api().createFamily("   ") }
        }

    @Test
    fun `코드 확인은 대소문자를 구분하지 않는다 (FAM-11)`() =
        runTest {
            val check = api().checkInvite("kg4a2p")

            assertEquals(InviteCheck(MockData.ID.PARENTS, "본가", joined = false), check)
        }

    @Test
    fun `이미 참여한 가족의 코드면 joined다 (FAM-13)`() =
        runTest {
            assertTrue(api().checkInvite(MockData.Code.KONGINE).joined)
        }

    @Test
    fun `없는 코드와 만료된 코드는 404다 (FAM-5, 백엔드 spec 61 AC-4)`() =
        runTest {
            val api = api()

            expectError(ApiError.NotFound) { api.checkInvite("ZZZZZZ") }
            expectError(ApiError.NotFound) { api.checkInvite(MockData.Code.STUDIO_EXPIRED) }
        }

    @Test
    fun `5번째 틀린 입력은 429이고 풀리는 시각은 10분 뒤다 (FAM-21, 백엔드 spec 63)`() =
        runTest {
            val api = api()
            repeat(4) { expectError(ApiError.NotFound) { api.checkInvite("ZZZZZZ") } }

            expectError(ApiError.InviteLimited(DesignTime.now.plusSeconds(600))) { api.checkInvite("ZZZZZZ") }
            // 막힌 동안은 맞는 코드도 거절한다
            expectError(ApiError.InviteLimited(DesignTime.now.plusSeconds(600))) { api.checkInvite(MockData.Code.PARENTS) }
            expectError(ApiError.InviteLimited(DesignTime.now.plusSeconds(600))) {
                api.joinFamily(MockData.ID.PARENTS, MockData.Code.PARENTS)
            }
        }

    @Test
    fun `풀리는 시각이 되면 다시 확인할 수 있다 (백엔드 spec 63 AC-6)`() =
        runTest {
            val api = api()
            repeat(4) { expectError(ApiError.NotFound) { api.checkInvite("ZZZZZZ") } }
            expectError(ApiError.InviteLimited(DesignTime.now.plusSeconds(600))) { api.checkInvite("ZZZZZZ") }

            clock.set(DesignTime.now.plusSeconds(600))

            assertEquals(MockData.ID.PARENTS, api.checkInvite(MockData.Code.PARENTS).familyId)
        }

    @Test
    fun `10분이 지난 틀린 입력은 세지 않는다 (FAM-21)`() =
        runTest {
            val api = api()
            repeat(4) { expectError(ApiError.NotFound) { api.checkInvite("ZZZZZZ") } }
            clock.set(DesignTime.now.plusSeconds(601))

            expectError(ApiError.NotFound) { api.checkInvite("ZZZZZZ") }
        }

    @Test
    fun `차단된 가족은 403이고 틀린 입력으로 세지 않는다 (FAM-14, 백엔드 spec 63 AC-10)`() =
        runTest {
            val api = api()
            api.simulateRemoval(MockData.ID.FAMILY)

            repeat(6) { expectError(ApiError.FamilyBanned) { api.checkInvite(MockData.Code.KONGINE) } }
            expectError(ApiError.FamilyBanned) { api.joinFamily(MockData.ID.FAMILY, MockData.Code.KONGINE) }
        }

    @Test
    fun `참여하면 그 가족의 구성원이 된다 (FAM-13)`() =
        runTest {
            val api = api()

            val family = api.joinFamily(MockData.ID.PARENTS, "kg4a2p")

            assertTrue(family.members.any { it.id == MockData.ID.TAEPUNG })
            assertTrue(api.families().any { it.id == MockData.ID.PARENTS })
        }

    @Test
    fun `참여의 틀린 코드는 404다`() =
        runTest {
            expectError(ApiError.NotFound) { api().joinFamily(MockData.ID.PARENTS, "ZZZZZZ") }
        }

    @Test
    fun `반려동물을 등록하면 그 가족의 반려동물이다 (PET-3, PET-4)`() =
        runTest {
            val api = api()

            val pet = api.registerPet(MockData.ID.FAMILY, PetSpecies.CAT, " 두부 ", "cat3")

            assertEquals("두부", pet.name)
            assertTrue(api.pets(MockData.ID.FAMILY).contains(pet))
        }

    @Test
    fun `영문 대소문자만 다른 같은 이름은 409다 (PET-8)`() =
        runTest {
            val api = api()
            api.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "Max", "dog1")

            expectError(ApiError.PetNameDuplicated) { api.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "max", "dog2") }
            expectError(ApiError.PetNameDuplicated) { api.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "콩이", "dog2") }
        }

    @Test
    fun `규칙 밖의 이름과 모르는 아이콘은 400이고 속하지 않은 가족은 404다`() =
        runTest {
            val api = api()

            expectError(ApiError.BadRequest) { api.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "콩이!", "dog1") }
            expectError(ApiError.BadRequest) { api.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "두부", "bird") }
            expectError(ApiError.NotFound) { api.registerPet(MockData.ID.PARENTS, PetSpecies.DOG, "두부", "dog1") }
        }

    @Test
    fun `내보내면 그 가족이 빠지고 안내가 남는다 (NOTI-6)`() =
        runTest {
            val api = api()

            api.simulateRemoval(MockData.ID.FAMILY)

            assertEquals(listOf(MockData.ID.STUDIO), api.families().map { it.id })
            assertEquals(listOf(RemovalNotice(MockData.ID.FAMILY, "콩이네")), api.removalNotices())
        }

    @Test
    fun `안내를 확인하면 사라지고 다시 확인하면 404다`() =
        runTest {
            val api = api()
            api.simulateRemoval(MockData.ID.FAMILY)

            api.confirmRemovalNotice(MockData.ID.FAMILY)

            assertEquals(emptyList<RemovalNotice>(), api.removalNotices())
            expectError(ApiError.NotFound) { api.confirmRemovalNotice(MockData.ID.FAMILY) }
        }

    @Test
    fun `실패를 정하면 가족 요청이 모두 그 오류다`() =
        runTest {
            val api = MockApiClient(clock = clock, failure = ApiError.Server)

            expectError(ApiError.Server) { api.createFamily("우리 집") }
            expectError(ApiError.Server) { api.checkInvite(MockData.Code.PARENTS) }
            expectError(ApiError.Server) { api.registerPet(MockData.ID.FAMILY, PetSpecies.DOG, "두부", "dog1") }
            expectError(ApiError.Server) { api.removalNotices() }
        }

    @Test
    fun `반려동물은 그 가족의 것만 준다`() =
        runTest {
            assertEquals(listOf("나비"), api().pets(MockData.ID.STUDIO).map { it.name })
        }
}
