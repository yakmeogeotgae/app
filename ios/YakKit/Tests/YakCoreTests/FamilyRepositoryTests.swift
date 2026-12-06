import Foundation
import Testing
@testable import YakCore

struct FamilyRepositoryTests {
    private typealias ID = MockData.ID
    private typealias Code = MockData.Code

    private func repository(
        api: MockApiClient = MockApiClient(clock: FixedClock(DesignTime.now)),
        store: InMemoryLastFamilyStore = InMemoryLastFamilyStore()
    ) -> FamilyRepository {
        FamilyRepository(api: api, lastFamilyStore: store)
    }

    // MARK: - 지금 가족

    @Test("마지막으로 본 가족에 아직 속해 있으면 그 가족을 연다 [#18 AC-36]")
    func currentIsLastFamily() async throws {
        let store = InMemoryLastFamilyStore(familyId: ID.studio)

        let family = try await repository(store: store).currentFamily()

        #expect(family?.id == ID.studio)
    }

    @Test("마지막으로 본 가족이 없거나 속하지 않은 가족이면 첫 가족을 열고 저장한다 [#18 AC-36·37]", arguments: [nil, ID.parents])
    func currentFallsBackToFirst(lastId: String?) async throws {
        let store = InMemoryLastFamilyStore(familyId: lastId)

        let family = try await repository(store: store).currentFamily()

        #expect(family?.id == ID.family)
        #expect(await store.load() == ID.family)
    }

    @Test("속한 가족이 없으면 지금 가족이 없다 [FAM-19]")
    func currentWithoutFamily() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: ID.dad)
        await api.simulateRemoval(familyId: ID.parents)
        await api.simulateRemoval(familyId: ID.family)

        #expect(try await repository(api: api).currentFamily() == nil)
    }

    @Test("가족을 고르면 마지막으로 본 가족으로 저장한다 [#18 AC-34·37]")
    func selectSaves() async throws {
        let store = InMemoryLastFamilyStore()
        let family = try #require(try await MockApiClient().families().last)

        await repository(store: store).select(family)

        #expect(await store.load() == family.id)
    }

    // MARK: - 요약

    @Test("요약은 구성원 수, 별로 보낸 반려동물을 뺀 수, 가족장인지를 준다 [#18 AC-33, B7, PET-10]")
    func summaries() async throws {
        let summaries = try await repository().summaries()

        #expect(summaries.map(\.family.name) == ["콩이네", "자취방"])
        #expect(summaries.map(\.memberCount) == [4, 2])
        #expect(summaries.map(\.petCount) == [2, 1])
        #expect(summaries.map(\.isLeader) == [true, false])
    }

    // MARK: - 만들기

    @Test("가족을 만들면 줄인 이름으로 요청하고 지금 가족으로 저장한다 [#18 AC-8·37]")
    func create() async throws {
        let store = InMemoryLastFamilyStore()

        let family = try await repository(store: store).create(name: "콩이네  집")

        #expect(family.name == "콩이네 집")
        #expect(await store.load() == family.id)
    }

    @Test("가족 만들기가 오프라인이면 offline을 던지고 저장하지 않는다 [#18 AC-10]")
    func createOffline() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        await api.simulateFailure(URLError(.notConnectedToInternet))
        let store = InMemoryLastFamilyStore()

        await #expect(throws: AppError.offline) { try await repository(api: api, store: store).create(name: "본가") }
        #expect(await store.load() == nil)
    }

    // MARK: - 초대 코드

    @Test("참여하지 않은 가족의 코드면 found다 [#18 AC-24]")
    func checkFound() async throws {
        let outcome = try await repository().checkInvite(code: Code.parents)

        #expect(outcome == .found(InviteCheck(familyId: ID.parents, familyName: "본가", joined: false)))
    }

    @Test("이미 참여한 가족의 코드면 그 가족을 준다 [#18 AC-23, FAM-13]")
    func checkAlreadyJoined() async throws {
        let outcome = try await repository().checkInvite(code: Code.kongine)

        guard case let .alreadyJoined(family) = outcome else {
            Issue.record("이미 참여한 가족이 아니다: \(outcome)")
            return
        }
        #expect(family.id == ID.family)
    }

    @Test("없는 코드는 invalidCode, 차단은 banned, 다섯 번째는 limited다 [#18 AC-21·22·25]")
    func checkRejections() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        await api.simulateRemoval(familyId: ID.parents)
        let repository = repository(api: api)

        #expect(try await repository.checkInvite(code: Code.parents) == .banned)
        for _ in 0 ..< 4 {
            #expect(try await repository.checkInvite(code: "ZZZZZZ") == .invalidCode)
        }
        #expect(try await repository
            .checkInvite(code: "ZZZZZZ") == .limited(until: DesignTime.now.addingTimeInterval(600)))
    }

    @Test("확인이 5xx면 server를 던진다 [#18 AC-26]")
    func checkServerError() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        await api.simulateFailure(ApiError.server)

        await #expect(throws: AppError.server) { try await repository(api: api).checkInvite(code: Code.parents) }
    }

    @Test("참여하면 그 가족을 지금 가족으로 저장한다 [#18 AC-28·37]")
    func join() async throws {
        let store = InMemoryLastFamilyStore()
        let check = InviteCheck(familyId: ID.parents, familyName: "본가", joined: false)

        let outcome = try await repository(store: store).join(check, code: Code.parents)

        guard case let .joined(family) = outcome else {
            Issue.record("참여하지 못했다: \(outcome)")
            return
        }
        #expect(family.id == ID.parents)
        #expect(await store.load() == ID.parents)
    }

    @Test("참여가 404면 invalidCode이고 저장하지 않는다 [#18 AC-30]")
    func joinInvalid() async throws {
        let store = InMemoryLastFamilyStore()
        let check = InviteCheck(familyId: ID.parents, familyName: "본가", joined: false)

        #expect(try await repository(store: store).join(check, code: "ZZZZZZ") == .invalidCode)
        #expect(await store.load() == nil)
    }

    // MARK: - 내보내짐 안내

    @Test("내보내짐 안내를 읽고 확인한다. 이미 확인한 안내도 확인한 것으로 본다 [#18 AC-31·32, NOTI-6]")
    func removalNotices() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: ID.sister)
        await api.simulateRemoval(familyId: ID.family)
        let repository = repository(api: api)

        let notices = try await repository.removalNotices()
        let notice = try #require(notices.first)
        try await repository.confirmRemoval(notice)
        try await repository.confirmRemoval(notice)

        #expect(notice.familyName == "콩이네")
        #expect(try await repository.removalNotices().isEmpty)
    }

    @Test("초대 확인 결과의 설명 문자열에 가족 이름을 남기지 않는다 [#18 AC-38]")
    func redacted() {
        let check = InviteCheck(familyId: ID.parents, familyName: "본가", joined: false)

        #expect(!String(describing: check).contains("본가"))
    }

    @Test("내보내짐 안내의 설명 문자열에 가족 이름을 남기지 않는다 [#18 AC-38]")
    func noticeRedacted() {
        let notice = RemovalNotice(familyId: ID.family, familyName: "콩이네")

        #expect(!String(describing: notice).contains("콩이네"))
    }
}

struct PetRepositoryTests {
    @Test("반려동물을 등록한다 [#18 AC-14]")
    func register() async throws {
        let repository = PetRepository(api: MockApiClient(clock: FixedClock(DesignTime.now)))

        let outcome = try await repository.register(
            familyId: MockData.ID.studio,
            species: .cat,
            name: "두부",
            icon: "cat3"
        )

        guard case let .registered(pet) = outcome else {
            Issue.record("등록하지 못했다: \(outcome)")
            return
        }
        #expect(pet.name == "두부")
    }

    @Test("같은 이름이면 duplicateName이다 [#18 AC-15, PET-8]")
    func duplicate() async throws {
        let repository = PetRepository(api: MockApiClient(clock: FixedClock(DesignTime.now)))

        let outcome = try await repository.register(
            familyId: MockData.ID.family,
            species: .dog,
            name: "KONGI",
            icon: "dog1"
        )
        let korean = try await repository.register(
            familyId: MockData.ID.family,
            species: .dog,
            name: "콩이",
            icon: "dog1"
        )

        #expect(outcome != .duplicateName)
        #expect(korean == .duplicateName)
    }

    @Test("등록이 오프라인이면 offline을 던진다 [#18 AC-16]")
    func offline() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        await api.simulateFailure(URLError(.timedOut))

        await #expect(throws: AppError.offline) {
            try await PetRepository(api: api).register(
                familyId: MockData.ID.family,
                species: .dog,
                name: "두부",
                icon: "dog1"
            )
        }
    }

    @Test("종류마다 아이콘은 4개다 [#18 AC-12, 14-components 9절]")
    func icons() {
        #expect(PetIcons.icons(for: .dog) == ["dog1", "dog2", "dog3", "dog4"])
        #expect(PetIcons.icons(for: .cat) == ["cat1", "cat2", "cat3", "cat4"])
    }
}

struct LastFamilyStoreTests {
    @Test("App Group UserDefaults에 lastFamilyId로 가족 ID를 저장하고 읽는다 [#18 AC-37]")
    func userDefaults() async {
        let suite = "test.lastFamily.\(UUID().uuidString)"
        let store = UserDefaultsLastFamilyStore(suiteName: suite)

        await store.save("family-1")

        #expect(await store.load() == "family-1")
        #expect(UserDefaults(suiteName: suite)?.string(forKey: "lastFamilyId") == "family-1")
        UserDefaults(suiteName: suite)?.removePersistentDomain(forName: suite)
    }
}
