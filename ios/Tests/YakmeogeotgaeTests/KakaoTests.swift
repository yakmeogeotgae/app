import KakaoSDKCommon
import Testing
import YakCore
@testable import Yakmeogeotgae

@MainActor
private final class FakeKakao: KakaoGateway {
    struct Failure: Error {}
    struct Cancel: Error {}

    var talk: Result<String, any Error> = .success("talk-token")
    var account: Result<String, any Error> = .success("account-token")
    var shareFails = false
    var shareGate: Gate?
    private(set) var calls: [String] = []

    func loginWithTalk() async throws -> String {
        calls.append("talk")
        return try talk.get()
    }

    func loginWithAccount() async throws -> String {
        calls.append("account")
        return try account.get()
    }

    func clearToken() {
        calls.append("clear")
    }

    func isCancel(_ error: any Error) -> Bool {
        error is Cancel
    }

    func shareText(_ text: String) async throws {
        calls.append("share \(text)")
        try await shareGate?.wait()
        if shareFails {
            throw Failure()
        }
    }
}

@MainActor
struct KakaoLoginTests {
    private let kakao = FakeKakao()

    private func signIn(_ provider: SocialProvider = .kakao) async throws(SocialLoginError) -> String {
        try await KakaoSocialLoginClient(kakao: kakao, others: MockSocialLoginClient()).signIn(with: provider)
    }

    @Test("카카오톡이 있으면 카카오톡으로 로그인하고 SDK의 토큰을 지운다 [#41 AC-1, AC-5]")
    func talk() async throws {
        #expect(try await signIn() == "talk-token")
        #expect(kakao.calls == ["talk", "clear"])
    }

    @Test("카카오톡이 없거나 로그인이 실패하면 카카오계정으로 로그인한다 [#41 AC-2]")
    func talkFails() async throws {
        kakao.talk = .failure(FakeKakao.Failure())
        #expect(try await signIn() == "account-token")
        #expect(kakao.calls == ["talk", "account", "clear"])
    }

    @Test("카카오톡에서 취소하면 카카오계정을 열지 않는다 [#41 AC-3]")
    func talkCanceled() async {
        kakao.talk = .failure(FakeKakao.Cancel())
        await #expect(throws: SocialLoginError.canceled) { try await signIn() }
        #expect(kakao.calls == ["talk"])
    }

    @Test("카카오계정에서 취소하면 취소다 [#41 AC-3]")
    func accountCanceled() async {
        kakao.talk = .failure(FakeKakao.Failure())
        kakao.account = .failure(FakeKakao.Cancel())
        await #expect(throws: SocialLoginError.canceled) { try await signIn() }
    }

    @Test("취소가 아닌 오류는 실패다 [#41 AC-4]")
    func failed() async {
        kakao.talk = .failure(FakeKakao.Failure())
        kakao.account = .failure(FakeKakao.Failure())
        await #expect(throws: SocialLoginError.failed) { try await signIn() }
    }

    @Test("Apple은 카카오 SDK를 부르지 않는다 [#41]")
    func apple() async throws {
        #expect(try await signIn(.apple) == "PLACEHOLDER_APPLE_TOKEN")
        #expect(kakao.calls.isEmpty)
    }

    @Test("SDK의 취소와 동의 거절만 취소로 본다 [#41 AC-3, AC-4]")
    func sdkCancel() {
        let gateway = LiveKakaoGateway()
        #expect(gateway.isCancel(SdkError(reason: .Cancelled)))
        #expect(gateway.isCancel(SdkError.AuthFailed(reason: .AccessDenied, errorInfo: nil)))
        #expect(!gateway.isCancel(SdkError(reason: .Unknown)))
        #expect(!gateway.isCancel(FakeKakao.Failure()))
    }

    @Test("비었거나 임시 값인 앱 키는 없는 것으로 본다 [#41 AC-6]", arguments: [
        ("", nil), ("PLACEHOLDER_KAKAO_NATIVE_APP_KEY", nil), ("abc123", "abc123"),
    ])
    func appKey(raw: String, expected: String?) {
        #expect(KakaoAppKey.value(raw) == expected)
    }
}

@MainActor
struct InviteShareTests {
    private final class Sheet {
        var texts: [String] = []
    }

    private let kakao = FakeKakao()
    private let sheet = Sheet()

    private func send(kakao: (any KakaoGateway)?) async {
        await InviteShare(kakao: kakao, systemSheet: { [sheet] in sheet.texts.append($0) }).send("초대")
    }

    @Test("카카오톡이 있으면 카카오톡 공유로 보낸다 [#41 AC-8]")
    func talk() async {
        await send(kakao: kakao)
        #expect(kakao.calls == ["share 초대"])
        #expect(sheet.texts.isEmpty)
    }

    @Test("보내는 중에 다시 누르면 무시한다 [#41 AC-8]")
    func twice() async {
        let gate = Gate()
        kakao.shareGate = gate
        let share = InviteShare(kakao: kakao, systemSheet: { _ in })
        let first = Task { await share.send("초대") }
        while kakao.calls.isEmpty {
            await Task.yield()
        }
        await share.send("초대")
        gate.open()
        await first.value
        #expect(kakao.calls == ["share 초대"])
    }

    @Test("앱 키가 없으면 시스템 공유 시트를 연다 [#41 AC-9]")
    func noKey() async {
        await send(kakao: nil)
        #expect(sheet.texts == ["초대"])
    }

    @Test("카카오톡이 없거나 공유가 실패하면 시스템 공유 시트를 연다 [#41 AC-9]")
    func shareFails() async {
        kakao.shareFails = true
        await send(kakao: kakao)
        #expect(sheet.texts == ["초대"])
    }
}

@MainActor
struct KakaoWiringTests {
    private func dependencies(key: String, arguments: [String] = []) -> AppDependencies {
        AppDependencies.live(arguments: arguments, infoDictionary: ["YakKakaoAppKey": key])
    }

    @Test("앱 키가 있으면 로그인과 공유가 카카오 SDK다 [#41 AC-1, AC-8]")
    func withKey() {
        let dependencies = dependencies(key: "abc123")
        #expect(dependencies.socialLogin is KakaoSocialLoginClient)
        #expect(dependencies.kakao != nil)
    }

    @Test("앱 키가 임시 값이거나 시작 인자가 있으면 목이다 [#41 AC-6, AC-9]")
    func withoutKey() {
        for dependencies in [
            dependencies(key: "PLACEHOLDER_KAKAO_NATIVE_APP_KEY"),
            dependencies(key: "abc123", arguments: ["-YakSession", "none"]),
        ] {
            #expect(dependencies.socialLogin is MockSocialLoginClient)
            #expect(dependencies.kakao == nil)
        }
    }
}

@MainActor
struct KakaoTalkReturnTests {
    private final class Results {
        var values: [String] = []
    }

    private struct Canceled: Error {}

    private let results = Results()

    private func talk() -> KakaoTalkReturn {
        KakaoTalkReturn(canceled: Canceled(), grace: {}) { [results] result in
            switch result {
            case let .success(token): results.values.append(token)
            case .failure: results.values.append("canceled")
            }
        }
    }

    @Test("카카오톡에서 아무것도 누르지 않고 돌아오면 취소다 [#41 AC-3]")
    func returnedWithoutRedirect() async {
        let talk = talk()
        talk.didLeave()
        await talk.didReturn()
        #expect(results.values == ["canceled"])
        #expect(!talk.finish(.success("late")))
    }

    @Test("리다이렉트를 받았으면 SDK의 결과를 기다린다 [#41 AC-1]")
    func redirected() async {
        let talk = talk()
        talk.didLeave()
        talk.didRedirect()
        await talk.didReturn()
        #expect(results.values.isEmpty)
        #expect(talk.finish(.success("token")))
        #expect(results.values == ["token"])
    }

    @Test("앱을 벗어난 적이 없으면 끝내지 않는다 [#41 AC-3]")
    func notLeft() async {
        await talk().didReturn()
        #expect(results.values.isEmpty)
    }
}
