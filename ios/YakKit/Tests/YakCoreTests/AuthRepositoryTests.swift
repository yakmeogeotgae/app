import Foundation
import Testing
@testable import YakCore

struct AuthRepositoryTests {
    private let saved = AuthTokens(accessToken: "saved-access", refreshToken: "saved-refresh")

    private func request(provider: SocialProvider = .kakao) -> SignupRequest {
        SignupRequest(
            provider: provider, providerToken: "mock-token", nickname: "콩이 누나", profileIcon: "cloud",
            termsAgreed: true, privacyAgreed: true, ageConfirmed: true
        )
    }

    // MARK: - restore

    @Test("토큰만 남고 로그인 수단이 없으면(재설치) 토큰을 지우고 로그인이다 [#42 AC-11]")
    func restoreAfterReinstall() async throws {
        let store = InMemoryTokenStore(tokens: AuthTokens(accessToken: "a", refreshToken: "r"))
        let repository = AuthRepository(
            api: MockApiClient(),
            tokenStore: store,
            providerStore: InMemoryLoginProviderStore()
        )

        #expect(try await repository.restore() == .login)
        #expect(await store.load() == nil)
    }

    @Test("저장된 토큰이 없으면 로그인으로 간다 [#17 AC-1]")
    func restoreWithoutToken() async throws {
        let repository = AuthRepository(api: MockApiClient(), tokenStore: InMemoryTokenStore())

        #expect(try await repository.restore() == .login)
    }

    @Test("토큰이 있고 속한 가족이 없으면 가족 시작으로 간다 [#17 AC-2, FAM-19]")
    func restoreWithoutFamily() async throws {
        let api = MockApiClient(socialAccountSignedUp: false)
        _ = try await api.signup(request())
        let repository = AuthRepository(api: api, tokenStore: InMemoryTokenStore(tokens: saved))

        #expect(try await repository.restore() == .familyStart)
    }

    @Test("토큰이 있고 속한 가족이 있으면 탭 화면으로 간다 [#17 AC-3]")
    func restoreWithFamily() async throws {
        let repository = AuthRepository(api: MockApiClient(), tokenStore: InMemoryTokenStore(tokens: saved))

        #expect(try await repository.restore() == .main)
    }

    @Test("서버가 401로 답하면 토큰을 지우고 로그인으로 간다 [#17 AC-4]")
    func restoreUnauthorized() async throws {
        let store = InMemoryTokenStore(tokens: saved)
        let repository = AuthRepository(api: MockApiClient(currentMemberId: "member-unknown"), tokenStore: store)

        #expect(try await repository.restore() == .login)
        #expect(await store.load() == nil)
    }

    @Test("오프라인이면 토큰을 지우지 않고 offline을 던진다 [#17, 04 9절]")
    func restoreOffline() async {
        let api = MockApiClient()
        await api.simulateFailure(URLError(.notConnectedToInternet))
        let store = InMemoryTokenStore(tokens: saved)
        let repository = AuthRepository(api: api, tokenStore: store)

        await #expect(throws: AppError.offline) {
            try await repository.restore()
        }
        #expect(await store.load() == saved)
    }

    // MARK: - login

    @Test("가입한 계정으로 로그인하면 토큰을 저장하고 갈 곳을 준다 [#17 AC-6, MEM-1]")
    func loginSignedUp() async throws {
        let store = InMemoryTokenStore()
        let repository = AuthRepository(api: MockApiClient(), tokenStore: store)

        let outcome = try await repository.login(provider: .kakao, providerToken: "mock-token")

        #expect(outcome == .signedIn(.main))
        #expect(await store.load() != nil)
    }

    @Test("가입하지 않은 계정으로 로그인하면 가입이 필요하고 토큰을 저장하지 않는다 [#17 AC-7·24, MEM-3]")
    func loginNeedsSignup() async throws {
        let store = InMemoryTokenStore()
        let repository = AuthRepository(api: MockApiClient(socialAccountSignedUp: false), tokenStore: store)

        let outcome = try await repository.login(provider: .apple, providerToken: "mock-token")

        #expect(outcome == .needsSignup)
        #expect(await store.load() == nil)
    }

    @Test("로그인 API가 5xx면 server를 던진다 [#17 AC-9]")
    func loginServerError() async {
        let api = MockApiClient()
        await api.simulateFailure(ApiError.server)
        let repository = AuthRepository(api: api, tokenStore: InMemoryTokenStore())

        await #expect(throws: AppError.server) {
            try await repository.login(provider: .kakao, providerToken: "mock-token")
        }
    }

    @Test("로그인 뒤 가족을 읽지 못하면 저장한 토큰을 지우고 오류를 던진다 [#17 AC-9]")
    func loginFamiliesFailureClearsTokens() async {
        let api = MockApiClient()
        await api.simulateFamiliesFailure(ApiError.server)
        let store = InMemoryTokenStore()
        let repository = AuthRepository(api: api, tokenStore: store)

        await #expect(throws: AppError.server) {
            try await repository.login(provider: .kakao, providerToken: "mock-token")
        }
        #expect(await store.load() == nil)
    }

    @Test("가입 뒤 가족을 읽지 못하면 저장한 토큰을 지우고 오류를 던진다 [#17 AC-22]")
    func signupFamiliesFailureClearsTokens() async {
        let api = MockApiClient(socialAccountSignedUp: false)
        await api.simulateFamiliesFailure(URLError(.notConnectedToInternet))
        let store = InMemoryTokenStore()
        let repository = AuthRepository(api: api, tokenStore: store)

        await #expect(throws: AppError.offline) {
            try await repository.signup(request())
        }
        #expect(await store.load() == nil)
    }

    // MARK: - signup

    @Test("가입하면 토큰을 저장하고 가족 시작으로 간다 [#17 AC-21, MEM-3]")
    func signup() async throws {
        let store = InMemoryTokenStore()
        let repository = AuthRepository(api: MockApiClient(socialAccountSignedUp: false), tokenStore: store)

        let destination = try await repository.signup(request())

        #expect(destination == .familyStart)
        #expect(await store.load() != nil)
    }

    @Test("가입이 409 이미 가입함이면 같은 소셜 토큰으로 로그인해 들어간다 [#17 AC-23, MEM-2]")
    func signupAlreadySignedUp() async throws {
        let store = InMemoryTokenStore()
        let repository = AuthRepository(api: MockApiClient(socialAccountSignedUp: true), tokenStore: store)

        let destination = try await repository.signup(request())

        #expect(destination == .main)
        #expect(await store.load() != nil)
    }

    @Test("가입이 오프라인으로 실패하면 offline을 던지고 토큰을 저장하지 않는다 [#17 AC-22]")
    func signupOffline() async {
        let api = MockApiClient(socialAccountSignedUp: false)
        await api.simulateFailure(URLError(.timedOut))
        let store = InMemoryTokenStore()
        let repository = AuthRepository(api: api, tokenStore: store)

        await #expect(throws: AppError.offline) {
            try await repository.signup(request())
        }
        #expect(await store.load() == nil)
    }

    // MARK: - AppError

    @Test("ApiError와 네트워크 오류를 AppError로 바꾼다 [architecture.md]")
    func appErrorMapping() {
        #expect(AppError(ApiError.unauthorized) == .unauthorized)
        #expect(AppError(ApiError.forbidden) == .forbidden)
        #expect(AppError(ApiError.notFound) == .notFound)
        #expect(AppError(ApiError.conflict(.stale)) == .conflict(.stale))
        #expect(AppError(ApiError.nudgeCooldown([])) == .cooldown([]))
        #expect(AppError(ApiError.badRequest) == .server)
        #expect(AppError(URLError(.notConnectedToInternet)) == .offline)
        #expect(AppError(URLError(.badServerResponse)) == .server)
        #expect(AppError(AppError.offline) == .offline)
    }

    @Test("토큰과 가입 요청은 설명 문자열에 원문을 남기지 않는다 [#17 AC-26]")
    func redacted() {
        #expect(!String(describing: saved).contains("saved-access"))
        #expect(!String(describing: request()).contains("mock-token"))
        #expect(!String(describing: request()).contains("콩이"))
    }
}
