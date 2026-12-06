import Foundation
import Testing
import YakCore
import YakDesign
@testable import Yakmeogeotgae

/// 소셜 로그인을 부른 횟수를 센다.
private actor CountingSocialLogin: SocialLoginClient {
    private(set) var calls = 0
    func signIn(with provider: SocialProvider) async throws(SocialLoginError) -> String {
        calls += 1
        return "token-\(provider.rawValue)"
    }
}

/// 테스트가 직접 여는 문. 오류 지연(0.4초)을 대신한다.
private final class Gate: Sendable {
    private let stream: AsyncStream<Void>
    private let continuation: AsyncStream<Void>.Continuation

    init() {
        (stream, continuation) = AsyncStream<Void>.makeStream()
    }

    func wait() async throws {
        for await _ in stream {
            return
        }
        try Task.checkCancellation()
    }

    func open() {
        continuation.yield()
    }
}

@MainActor
struct LoginViewModelTests {
    private var destinations: [LaunchDestination] = []

    private func makeViewModel(
        social: any SocialLoginClient = MockSocialLoginClient(),
        api: MockApiClient = MockApiClient(),
        store: InMemoryTokenStore = InMemoryTokenStore(),
        onSignedIn: @escaping @MainActor (LaunchDestination) -> Void = { _ in },
        onNeedsSignup: @escaping @MainActor (SocialProvider, String) -> Void = { _, _ in }
    ) -> LoginViewModel {
        LoginViewModel(
            socialLogin: social,
            auth: AuthRepository(api: api, tokenStore: store),
            onSignedIn: onSignedIn,
            onNeedsSignup: onNeedsSignup
        )
    }

    @Test("회원인 계정으로 시작하면 갈 곳으로 간다 [#17 AC-6]")
    func signedIn() async {
        var destination: LaunchDestination?
        let viewModel = makeViewModel(onSignedIn: { destination = $0 })

        viewModel.signIn(with: .kakao)
        await viewModel.signInTask?.value

        #expect(destination == .main)
        #expect(viewModel.failedProvider == nil)
        #expect(!viewModel.isSigningIn)
    }

    @Test("회원이 아닌 계정으로 시작하면 소셜 토큰으로 가입을 시작한다 [#17 AC-7]")
    func needsSignup() async {
        var started: (SocialProvider, String)?
        let viewModel = makeViewModel(
            api: MockApiClient(socialAccountSignedUp: false),
            onNeedsSignup: { started = ($0, $1) }
        )

        viewModel.signIn(with: .apple)
        await viewModel.signInTask?.value

        #expect(started?.0 == .apple)
        #expect(started?.1 == "PLACEHOLDER_APPLE_TOKEN")
    }

    @Test("소셜 로그인을 취소하면 아무것도 보여 주지 않고 머문다 [#17 AC-8, MEM-1]")
    func canceled() async {
        var moved = false
        let viewModel = makeViewModel(
            social: MockSocialLoginClient(failure: .canceled),
            onSignedIn: { _ in moved = true },
            onNeedsSignup: { _, _ in moved = true }
        )

        viewModel.signIn(with: .kakao)
        await viewModel.signInTask?.value

        #expect(viewModel.failedProvider == nil)
        #expect(!moved)
        #expect(!viewModel.isSigningIn)
    }

    @Test("소셜 로그인이 실패하면 그 수단의 실패 다이얼로그를 보여 준다 [#17 AC-9, MEM-1]")
    func socialFailed() async {
        var moved = false
        let viewModel = makeViewModel(
            social: MockSocialLoginClient(failure: .failed),
            onSignedIn: { _ in moved = true }
        )

        viewModel.signIn(with: .apple)
        await viewModel.signInTask?.value

        #expect(viewModel.failedProvider == .apple)
        #expect(!moved)
        viewModel.dismissFailure()
        #expect(viewModel.failedProvider == nil)
    }

    @Test("로그인 API가 실패하면 실패 다이얼로그를 보여 주고 토큰을 저장하지 않는다 [#17 AC-9]")
    func apiFailed() async {
        let api = MockApiClient()
        await api.simulateFailure(URLError(.notConnectedToInternet))
        let store = InMemoryTokenStore()
        let viewModel = makeViewModel(api: api, store: store)

        viewModel.signIn(with: .kakao)
        await viewModel.signInTask?.value

        #expect(viewModel.failedProvider == .kakao)
        #expect(await store.load() == nil)
    }

    @Test("로그인 중에 다시 누르면 요청을 한 번만 보낸다 [#17 AC-10]")
    func doubleTap() async {
        let social = CountingSocialLogin()
        let viewModel = makeViewModel(social: social)

        viewModel.signIn(with: .kakao)
        let first = viewModel.signInTask
        viewModel.signIn(with: .kakao)
        viewModel.signIn(with: .apple)
        await first?.value

        #expect(await social.calls == 1)
    }
}

@MainActor
struct TermsViewModelTests {
    @Test("필수 3개를 모두 체크하지 않으면 계속할 수 없다 [#17 AC-11, MEM-13]")
    func cannotContinueUntilAll() {
        var continued = false
        let viewModel = TermsViewModel(onContinue: { continued = true })

        viewModel.toggle(.terms)
        viewModel.toggle(.privacy)
        viewModel.continueTapped()

        #expect(!viewModel.canContinue)
        #expect(!continued)
    }

    @Test("모두 동의해요는 3개를 모두 켜고, 다시 누르면 모두 끈다 [#17 AC-12]")
    func toggleAll() {
        let viewModel = TermsViewModel(onContinue: {})

        viewModel.toggleAll()
        #expect(TermsItem.allCases.allSatisfy(viewModel.isAgreed))
        #expect(viewModel.allAgreed)

        viewModel.toggleAll()
        #expect(TermsItem.allCases.allSatisfy { !viewModel.isAgreed($0) })
        #expect(!viewModel.allAgreed)
    }

    @Test("일부만 켜진 상태에서 모두 동의해요를 누르면 모두 켠다 [#17 AC-12]")
    func toggleAllFromPartial() {
        let viewModel = TermsViewModel(onContinue: {})
        viewModel.toggle(.age)

        viewModel.toggleAll()

        #expect(viewModel.allAgreed)
    }

    @Test("3개를 하나씩 모두 켜면 모두 동의해요도 켜지고, 하나를 끄면 꺼진다 [#17 AC-12]")
    func individuallyAll() {
        let viewModel = TermsViewModel(onContinue: {})

        viewModel.toggle(.terms)
        viewModel.toggle(.privacy)
        viewModel.toggle(.age)
        #expect(viewModel.allAgreed)

        viewModel.toggle(.privacy)
        #expect(!viewModel.allAgreed)
    }

    @Test("3개를 모두 체크하고 계속하면 다음으로 간다 [#17 AC-13]")
    func continueWhenAll() {
        var continued = false
        let viewModel = TermsViewModel(onContinue: { continued = true })

        viewModel.toggleAll()
        viewModel.continueTapped()

        #expect(continued)
    }
}

@MainActor
struct SignupProfileViewModelTests {
    private let draft = SignupDraft(provider: .kakao, providerToken: "mock-token")

    private func makeViewModel(
        api: MockApiClient = MockApiClient(socialAccountSignedUp: false),
        store: InMemoryTokenStore = InMemoryTokenStore(),
        gate: Gate = Gate(),
        onSignedUp: @escaping @MainActor (LaunchDestination) -> Void = { _ in }
    ) -> SignupProfileViewModel {
        SignupProfileViewModel(
            draft: draft,
            auth: AuthRepository(api: api, tokenStore: store),
            errorDelay: { try await gate.wait() },
            onSignedUp: onSignedUp
        )
    }

    /// 지연이 끝난 뒤 오류가 반영될 때까지 메인 액터를 양보한다.
    private func settle() async {
        for _ in 0 ..< 20 {
            await Task.yield()
        }
    }

    @Test("처음에는 아이콘을 골라 두지 않았고 시작하기가 꺼져 있고 오류가 없다 [#17 AC-15]")
    func initialState() {
        let viewModel = makeViewModel()

        #expect(viewModel.selectedIcon == nil)
        #expect(!viewModel.canSubmit)
        #expect(viewModel.visibleError == nil)
        #expect(viewModel.icons == ["sun", "flower", "leaf", "cloud", "star", "moon", "heart", "drop"])
    }

    @Test("글자 수는 줄인 닉네임의 코드 포인트 수다 [#17 AC-16]")
    func count() {
        let viewModel = makeViewModel()

        viewModel.nickname = "  콩이   누나 "

        #expect(viewModel.count == 5)
        #expect(viewModel.maxLength == 30)
    }

    @Test("적었다가 모두 지우면 입력을 멈춘 뒤에만 빈 오류를 보여 준다 [#17 AC-17]")
    func emptyAfterPause() async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)

        viewModel.nickname = "태"
        viewModel.nickname = ""
        await settle()
        #expect(viewModel.visibleError == nil)

        gate.open()
        await settle()
        #expect(viewModel.visibleError == .empty)
    }

    @Test("공백만 적으면 빈 오류다 [#17 AC-17, MEM-7]")
    func blank() async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)

        viewModel.nickname = "   "
        gate.open()
        await settle()

        #expect(viewModel.visibleError == .empty)
    }

    @Test("31자는 입력을 받고 오류를 보여 준다. 30자는 받는다 [#17 AC-18, MEM-7]")
    func tooLong() async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)
        viewModel.selectedIcon = "sun"

        viewModel.nickname = String(repeating: "가", count: 31)
        gate.open()
        await settle()
        #expect(viewModel.nickname.count == 31)
        #expect(viewModel.visibleError == .tooLong)
        #expect(!viewModel.canSubmit)

        viewModel.nickname = String(repeating: "가", count: 30)
        #expect(viewModel.visibleError == nil)
        #expect(viewModel.canSubmit)
    }

    @Test("허용하지 않는 문자는 문자 오류다 [#17 AC-19, MEM-8]")
    func invalidCharacters() async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)

        viewModel.nickname = "누나!"
        gate.open()
        await settle()

        #expect(viewModel.visibleError == .invalidCharacters)
    }

    @Test("입력을 이어 가면 앞의 대기를 버리고 마지막 값만 판정한다 [#17 AC-17·19]")
    func debounce() async {
        let gate = Gate()
        let viewModel = makeViewModel(gate: gate)

        viewModel.nickname = "누나!"
        viewModel.nickname = "누나"
        gate.open()
        await settle()

        #expect(viewModel.visibleError == nil)
    }

    @Test("아이콘을 골랐고 닉네임이 맞을 때만 시작하기가 켜진다 [#17 AC-20]")
    func canSubmit() {
        let viewModel = makeViewModel()

        viewModel.nickname = "태풍"
        #expect(!viewModel.canSubmit)

        viewModel.selectedIcon = "cloud"
        #expect(viewModel.canSubmit)

        viewModel.nickname = "ㅋㅋ"
        #expect(!viewModel.canSubmit)
    }

    @Test("시작하기를 누르면 줄인 닉네임으로 가입하고 토큰을 저장한 뒤 가족 시작으로 간다 [#17 AC-21]")
    func submit() async throws {
        let api = MockApiClient(socialAccountSignedUp: false)
        let store = InMemoryTokenStore()
        var destination: LaunchDestination?
        let viewModel = makeViewModel(api: api, store: store, onSignedUp: { destination = $0 })
        viewModel.selectedIcon = "cloud"
        viewModel.nickname = "  콩이   누나 "

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(destination == .familyStart)
        #expect(await store.load() != nil)
        let me = try await api.me()
        #expect(me.nickname == "콩이 누나")
        #expect(me.icon == "cloud")
    }

    @Test("가입이 실패하면 저장하지 못했어요를 보여 주고 적은 내용은 그대로다 [#17 AC-22]")
    func submitFailed() async {
        let api = MockApiClient(socialAccountSignedUp: false)
        await api.simulateFailure(URLError(.notConnectedToInternet))
        var moved = false
        let viewModel = makeViewModel(api: api, onSignedUp: { _ in moved = true })
        viewModel.selectedIcon = "cloud"
        viewModel.nickname = "태풍"

        viewModel.submit()
        await viewModel.submitTask?.value

        #expect(viewModel.showsSaveFailure)
        #expect(!moved)
        #expect(viewModel.nickname == "태풍")
        #expect(viewModel.selectedIcon == "cloud")
        #expect(!viewModel.isSubmitting)
    }

    @Test("저장하지 못했어요에서 다시 시도하면 다시 가입한다 [#17 AC-22]")
    func retry() async {
        let api = MockApiClient(socialAccountSignedUp: false)
        await api.simulateFailure(ApiError.server)
        var destination: LaunchDestination?
        let viewModel = makeViewModel(api: api, onSignedUp: { destination = $0 })
        viewModel.selectedIcon = "cloud"
        viewModel.nickname = "태풍"
        viewModel.submit()
        await viewModel.submitTask?.value

        await api.simulateFailure(nil)
        viewModel.retry()
        await viewModel.submitTask?.value

        #expect(!viewModel.showsSaveFailure)
        #expect(destination == .familyStart)
    }

    @Test("가입 중에 다시 눌러도 한 번만 보낸다 [#17 AC-21]")
    func doubleSubmit() async {
        let viewModel = makeViewModel()
        viewModel.selectedIcon = "cloud"
        viewModel.nickname = "태풍"

        viewModel.submit()
        let first = viewModel.submitTask
        viewModel.submit()

        #expect(viewModel.submitTask == first)
        await first?.value
    }
}

@MainActor
struct SplashAndFlowTests {
    @Test("확인이 끝나면 정한 곳으로 간다 [#17 AC-1·3]", arguments: [
        (AuthTokens?.none, LaunchDestination.login),
        (AuthTokens(accessToken: "a", refreshToken: "r"), LaunchDestination.main),
    ])
    func splash(tokens: AuthTokens?, expected: LaunchDestination) async {
        var destination: LaunchDestination?
        let viewModel = SplashViewModel(
            auth: AuthRepository(api: MockApiClient(), tokenStore: InMemoryTokenStore(tokens: tokens)),
            onFinish: { destination = $0 }
        )

        await viewModel.start()

        #expect(destination == expected)
    }

    @Test("확인하지 못하면 스플래시에 머물고 오류를 남긴다 [#17, #37]")
    func splashOffline() async {
        let api = MockApiClient()
        await api.simulateFailure(URLError(.notConnectedToInternet))
        var moved = false
        let viewModel = SplashViewModel(
            auth: AuthRepository(
                api: api,
                tokenStore: InMemoryTokenStore(tokens: AuthTokens(accessToken: "a", refreshToken: "r"))
            ),
            onFinish: { _ in moved = true }
        )

        await viewModel.start()

        #expect(!moved)
        #expect(viewModel.error == .offline)
    }

    @Test("가입을 시작하면 약관을 열고, 동의하면 가입 프로필을 연다 [#17 AC-7·13]")
    func signupFlow() {
        let flow = AppFlow(phase: .onboarding)

        flow.startSignup(provider: .kakao, providerToken: "t")
        #expect(flow.onboardingPath == [.terms])
        #expect(flow.signupDraft == SignupDraft(provider: .kakao, providerToken: "t"))

        flow.agreeToTerms()
        #expect(flow.onboardingPath == [.terms, .signupProfile])

        flow.agreeToTerms()
        #expect(flow.onboardingPath == [.terms, .signupProfile])
    }

    @Test("약관에서 로그인 화면으로 돌아오면 소셜 토큰이 든 가입 초안을 지운다 [#17 AC-24]")
    func backToLoginClearsDraft() {
        let flow = AppFlow(phase: .onboarding)
        flow.startSignup(provider: .kakao, providerToken: "t")
        flow.agreeToTerms()

        flow.onboardingPath.removeLast()
        #expect(flow.signupDraft != nil)

        flow.onboardingPath.removeLast()
        #expect(flow.signupDraft == nil)
    }

    @Test("가입을 마치면 가족 시작으로 가고 가입 초안을 지운다 [#17 AC-21, MEM-3]")
    func finishSignup() {
        let flow = AppFlow(phase: .onboarding)
        flow.startSignup(provider: .apple, providerToken: "t")
        flow.agreeToTerms()

        flow.go(to: .familyStart)

        #expect(flow.phase == .familyStart)
        #expect(flow.onboardingPath.isEmpty)
        #expect(flow.signupDraft == nil)
    }

    @Test("갈 곳마다 단계가 정해진다 [#17 AC-1~3]", arguments: [
        (LaunchDestination.login, AppPhase.onboarding),
        (LaunchDestination.familyStart, AppPhase.familyStart),
        (LaunchDestination.main, AppPhase.main),
    ])
    func phases(destination: LaunchDestination, phase: AppPhase) {
        let flow = AppFlow()

        flow.go(to: destination)

        #expect(flow.phase == phase)
    }

    @Test("가입 초안의 설명 문자열에 소셜 토큰이 없다 [#17 AC-26]")
    func draftRedacted() {
        #expect(!String(describing: SignupDraft(provider: .kakao, providerToken: "secret-token"))
            .contains("secret-token"))
    }
}

struct SplashPopTests {
    @Test("스플래시 마스코트는 0.6배에서 1.05배로 커졌다가 1배로 돌아오고, 모두 0.5초다 [#17 AC-5, M13-Splash]")
    func pop() {
        let steps = SplashPop.steps(reduceMotion: false)

        #expect(SplashPop.start == 0.6)
        #expect(steps.map(\.scale) == [1.05, 1])
        #expect(steps.map(\.duration).reduce(0, +) == Motion.progress)
    }

    @Test("동작 줄이기가 켜지면 마스코트는 튀지 않고 1배로 멈춘다 [#17 AC-5, M13-Splash]")
    func reduceMotion() {
        #expect(SplashPop.steps(reduceMotion: true).isEmpty)
    }
}
