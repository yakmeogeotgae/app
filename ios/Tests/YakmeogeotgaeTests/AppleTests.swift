import AuthenticationServices
import Testing
import YakCore
@testable import Yakmeogeotgae

@MainActor
private final class FakeAppleAuthorizer: AppleAuthorizer {
    var result: Result<AppleCredential, SocialLoginError> = .success(.sample)
    private(set) var count = 0

    func authorize() async throws(SocialLoginError) -> AppleCredential {
        count += 1
        return try result.get()
    }
}

private extension AppleCredential {
    static let sample = AppleCredential(authorizationCode: "code", identityToken: "id-token")
}

private struct OtherSocialLogin: SocialLoginClient {
    func signIn(with provider: SocialProvider) async throws(SocialLoginError) -> String {
        "other-\(provider.rawValue)"
    }
}

@MainActor
struct AppleSocialLoginClientTests {
    private let apple = FakeAppleAuthorizer()

    private var client: AppleSocialLoginClient {
        AppleSocialLoginClient(apple: apple, others: OtherSocialLogin())
    }

    @Test("Apple은 ID 토큰을 서버에 넘기고 다른 수단은 그대로 맡긴다 [#42 AC-1]")
    func identityToken() async throws {
        #expect(try await client.signIn(with: .apple) == "id-token")
        #expect(try await client.signIn(with: .kakao) == "other-KAKAO")
        #expect(apple.count == 1)
    }

    @Test("취소와 실패를 그대로 던진다 [#42 AC-2, AC-3]", arguments: [SocialLoginError.canceled, .failed])
    func errors(error: SocialLoginError) async {
        apple.result = .failure(error)
        await #expect(throws: error) { try await client.signIn(with: .apple) }
    }

    @Test("이름과 이메일은 요청하지 않는다 [#42 AC-1, MEM-12]")
    func noScopes() {
        #expect((LiveAppleAuthorizer.request().requestedScopes ?? []).isEmpty)
    }

    @Test("ID 토큰이나 인가 코드가 없으면 실패다 [#42 AC-3]")
    func missingValues() {
        let data = Data("x".utf8)
        #expect(throws: SocialLoginError.failed) {
            try LiveAppleAuthorizer.credential(identityToken: nil, authorizationCode: data).get()
        }
        #expect(throws: SocialLoginError.failed) {
            try LiveAppleAuthorizer.credential(identityToken: data, authorizationCode: nil).get()
        }
    }

    @Test("취소와 원인을 모르는 오류는 취소이고 나머지는 실패다 [#42 AC-2, AC-3]")
    func errorMapping() {
        #expect(LiveAppleAuthorizer.socialError(ASAuthorizationError(.canceled)) == .canceled)
        #expect(LiveAppleAuthorizer.socialError(ASAuthorizationError(.unknown)) == .canceled)
        #expect(LiveAppleAuthorizer.socialError(ASAuthorizationError(.failed)) == .failed)
    }
}

@MainActor
struct AppleWiringTests {
    private func dependencies(team: String, arguments: [String] = []) -> AppDependencies {
        AppDependencies.live(arguments: arguments, infoDictionary: ["YakAppleTeamID": team])
    }

    @Test("Team ID가 있으면 실제 Apple 로그인이다 [#42 AC-1]")
    func withTeam() {
        let dependencies = dependencies(team: "ABCDE12345")
        #expect(dependencies.socialLogin is AppleSocialLoginClient)
        #expect(dependencies.apple is LiveAppleAuthorizer)
    }

    @Test("Team ID가 없거나 임시 값이거나 시작 인자가 있으면 목이다 [#42 AC-4]")
    func withoutTeam() {
        for dependencies in [
            dependencies(team: ""),
            dependencies(team: "PLACEHOLDER_TEAM"),
            dependencies(team: "ABCDE12345", arguments: ["-YakSession", "none"]),
        ] {
            #expect(dependencies.socialLogin is MockSocialLoginClient)
            #expect(dependencies.apple is MockAppleAuthorizer)
        }
    }
}

@MainActor
struct AppleWithdrawTests {
    private let apple = FakeAppleAuthorizer()
    private let api = MockApiClient(clock: FixedClock(MockData.designTime), currentMemberId: MockData.ID.sister)

    private func makeViewModel(
        provider: SocialProvider = .apple,
        onWithdrawn: @escaping @MainActor (Bool) -> Void = { _ in }
    ) -> WithdrawViewModel {
        let viewModel = WithdrawViewModel(
            draft: WithdrawDraft(plan: WithdrawalPlan(choices: [])),
            account: AccountRepository(
                api: api,
                tokenStore: InMemoryTokenStore(tokens: AuthTokens(accessToken: "a", refreshToken: "r")),
                lastFamilyStore: InMemoryLastFamilyStore(familyId: MockData.ID.family),
                providerStore: InMemoryLoginProviderStore(provider: provider)
            ),
            apple: apple,
            onWithdrawn: onWithdrawn,
            onRestart: { _ in }
        )
        viewModel.confirmed = true
        return viewModel
    }

    private func withdraw(_ viewModel: WithdrawViewModel) async {
        viewModel.withdraw()
        await viewModel.actionTask?.value
    }

    @Test("Apple 회원은 다시 로그인해 두 값을 담아 탈퇴한다 [#42 AC-7]")
    func appleMember() async {
        await withdraw(makeViewModel())
        #expect(apple.count == 1)
        #expect(await api.withdrawnApple == .sample)
    }

    @Test("카카오 회원은 담지 않는다 [#42 AC-7]")
    func kakaoMember() async {
        var withdrawn = false
        await withdraw(makeViewModel(provider: .kakao) { _ in withdrawn = true })
        #expect(withdrawn)
        #expect(apple.count == 0)
        #expect(await api.withdrawnApple == nil)
    }

    @Test("다시 로그인을 취소하면 탈퇴하지 않는다 [#42 AC-8]")
    func canceled() async {
        apple.result = .failure(.canceled)
        var withdrawn = false
        let viewModel = makeViewModel { _ in withdrawn = true }
        await withdraw(viewModel)
        #expect(!withdrawn)
        #expect(viewModel.consumeToast() == nil)
        #expect(viewModel.canWithdraw)
    }

    @Test("다시 로그인이 실패하면 두 값 없이 탈퇴한다 [#42 AC-9]")
    func failed() async {
        apple.result = .failure(.failed)
        var withdrawn = false
        await withdraw(makeViewModel { _ in withdrawn = true })
        #expect(withdrawn)
        #expect(await api.withdrawnApple == nil)
    }

    @Test("다시 시도는 Apple 로그인 없이 같은 값을 보낸다 [#42 AC-10]")
    func retry() async {
        let viewModel = makeViewModel()
        await api.simulateFailure(URLError(.notConnectedToInternet))
        await withdraw(viewModel)
        await api.simulateFailure(nil)

        viewModel.retryLastAction()
        await viewModel.actionTask?.value

        #expect(apple.count == 1)
        #expect(await api.withdrawnApple == .sample)
    }
}
