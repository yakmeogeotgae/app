import Foundation
import Testing
@testable import YakCore

struct MockApiClientFamilyTabTests {
    private typealias ID = MockData.ID
    private typealias Code = MockData.Code

    private func api(member: String = ID.taepung, now: Date = DesignTime.now) -> MockApiClient {
        MockApiClient(clock: FixedClock(now), currentMemberId: member)
    }

    // MARK: - 구성원

    @Test("콩이네 구성원은 가족장 태풍이 표시되고 아빠는 14일 전에 참여했다 [#33 AC-11·AC-13, FAM-20]")
    func members() async throws {
        let members = try await api().members(familyId: ID.family)

        #expect(members.map(\.nickname) == ["태풍", "누나", "엄마", "아빠"])
        #expect(members.map(\.icon) == ["cloud", "sun", "flower", "leaf"])
        #expect(members.map(\.leader) == [true, false, false, false])
        let dad = try #require(members.last)
        #expect(dad.joinedAt == LocalDate(DesignTime.now).adding(days: -14).at(LocalTime(hour: 10, minute: 0)))
    }

    @Test("구성원이 아니면 구성원 목록이 404다 [백엔드 spec 59 AC-3]")
    func membersOfOtherFamily() async {
        await #expect(throws: ApiError.notFound) { try await api().members(familyId: ID.parents) }
    }

    // MARK: - 초대 코드

    @Test("만료된 코드는 nil이다 [#33 AC-5, 백엔드 spec 89 AC-2]")
    func expiredInviteIsNil() async throws {
        let api = api(member: ID.mom)

        #expect(try await api.invite(familyId: ID.studio) == nil)
    }

    @Test("가족장이 아니면 초대 코드를 보거나 만들 때 403이다 [#33 AC-10, FAM-9]")
    func inviteIsLeaderOnly() async {
        let api = api(member: ID.mom)

        await #expect(throws: ApiError.forbidden) { try await api.invite(familyId: ID.family) }
        await #expect(throws: ApiError.forbidden) { try await api.createInvite(familyId: ID.family) }
    }

    @Test("새 코드는 영문 대문자와 숫자 6자리이고 24시간 뒤에 만료되며 이전 코드는 쓸 수 없다 [#33 AC-6·AC-9, FAM-5, FAM-11, FAM-12]")
    func createInvite() async throws {
        let leader = api()

        let invite = try await leader.createInvite(familyId: ID.family)

        #expect(invite.code.count == 6)
        #expect(invite.code.allSatisfy { ("A" ... "Z").contains($0) || ("0" ... "9").contains($0) })
        #expect(invite.code != Code.kongine)
        #expect(invite.expiresAt == DesignTime.now.addingTimeInterval(24 * 3600))
        #expect(try await leader.invite(familyId: ID.family) == invite)
        await leader.switchMember(to: ID.dad)
        await #expect(throws: ApiError.notFound) { try await leader.checkInvite(code: Code.kongine) }
    }

    // MARK: - 내보내기

    @Test("가족장이 아빠를 내보내면 구성원에서 빠지고 차단과 안내가 남는다 [#33 AC-15, FAM-14, NOTI-6]")
    func removeMember() async throws {
        let api = api()

        try await api.removeMember(familyId: ID.family, memberId: ID.dad)

        #expect(try await api.members(familyId: ID.family).map(\.id) == [ID.taepung, ID.sister, ID.mom])
        let bans = try await api.bans(familyId: ID.family)
        #expect(bans.map(\.id) == [ID.minsu, ID.dad])
        #expect(bans.last?.bannedAt == DesignTime.now)
        await api.switchMember(to: ID.dad)
        #expect(try await api.removalNotices().map(\.familyName) == ["콩이네"])
    }

    @Test("가족장이 자신을 내보내면 409, 구성원이 아닌 사람은 404, 가족장이 아니면 403이다 [#33 AC-16, FAM-14, 백엔드 spec 62 AC-2~AC-4]")
    func removeMemberRejections() async {
        await #expect(throws: ApiError.conflict(.stale)) {
            try await api().removeMember(familyId: ID.family, memberId: ID.taepung)
        }
        await #expect(throws: ApiError.notFound) {
            try await api().removeMember(familyId: ID.family, memberId: ID.minsu)
        }
        await #expect(throws: ApiError.forbidden) {
            try await api(member: ID.mom).removeMember(familyId: ID.family, memberId: ID.dad)
        }
    }

    // MARK: - 내보낸 사람

    @Test("콩이네에서 내보낸 사람은 3일 전에 내보낸 민수다 [#33 AC-21, G8, FAM-20]")
    func bans() async throws {
        let bans = try await api().bans(familyId: ID.family)

        #expect(bans.map(\.nickname) == ["민수"])
        #expect(bans.map(\.icon) == ["star"])
        #expect(bans.first?.bannedAt == LocalDate(DesignTime.now).adding(days: -3).at(LocalTime(hour: 10, minute: 0)))
    }

    @Test("차단을 풀면 목록에서 빠지고 코드로 다시 참여할 수 있다. 다시 풀면 404다 [#33 AC-22, FAM-15, 백엔드 spec 62 AC-9·AC-10]")
    func unban() async throws {
        let api = api()

        try await api.unban(familyId: ID.family, memberId: ID.minsu)

        #expect(try await api.bans(familyId: ID.family).isEmpty)
        await #expect(throws: ApiError.notFound) { try await api.unban(familyId: ID.family, memberId: ID.minsu) }
        await api.switchMember(to: ID.minsu)
        #expect(try await api.checkInvite(code: Code.kongine).joined == false)
    }

    @Test("가족장이 아니면 내보낸 사람을 보거나 풀 때 403이다 [#33 AC-10, FAM-9, FAM-20]")
    func bansAreLeaderOnly() async {
        let api = api(member: ID.mom)

        await #expect(throws: ApiError.forbidden) { try await api.bans(familyId: ID.family) }
        await #expect(throws: ApiError.forbidden) { try await api.unban(familyId: ID.family, memberId: ID.minsu) }
    }

    // MARK: - 다른 가족의 약과 처방

    @Test("콩이네가 아닌 가족의 약과 처방은 빈 목록이다 [#33 AC-17]")
    func otherFamilyHasNoPrescriptions() async throws {
        let api = api()

        #expect(try await api.prescriptions(familyId: ID.studio).isEmpty)
        #expect(try await api.medications(familyId: ID.studio).isEmpty)
    }

    // MARK: - 디버그

    @Test("새 가족 상태는 태풍 혼자, 반려동물 없음, 코드 없음이다 [#33 AC-5·AC-18, App-5-FamilyNew]")
    func freshFamily() async throws {
        let api = api()

        await api.simulateFreshFamily()

        #expect(try await api.members(familyId: ID.family).map(\.id) == [ID.taepung])
        #expect(try await api.pets(familyId: ID.family).isEmpty)
        #expect(try await api.invite(familyId: ID.family) == nil)
    }
}
