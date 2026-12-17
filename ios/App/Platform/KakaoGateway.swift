@preconcurrency import KakaoSDKAuth
@preconcurrency import KakaoSDKCommon
@preconcurrency import KakaoSDKShare
@preconcurrency import KakaoSDKTemplate
@preconcurrency import KakaoSDKUser
import UIKit

/// 카카오 SDK 호출(#41). 로그인과 공유의 분기는 `KakaoSocialLoginClient`와 `InviteShare`가 하고, 테스트는 가짜를 넣는다.
@MainActor
protocol KakaoGateway: Sendable {
    /// 카카오톡으로 로그인하고 액세스 토큰을 준다. 카카오톡이 없으면 오류다
    func loginWithTalk() async throws -> String
    /// 카카오계정(웹)으로 로그인하고 액세스 토큰을 준다
    func loginWithAccount() async throws -> String
    /// SDK가 기기에 저장한 토큰을 지운다. 서버의 토큰은 그대로다(spec #41 AC-5)
    func clearToken()
    /// 사용자가 취소해서 난 오류인지
    func isCancel(_ error: any Error) -> Bool
    /// 카카오톡 공유로 글을 보낸다
    func shareText(_ text: String) async throws
}

/// 카카오 네이티브 앱 키. Info.plist의 `YakKakaoAppKey`다. 비었거나 임시 값이면 nil이다(docs/credentials.md).
enum KakaoAppKey {
    static func value(_ raw: Any?) -> String? {
        guard let key = raw as? String, !key.isEmpty, !key.hasPrefix("PLACEHOLDER_") else { return nil }
        return key
    }
}

/// SDK 시작과 로그인에서 돌아오는 주소. 앱 키가 없으면 아무것도 하지 않는다.
@MainActor
enum KakaoSetup {
    private static var appKey: String? {
        KakaoAppKey.value(Bundle.main.object(forInfoDictionaryKey: "YakKakaoAppKey"))
    }

    /// 카카오톡 로그인을 기다리는 중이면 있다
    static var talkReturn: KakaoTalkReturn?

    static func start() {
        guard let appKey else { return }
        KakaoSDK.initSDK(appKey: appKey)
    }

    static func handle(_ url: URL) {
        guard appKey != nil, AuthApi.isKakaoTalkLoginUrl(url) else { return }
        talkReturn?.didRedirect()
        _ = AuthController.handleOpenUrl(url: url)
    }
}

/// 메서드는 `KakaoSDK.initSDK`를 부른 뒤에만 호출한다.
struct LiveKakaoGateway: KakaoGateway {
    private struct ShareNotOpened: Error {}

    func loginWithTalk() async throws -> String {
        var observers: [any NSObjectProtocol] = []
        defer {
            observers.forEach(NotificationCenter.default.removeObserver)
            KakaoSetup.talkReturn = nil
        }
        return try await withCheckedThrowingContinuation { continuation in
            let talk = KakaoTalkReturn(
                canceled: SdkError(reason: .Cancelled),
                grace: { try? await Task.sleep(for: .seconds(1)) },
                completion: { continuation.resume(with: $0) }
            )
            KakaoSetup.talkReturn = talk
            observers = [
                observe(UIApplication.didEnterBackgroundNotification) { talk.didLeave() },
                observe(UIApplication.didBecomeActiveNotification) {
                    // lint: task-ok 기다림을 끝내는 일은 화면이 바뀌어도 해야 한다
                    Task { await talk.didReturn() }
                },
            ]
            UserApi.shared.loginWithKakaoTalk { @Sendable token, error in
                let result = Self.result(token?.accessToken, error)
                Task { @MainActor in // lint: task-ok SDK의 콜백을 메인 액터로 옮긴다
                    // 취소로 끝낸 뒤에 토큰이 오면 SDK에 남지 않게 지운다(AC-5).
                    if !talk.finish(result), case .success = result {
                        TokenManager.manager.deleteToken()
                    }
                }
            }
        }
    }

    private func observe(
        _ name: Notification.Name,
        _ action: @escaping @MainActor () -> Void
    ) -> any NSObjectProtocol {
        NotificationCenter.default.addObserver(forName: name, object: nil, queue: .main) { _ in
            MainActor.assumeIsolated { action() }
        }
    }

    func loginWithAccount() async throws -> String {
        try await withCheckedThrowingContinuation { continuation in
            UserApi.shared.loginWithKakaoAccount { @Sendable token, error in
                continuation.resume(with: Self.result(token?.accessToken, error))
            }
        }
    }

    func clearToken() {
        TokenManager.manager.deleteToken()
    }

    func isCancel(_ error: any Error) -> Bool {
        switch error as? SdkError {
        case .ClientFailed(reason: .Cancelled, _), .AuthFailed(reason: .AccessDenied, _): true
        default: false
        }
    }

    func shareText(_ text: String) async throws {
        let url: URL = try await withCheckedThrowingContinuation { continuation in
            ShareApi.shared.shareDefault(templatable: TextTemplate(
                text: text,
                link: Link()
            )) { @Sendable result, error in
                continuation.resume(with: Self.result(result?.url, error))
            }
        }
        guard await UIApplication.shared.open(url) else { throw ShareNotOpened() }
    }

    private nonisolated static func result<Value: Sendable>(
        _ value: Value?,
        _ error: (any Error)?
    ) -> Result<Value, any Error> {
        if let value {
            return .success(value)
        }
        return .failure(error ?? SdkError(reason: .Unknown))
    }
}
