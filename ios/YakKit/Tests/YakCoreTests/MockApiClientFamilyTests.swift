import Foundation
import Testing
@testable import YakCore

struct MockApiClientFamilyTests {
    private typealias ID = MockData.ID
    private typealias Code = MockData.Code

    // MARK: - 가족 목록과 만들기

    @Test("태풍은 콩이네와 자취방에 속하고 자취방의 가족장은 엄마다 [#18 AC-33, FAM-3]")
    func taepungFamilies() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let families = try await api.families()

        #expect(families.map(\.id) == [ID.family, ID.studio])
        #expect(families[1].leaderId == ID.mom)
        #expect(families[1].members.map(\.nickname) == ["엄마", "태풍"])
        #expect(try await api.pets(familyId: ID.studio).map(\.name) == ["나비"])
    }

    @Test("가족을 만들면 줄인 이름의 가족이 생기고 만든 회원이 가족장이자 구성원이다 [#18 AC-8, FAM-8, FAM-10]")
    func createFamily() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let family = try await api.createFamily(name: "  우리   가족  ")

        #expect(family.name == "우리 가족")
        #expect(family.leaderId == ID.taepung)
        #expect(family.members.map(\.id) == [ID.taepung])
        #expect(try await api.families().last == family)
    }

    @Test(
        "규칙에 맞지 않는 이름으로 가족을 만들면 400이다 [#18 AC-5·6·7, FAM-10]",
        arguments: ["", "   ", "우리!", String(repeating: "가", count: 31)]
    )
    func createFamilyRejectsName(name: String) async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.badRequest) { try await api.createFamily(name: name) }
    }

    @Test("이름 30자는 받는다 [#18 AC-6, FAM-10]")
    func createFamilyAccepts30() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let family = try await api.createFamily(name: String(repeating: "가", count: 30))

        #expect(family.name.count == 30)
    }

    // MARK: - 초대 코드 확인과 참여

    @Test("참여하지 않은 가족의 코드를 소문자로 확인하면 그 가족이고 joined가 false다 [#18 AC-24, FAM-11, FAM-13]")
    func checkLowercase() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let check = try await api.checkInvite(code: Code.parents.lowercased())

        #expect(check == InviteCheck(familyId: ID.parents, familyName: "본가", joined: false))
        #expect(try await api.families().map(\.id) == [ID.family, ID.studio])
    }

    @Test("이미 참여한 가족의 코드는 joined가 true다 [#18 AC-23, FAM-13]")
    func checkJoined() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let check = try await api.checkInvite(code: Code.kongine)

        #expect(check.joined)
        #expect(check.familyId == ID.family)
    }

    @Test("없는 코드와 만료된 코드는 404다 [#18 AC-21, FAM-5]", arguments: ["ZZZZZZ", Code.studioExpired])
    func checkInvalid(code: String) async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.notFound) { try await api.checkInvite(code: code) }
    }

    @Test("코드로 참여하면 구성원이 되고 지금 회원의 가족 목록에 보인다 [#18 AC-28, FAM-13]")
    func join() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let family = try await api.joinFamily(familyId: ID.parents, code: Code.parents)

        #expect(family.members.map(\.id) == [ID.dad, ID.taepung])
        #expect(try await api.families().map(\.id) == [ID.family, ID.studio, ID.parents])
    }

    @Test("다른 가족의 코드로 참여하면 404이고 구성원이 되지 않는다 [#18 AC-30, 백엔드 spec 61 AC-8]")
    func joinWithOtherFamilyCode() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.notFound) { try await api.joinFamily(familyId: ID.parents, code: Code.kongine) }
        #expect(try await api.families().map(\.id) == [ID.family, ID.studio])
    }

    @Test("차단된 가족의 코드는 확인과 참여 모두 403이고 틀린 입력으로 세지 않는다 [#18 AC-22, FAM-14, FAM-21]")
    func bannedIsNotCounted() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        await api.simulateRemoval(familyId: ID.parents)
        for _ in 0 ..< 4 {
            await #expect(throws: ApiError.notFound) { try await api.checkInvite(code: "ZZZZZZ") }
        }

        await #expect(throws: ApiError.familyBanned) { try await api.checkInvite(code: Code.parents) }
        await #expect(throws: ApiError.familyBanned) {
            try await api.joinFamily(familyId: ID.parents, code: Code.parents)
        }
        // 403 둘을 세지 않아 다음 틀린 입력이 다섯 번째다
        await #expect(throws: ApiError.inviteLimited(until: DesignTime.now.addingTimeInterval(600))) {
            try await api.checkInvite(code: "ZZZZZZ")
        }
    }

    // MARK: - 입력 제한 (FAM-21)

    @Test("네 번째까지 틀리면 404이고 다섯 번째에 429와 10분 뒤 풀리는 시각이다 [#18 AC-25, FAM-21, 백엔드 spec 63 AC-1·2]")
    func fifthFailureLimits() async throws {
        let clock = MutableClock(DesignTime.now)
        let api = MockApiClient(clock: clock)
        for _ in 0 ..< 4 {
            await #expect(throws: ApiError.notFound) { try await api.checkInvite(code: "ZZZZZZ") }
        }

        await #expect(throws: ApiError.inviteLimited(until: DesignTime.now.addingTimeInterval(600))) {
            try await api.checkInvite(code: "ZZZZZZ")
        }
    }

    @Test("걸린 동안에는 쓸 수 있는 코드도 429이고 풀리는 시각부터 다시 확인한다 [#18 AC-25, 백엔드 spec 63 AC-5·6]")
    func limitedUntilBoundary() async throws {
        let clock = MutableClock(DesignTime.now)
        let api = MockApiClient(clock: clock)
        for _ in 0 ..< 5 {
            _ = try? await api.checkInvite(code: "ZZZZZZ")
        }
        let until = DesignTime.now.addingTimeInterval(600)

        clock.set(until.addingTimeInterval(-1))
        await #expect(throws: ApiError.inviteLimited(until: until)) { try await api.checkInvite(code: Code.parents) }
        await #expect(throws: ApiError.inviteLimited(until: until)) {
            try await api.joinFamily(familyId: ID.parents, code: Code.parents)
        }
        clock.set(until)
        #expect(try await api.checkInvite(code: Code.parents).familyId == ID.parents)
    }

    @Test("첫 틀린 입력의 10분 뒤에는 그 입력을 세지 않는다 [#18 AC-25, 백엔드 spec 63 AC-3]", arguments: [
        (599.0, true), (600.0, false), (601.0, false),
    ])
    func windowBoundary(elapsed: TimeInterval, limited: Bool) async throws {
        let clock = MutableClock(DesignTime.now)
        let api = MockApiClient(clock: clock)
        _ = try? await api.checkInvite(code: "ZZZZZZ")
        clock.set(DesignTime.now.addingTimeInterval(1))
        for _ in 0 ..< 3 {
            _ = try? await api.checkInvite(code: "ZZZZZZ")
        }

        clock.set(DesignTime.now.addingTimeInterval(elapsed))
        let error = await #expect(throws: ApiError.self) { try await api.checkInvite(code: "ZZZZZZ") }

        #expect((error != .notFound) == limited)
    }

    @Test("확인과 참여의 틀린 입력을 합쳐 센다 [#18 AC-30, 백엔드 spec 63 AC-9]")
    func checkAndJoinCountTogether() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        for _ in 0 ..< 2 {
            _ = try? await api.checkInvite(code: "ZZZZZZ")
            _ = try? await api.joinFamily(familyId: ID.parents, code: "ZZZZZZ")
        }

        await #expect(throws: ApiError.inviteLimited(until: DesignTime.now.addingTimeInterval(600))) {
            try await api.joinFamily(familyId: ID.parents, code: "ZZZZZZ")
        }
    }

    // MARK: - 반려동물

    @Test("반려동물을 등록하면 줄인 이름으로 그 가족의 목록에 보인다 [#18 AC-14, PET-3, PET-4, PET-8]")
    func registerPet() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let pet = try await api.registerPet(familyId: ID.studio, species: .dog, name: " 두부 ", icon: "dog3")

        #expect(pet.name == "두부")
        #expect(pet.species == .dog)
        #expect(try await api.pets(familyId: ID.studio).map(\.name) == ["나비", "두부"])
    }

    @Test("같은 가족에 대소문자만 다른 같은 이름이나 별로 보낸 이름이 있으면 409다 [#18 AC-15, PET-8]", arguments: ["콩이", "초코"])
    func registerDuplicate(name: String) async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.petNameDuplicated) {
            try await api.registerPet(familyId: ID.family, species: .dog, name: name, icon: "dog1")
        }
    }

    @Test("영문 대소문자만 다른 이름은 같은 이름이다 [#18 AC-15, PET-8]")
    func registerDuplicateCase() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        _ = try await api.registerPet(familyId: ID.studio, species: .dog, name: "Bori", icon: "dog1")

        await #expect(throws: ApiError.petNameDuplicated) {
            try await api.registerPet(familyId: ID.studio, species: .dog, name: "bori", icon: "dog2")
        }
    }

    @Test("다른 가족에 있는 이름은 등록한다 [PET-8]")
    func registerSameNameOtherFamily() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        let pet = try await api.registerPet(familyId: ID.studio, species: .dog, name: "콩이", icon: "dog1")

        #expect(pet.familyId == ID.studio)
    }

    @Test(
        "이름이나 아이콘이 규칙 밖이면 400이다 [#18 AC-13, PET-4, PET-8]",
        arguments: [("", "dog1"), ("두부!", "dog1"), ("두부", "bird1")]
    )
    func registerRejects(name: String, icon: String) async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.badRequest) {
            try await api.registerPet(familyId: ID.studio, species: .dog, name: name, icon: icon)
        }
    }

    @Test("구성원이 아닌 가족에 등록하면 404다 [백엔드 spec 107 AC-9]")
    func registerNotMember() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))

        await #expect(throws: ApiError.notFound) {
            try await api.registerPet(familyId: ID.parents, species: .dog, name: "두부", icon: "dog1")
        }
    }

    // MARK: - 내보내짐 안내

    @Test("내보내지면 그 가족이 목록에서 빠지고 안내가 남는다. 확인하면 안내만 없어진다 [#18 AC-31·32, NOTI-6]")
    func removalNotice() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: ID.sister)

        await api.simulateRemoval(familyId: ID.family)

        #expect(try await api.families().isEmpty)
        #expect(try await api.removalNotices() == [RemovalNotice(familyId: ID.family, familyName: "콩이네")])
        try await api.confirmRemovalNotice(familyId: ID.family)
        #expect(try await api.removalNotices().isEmpty)
        await #expect(throws: ApiError.notFound) { try await api.confirmRemovalNotice(familyId: ID.family) }
    }
}
