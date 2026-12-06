import Foundation
import Testing
@testable import YakCore

struct MockApiClientAuthTests {
    private func request(
        nickname: String = "  콩이   누나 ",
        icon: String = "cloud",
        terms: Bool = true,
        privacy: Bool = true,
        age: Bool = true
    ) -> SignupRequest {
        SignupRequest(
            provider: .kakao,
            providerToken: "mock-kakao-token",
            nickname: nickname,
            profileIcon: icon,
            termsAgreed: terms,
            privacyAgreed: privacy,
            ageConfirmed: age
        )
    }

    @Test("가입한 소셜 계정으로 로그인하면 토큰을 받는다 [#17 AC-6, MEM-1]")
    func loginSignedUp() async throws {
        let api = MockApiClient(socialAccountSignedUp: true)

        let result = try await api.login(provider: .apple, providerToken: "mock-apple-token")

        guard case let .signedIn(tokens) = result else {
            Issue.record("토큰을 받지 못했다: \(result)")
            return
        }
        #expect(!tokens.accessToken.isEmpty)
        #expect(!tokens.refreshToken.isEmpty)
    }

    @Test("가입하지 않은 소셜 계정으로 로그인하면 가입이 필요하다 [#17 AC-7, MEM-3]")
    func loginNotSignedUp() async throws {
        let api = MockApiClient(socialAccountSignedUp: false)

        let result = try await api.login(provider: .kakao, providerToken: "mock-kakao-token")

        #expect(result == .needsSignup)
    }

    @Test("가입하면 줄인 닉네임과 고른 아이콘의 새 회원이 생기고, 속한 가족이 없다 [#17 AC-21, MEM-3, MEM-7]")
    func signupCreatesMember() async throws {
        let api = MockApiClient(socialAccountSignedUp: false)

        let result = try await api.signup(request())

        #expect(result.member.nickname == "콩이 누나")
        #expect(result.member.icon == "cloud")
        #expect(!result.tokens.accessToken.isEmpty)
        #expect(try await api.me() == result.member)
        #expect(try await api.families().isEmpty)
        #expect(try await api.login(provider: .kakao, providerToken: "mock-kakao-token") != .needsSignup)
    }

    @Test("이미 가입한 소셜 계정으로 가입하면 409 이미 가입함이다 [#17 AC-23, MEM-2]")
    func signupAlreadySignedUp() async {
        let api = MockApiClient(socialAccountSignedUp: true)

        await #expect(throws: ApiError.alreadySignedUp) {
            try await api.signup(request())
        }
    }

    @Test(
        "닉네임이 규칙 밖이면 400이다 [#17 AC-17·18·19, MEM-7, MEM-8]",
        arguments: ["   ", String(repeating: "가", count: 31), "누나!"]
    )
    func signupInvalidNickname(nickname: String) async {
        let api = MockApiClient(socialAccountSignedUp: false)

        await #expect(throws: ApiError.badRequest) {
            try await api.signup(request(nickname: nickname))
        }
    }

    @Test("준비된 아이콘이 아니면 400이다 [#17, MEM-11]")
    func signupInvalidIcon() async {
        let api = MockApiClient(socialAccountSignedUp: false)

        await #expect(throws: ApiError.badRequest) {
            try await api.signup(request(icon: "dog1"))
        }
    }

    @Test(
        "동의 3개 중 하나라도 없으면 400이다 [#17 AC-11, MEM-13]",
        arguments: [(false, true, true), (true, false, true), (true, true, false)]
    )
    func signupMissingAgreement(terms: Bool, privacy: Bool, age: Bool) async {
        let api = MockApiClient(socialAccountSignedUp: false)

        await #expect(throws: ApiError.badRequest) {
            try await api.signup(request(terms: terms, privacy: privacy, age: age))
        }
    }

    @Test("기본 목은 가입한 계정이고 지금 회원은 태풍이다 [#15 AC-11]")
    func defaultIsSignedUp() async throws {
        let api = MockApiClient()

        #expect(try await api.login(provider: .kakao, providerToken: "t") != .needsSignup)
        #expect(try await api.me().nickname == "태풍")
    }
}
