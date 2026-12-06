import Foundation
import os
import Testing
@testable import YakCore

struct AccountRepositoryTests {
    private typealias ID = MockData.ID
    private let saved = AuthTokens(accessToken: "saved-access", refreshToken: "saved-refresh")

    private struct Stores {
        let tokens: InMemoryTokenStore
        let lastFamily: InMemoryLastFamilyStore
        let provider: InMemoryLoginProviderStore
    }

    private func make(
        member: String = ID.taepung,
        api: MockApiClient? = nil
    ) -> (AccountRepository, MockApiClient, Stores) {
        let api = api ?? MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: member)
        let stores = Stores(
            tokens: InMemoryTokenStore(tokens: saved),
            lastFamily: InMemoryLastFamilyStore(familyId: ID.family),
            provider: InMemoryLoginProviderStore(provider: .kakao)
        )
        let repository = AccountRepository(
            api: api,
            tokenStore: stores.tokens,
            lastFamilyStore: stores.lastFamily,
            providerStore: stores.provider
        )
        return (repository, api, stores)
    }

    private func expectSignedOut(_ stores: Stores) async {
        #expect(await stores.tokens.load() == nil)
        #expect(await stores.lastFamily.load() == nil)
        #expect(await stores.provider.load() == nil)
    }

    // MARK: - 내 정보

    @Test("설정은 내 닉네임과 아이콘, 이 기기의 로그인 수단을 읽는다 [#34 AC-2, MEM-17]")
    func meAndProvider() async throws {
        let (repository, _, _) = make()

        #expect(try await repository.me() == Member(id: ID.taepung, nickname: "태풍", icon: "cloud"))
        #expect(await repository.loginProvider() == .kakao)
    }

    @Test("내 정보를 읽지 못하면 AppError로 바꿔 던진다 [#34 AC-6]")
    func meOffline() async {
        let (repository, api, _) = make()
        await api.simulateFailure(URLError(.notConnectedToInternet))

        await #expect(throws: AppError.offline) { try await repository.me() }
    }

    @Test("프로필을 바꾸면 정리한 닉네임을 보내고 바뀐 회원을 준다 [#34 AC-11, MEM-7, MEM-10]")
    func updateProfile() async throws {
        let (repository, _, _) = make()

        let member = try await repository.updateProfile(nickname: " 콩이  형 ", icon: "moon")

        #expect(member == Member(id: ID.taepung, nickname: "콩이 형", icon: "moon"))
    }

    @Test("프로필 저장이 5xx면 server를 던진다 [#34 AC-12]")
    func updateProfileServerError() async {
        let (repository, api, _) = make()
        await api.simulateFailure(ApiError.server)

        await #expect(throws: AppError.server) { try await repository.updateProfile(nickname: "태풍", icon: "moon") }
    }

    // MARK: - 탈퇴 계획

    @Test("구성원이 있는 가족의 가족장이면 그 가족과 나를 뺀 구성원을 담는다 [#34 AC-16·AC-19, FAM-22]")
    func planForLeader() async throws {
        let (repository, _, _) = make()

        let plan = try await repository.withdrawalPlan()

        #expect(plan.choices.map(\.family.id) == [ID.family])
        #expect(plan.choices.first?.candidates.map(\.nickname) == ["누나", "엄마", "아빠"])
    }

    @Test("혼자인 가족의 가족장과 가족장이 아닌 회원은 고를 가족이 없다 [#34 AC-17, FAM-22]", arguments: [ID.dad, ID.sister])
    func planWithoutChoices(member: String) async throws {
        let (repository, _, _) = make(member: member)

        #expect(try await repository.withdrawalPlan().choices.isEmpty)
    }

    @Test("가족이 없는 회원은 고를 가족이 없다 [#34 AC-17, FAM-19]")
    func planWithoutFamily() async throws {
        let api = MockApiClient(clock: FixedClock(DesignTime.now), socialAccountSignedUp: false)
        _ = try await api.signup(SignupRequest(
            provider: .apple, providerToken: "t", nickname: "새 회원", profileIcon: "sun",
            termsAgreed: true, privacyAgreed: true, ageConfirmed: true
        ))
        let (repository, _, _) = make(api: api)

        #expect(try await repository.withdrawalPlan().choices.isEmpty)
    }

    @Test("탈퇴 계획을 읽지 못하면 AppError로 바꿔 던진다 [#34 AC-18]")
    func planOffline() async {
        let (repository, api, _) = make()
        await api.simulateFailure(URLError(.notConnectedToInternet))

        await #expect(throws: AppError.offline) { try await repository.withdrawalPlan() }
    }

    // MARK: - 로그아웃

    @Test("로그아웃하면 이 기기의 토큰, 마지막 가족, 로그인 수단을 지운다 [#34 AC-14, MEM-5]")
    func signOut() async {
        let (repository, api, stores) = make()

        await repository.signOut()

        await expectSignedOut(stores)
        #expect(await api.logoutTokens == ["saved-refresh"], "서버에 이 기기의 로그아웃을 요청한다")
    }

    @Test("서버 로그아웃이 실패해도 이 기기는 로그아웃된다 [#34 AC-14]")
    func signOutWhenServerFails() async {
        let (repository, api, stores) = make()
        await api.simulateFailure(URLError(.notConnectedToInternet))

        await repository.signOut()

        await expectSignedOut(stores)
        #expect(await api.logoutTokens == ["saved-refresh"])
    }

    // MARK: - 탈퇴

    @Test("다음 가족장을 담아 탈퇴하면 세션을 먼저 끝내고 이 기기의 값을 지운다 [#34 AC-15·AC-25, MEM-14, FAM-22]")
    func withdraw() async throws {
        let (events, repository) = makeRecording(member: ID.taepung)

        let outcome = try await repository.withdraw(nextLeaders: [NextLeader(familyId: ID.family, memberId: ID.mom)]) {
            events.append("ended \($0)")
        }

        #expect(outcome == .withdrawn)
        #expect(events.all == ["ended withdrawn", "cleared"])
    }

    @Test("이미 탈퇴했으면(404) 세션을 먼저 끝내고 이 기기의 값을 지운다 [#34 AC-15·AC-26]")
    func withdrawAlreadyGoneOrder() async throws {
        let (events, repository) = makeRecording(member: ID.sister)
        try await events.api.withdraw(nextLeaders: [])

        let outcome = try await repository.withdraw(nextLeaders: []) { events.append("ended \($0)") }

        #expect(outcome == .alreadyWithdrawn)
        #expect(events.all == ["ended alreadyWithdrawn", "cleared"])
    }

    private func makeRecording(member: String) -> (EventLog, AccountRepository) {
        let events = EventLog(api: MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: member))
        let repository = AccountRepository(
            api: events.api,
            tokenStore: RecordingTokenStore(events: events),
            lastFamilyStore: InMemoryLastFamilyStore(familyId: ID.family),
            providerStore: InMemoryLoginProviderStore(provider: .kakao)
        )
        return (events, repository)
    }

    @Test("다음 가족장이 더 필요하면(409) 값을 지우지 않고 다시 골라야 한다 [#34 AC-26, 백엔드 spec 65 AC-5]")
    func withdrawNeedsNextLeader() async throws {
        let (repository, _, stores) = make()

        let outcome = try await repository.withdraw(nextLeaders: [])

        #expect(outcome == .needsNextLeader)
        #expect(await stores.tokens.load() == saved)
    }

    @Test("이미 탈퇴한 회원이면(404) 이 기기의 값을 지운다 [#34 AC-26, 백엔드 spec 20 AC-5]")
    func withdrawAlreadyGone() async throws {
        let (repository, api, stores) = make(member: ID.sister)
        try await api.withdraw(nextLeaders: [])

        let outcome = try await repository.withdraw(nextLeaders: [])

        #expect(outcome == .alreadyWithdrawn)
        await expectSignedOut(stores)
    }

    @Test("탈퇴가 오프라인으로 실패하면 offline을 던지고 값을 지우지 않는다 [#34 AC-26]")
    func withdrawOffline() async {
        let (repository, api, stores) = make(member: ID.sister)
        await api.simulateFailure(URLError(.notConnectedToInternet))

        await #expect(throws: AppError.offline) { try await repository.withdraw(nextLeaders: []) }
        #expect(await stores.tokens.load() == saved)
    }

    // MARK: - 로그인 수단

    @Test("로그인하거나 가입하면 로그인 수단을 저장한다 [#34 AC-2]")
    func authSavesProvider() async throws {
        let store = InMemoryLoginProviderStore()
        let signedUp = AuthRepository(api: MockApiClient(), tokenStore: InMemoryTokenStore(), providerStore: store)
        _ = try await signedUp.login(provider: .apple, providerToken: "t")
        #expect(await store.load() == .apple)

        let newStore = InMemoryLoginProviderStore()
        let fresh = AuthRepository(
            api: MockApiClient(socialAccountSignedUp: false),
            tokenStore: InMemoryTokenStore(),
            providerStore: newStore
        )
        _ = try await fresh.signup(SignupRequest(
            provider: .kakao, providerToken: "t", nickname: "새 회원", profileIcon: "sun",
            termsAgreed: true, privacyAgreed: true, ageConfirmed: true
        ))
        #expect(await newStore.load() == .kakao)
    }

    @Test("가입이 필요한 로그인은 로그인 수단을 저장하지 않는다 [#34 AC-3, MEM-3]")
    func needsSignupDoesNotSaveProvider() async throws {
        let store = InMemoryLoginProviderStore()
        let auth = AuthRepository(
            api: MockApiClient(socialAccountSignedUp: false),
            tokenStore: InMemoryTokenStore(),
            providerStore: store
        )

        _ = try await auth.login(provider: .kakao, providerToken: "t")

        #expect(await store.load() == nil)
    }

    @Test("App Group 저장소는 로그인 수단을 저장하고 지운다 [#34 AC-2·AC-3]")
    func userDefaultsProviderStore() async {
        let suite = "test-provider-\(UUID().uuidString)"
        let store = UserDefaultsLoginProviderStore(suiteName: suite)

        await store.save(.apple)
        #expect(await store.load() == .apple)
        await store.clear()
        #expect(await store.load() == nil)
        UserDefaults().removePersistentDomain(forName: suite)
    }

    @Test("App Group 저장소는 마지막 가족을 지운다 [#34 AC-14]")
    func userDefaultsLastFamilyClear() async {
        let suite = "test-last-family-\(UUID().uuidString)"
        let store = UserDefaultsLastFamilyStore(suiteName: suite)

        await store.save(ID.family)
        await store.clear()

        #expect(await store.load() == nil)
        UserDefaults().removePersistentDomain(forName: suite)
    }
}

/// 세션 끝과 토큰 지우기가 일어난 순서.
private final class EventLog: Sendable {
    let api: MockApiClient
    private let events = OSAllocatedUnfairLock<[String]>(initialState: [])

    init(api: MockApiClient) {
        self.api = api
    }

    var all: [String] {
        events.withLock { $0 }
    }

    func append(_ event: String) {
        events.withLock { $0.append(event) }
    }
}

/// 지우면 사건 목록에 적는 토큰 저장소.
private struct RecordingTokenStore: TokenStore {
    let events: EventLog

    func load() async throws -> AuthTokens? {
        AuthTokens(accessToken: "a", refreshToken: "r")
    }

    func save(_: AuthTokens) async throws {}

    func clear() async throws {
        events.append("cleared")
    }
}
