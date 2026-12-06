import Foundation
import Testing
@testable import YakCore

struct MockApiClientAccountTests {
    private typealias ID = MockData.ID

    private func api(member: String = ID.taepung) -> MockApiClient {
        MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: member)
    }

    // MARK: - 내 정보 변경

    @Test("닉네임과 아이콘을 바꾸면 정리한 닉네임을 저장하고 구성원 목록에도 새 값이 보인다 [#34 AC-11, MEM-7, MEM-10, MEM-11]")
    func updateProfile() async throws {
        let api = api()

        let member = try await api.updateProfile(nickname: "  콩이   형  ", icon: "star")

        #expect(member == Member(id: ID.taepung, nickname: "콩이 형", icon: "star"))
        #expect(try await api.me() == member)
        let me = try await api.members(familyId: ID.family).first { $0.id == ID.taepung }
        #expect(me?.nickname == "콩이 형")
        #expect(me?.icon == "star")
    }

    @Test(
        "닉네임이 규칙 밖이거나 아이콘이 준비된 것이 아니면 400이고 값은 그대로다 [#34 AC-9, MEM-7, MEM-8, MEM-11, 백엔드 spec 18 AC-5~AC-7]",
        arguments: [("   ", "cloud"), (String(repeating: "가", count: 31), "cloud"), ("누나!", "cloud"), ("태풍", "rocket")]
    )
    func updateProfileRejects(nickname: String, icon: String) async throws {
        let api = api()

        await #expect(throws: ApiError.badRequest) { try await api.updateProfile(nickname: nickname, icon: icon) }
        #expect(try await api.me() == Member(id: ID.taepung, nickname: "태풍", icon: "cloud"))
    }

    @Test("30자 닉네임은 받는다 [#34 AC-9, MEM-7 경계]")
    func updateProfileAcceptsThirty() async throws {
        let nickname = String(repeating: "가", count: 30)

        #expect(try await api().updateProfile(nickname: nickname, icon: "cloud").nickname == nickname)
    }

    // MARK: - 탈퇴

    @Test("구성원이 있는 가족의 다음 가족장을 담지 않으면 409다 [#34 AC-26, FAM-22, 백엔드 spec 65 AC-5]")
    func withdrawWithoutNextLeader() async throws {
        let api = api()

        await #expect(throws: ApiError.nextLeaderRequired) { try await api.withdraw(nextLeaders: []) }
        #expect(try await api.me().id == ID.taepung)
    }

    @Test(
        "다음 가족장이 자신이거나 그 가족의 구성원이 아니면 409다 [#34 AC-26, FAM-22, 백엔드 spec 65 AC-5]",
        arguments: [ID.taepung, ID.minsu, "member-unknown"]
    )
    func withdrawWithWrongNextLeader(memberId: String) async {
        let api = api()

        await #expect(throws: ApiError.nextLeaderRequired) {
            try await api.withdraw(nextLeaders: [NextLeader(familyId: ID.family, memberId: memberId)])
        }
    }

    @Test("가족장이 다음 가족장을 담아 탈퇴하면 그 구성원이 가족장이 되고 나는 빠진다 [#34 AC-25, FAM-22, 백엔드 spec 65 AC-3·AC-1]")
    func withdrawAsLeader() async throws {
        let api = api()

        try await api.withdraw(nextLeaders: [NextLeader(familyId: ID.family, memberId: ID.sister)])

        await api.switchMember(to: ID.sister)
        let kongine = try #require(try await api.families().first { $0.id == ID.family })
        #expect(kongine.leaderId == ID.sister)
        #expect(!kongine.members.contains { $0.id == ID.taepung })
        await api.switchMember(to: ID.mom)
        let studio = try #require(try await api.families().first { $0.id == ID.studio })
        #expect(studio.leaderId == ID.mom)
        #expect(!studio.members.contains { $0.id == ID.taepung })
    }

    @Test("혼자인 가족의 가족장이 탈퇴하면 그 가족이 없어진다 [#34 AC-17, FAM-22, 백엔드 spec 65 AC-2]")
    func withdrawDeletesSoloFamily() async throws {
        let api = api(member: ID.dad)

        try await api.withdraw(nextLeaders: [NextLeader(familyId: ID.family, memberId: ID.taepung)])

        await api.switchMember(to: ID.taepung)
        #expect(try await api.families().allSatisfy { $0.id != ID.parents })
    }

    @Test("가족장이 아닌 회원은 다음 가족장 없이 탈퇴한다 [#34 AC-17, MEM-14]")
    func withdrawAsMember() async throws {
        let api = api(member: ID.sister)

        try await api.withdraw(nextLeaders: [])

        await api.switchMember(to: ID.taepung)
        let kongine = try #require(try await api.families().first { $0.id == ID.family })
        #expect(!kongine.members.contains { $0.id == ID.sister })
    }

    @Test("탈퇴한 뒤 내 정보는 401, 내 정보 변경과 탈퇴는 404다 [#34 AC-26, 백엔드 spec 20 AC-5]")
    func requestsAfterWithdrawal() async throws {
        let api = api(member: ID.sister)
        try await api.withdraw(nextLeaders: [])

        await #expect(throws: ApiError.unauthorized) { try await api.me() }
        await #expect(throws: ApiError.notFound) { try await api.updateProfile(nickname: "누나", icon: "sun") }
        await #expect(throws: ApiError.notFound) { try await api.withdraw(nextLeaders: []) }
    }

    @Test("오프라인이면 탈퇴와 내 정보 변경이 그 오류를 던진다 [#34 AC-12·AC-26]")
    func simulatedFailure() async {
        let api = api()
        await api.simulateFailure(URLError(.notConnectedToInternet))

        await #expect(throws: URLError.self) { try await api.updateProfile(nickname: "태풍", icon: "star") }
        await #expect(throws: URLError.self) { try await api.withdraw(nextLeaders: []) }
    }
}
