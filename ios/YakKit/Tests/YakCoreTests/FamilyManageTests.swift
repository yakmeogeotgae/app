import Foundation
import Testing
@testable import YakCore

struct FamilyManageTests {
    private typealias ID = MockData.ID
    private typealias Code = MockData.Code

    private func api(member: String = ID.taepung) -> MockApiClient {
        MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: member)
    }

    private func repository(_ api: MockApiClient) -> FamilyRepository {
        FamilyRepository(api: api, lastFamilyStore: InMemoryLastFamilyStore())
    }

    @Test("가족장이 이름을 바꾸면 띄어쓰기를 줄여 저장하고 가족 목록에 새 이름이 보인다 [#65 AC-3, FAM-10]")
    func rename() async throws {
        let api = api()

        let renamed = try await repository(api).rename(familyId: ID.family, name: "  콩이  본가 ")

        #expect(renamed.name == "콩이 본가")
        #expect(try await api.families().first { $0.id == ID.family }?.name == "콩이 본가")
    }

    @Test("규칙에 맞지 않는 이름은 400이고 이름이 그대로다 [FAM-10, 백엔드 spec 64 AC-2]")
    func renameInvalid() async throws {
        let api = api()

        await #expect(throws: ApiError.badRequest) { try await api.renameFamily(familyId: ID.family, name: "콩이!") }
        #expect(try await api.families().first { $0.id == ID.family }?.name == "콩이네")
    }

    @Test("가족장이 아니면 이름 바꾸기와 삭제가 403이다 [#65 AC-4·AC-8, FAM-9]")
    func leaderOnly() async {
        let api = api(member: ID.mom)

        await #expect(throws: ApiError.forbidden) { try await api.renameFamily(familyId: ID.family, name: "본가") }
        await #expect(throws: ApiError.forbidden) { try await api.deleteFamily(familyId: ID.family) }
    }

    @Test("다른 구성원이 있으면 삭제가 409이고 가족이 남는다 [#65 AC-8, FAM-16]")
    func deleteWithMembers() async throws {
        let api = api()

        await #expect(throws: ApiError.conflict(.stale)) { try await api.deleteFamily(familyId: ID.family) }
        #expect(try await api.families().contains { $0.id == ID.family })
    }

    @Test("혼자인 가족을 삭제하면 목록에서 빠지고 초대 코드를 쓸 수 없다 [#65 AC-7, FAM-16]")
    func deleteAlone() async throws {
        let api = api()
        await api.simulateFreshFamily()
        let code = try await api.createInvite(familyId: ID.family).code

        try await repository(api).delete(familyId: ID.family)

        #expect(try await api.families().contains { $0.id == ID.family } == false)
        await #expect(throws: ApiError.notFound) { try await api.checkInvite(code: code) }
    }

    @Test("이미 삭제한 가족의 삭제는 성공으로 본다 [#65 AC-8]")
    func deleteGone() async throws {
        try await repository(api()).delete(familyId: "family-gone")
    }
}
