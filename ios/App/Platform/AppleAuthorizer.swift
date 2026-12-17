import AuthenticationServices
import UIKit
import YakCore

/// Sign in with Apple(#42). 이름과 이메일은 요청하지 않는다(MEM-12). 테스트는 가짜를 넣는다.
@MainActor
protocol AppleAuthorizer: Sendable {
    func authorize() async throws(SocialLoginError) -> AppleCredential
}

/// Apple Developer Team ID. Info.plist의 `YakAppleTeamID`다. 비었거나 임시 값이면 nil이다(docs/credentials.md).
enum AppleTeamID {
    static func value(_ raw: Any?) -> String? {
        guard let id = raw as? String, !id.isEmpty, !id.hasPrefix("PLACEHOLDER_") else { return nil }
        return id
    }
}

#if DEBUG
    /// Team ID가 없을 때의 목. 늘 성공한다(AC-4).
    struct MockAppleAuthorizer: AppleAuthorizer {
        func authorize() async throws(SocialLoginError) -> AppleCredential {
            AppleCredential(
                authorizationCode: "PLACEHOLDER_APPLE_CODE",
                identityToken: "PLACEHOLDER_APPLE_TOKEN"
            )
        }
    }
#endif

struct LiveAppleAuthorizer: AppleAuthorizer {
    func authorize() async throws(SocialLoginError) -> AppleCredential {
        try await AppleAuthorizationSession().start().get()
    }

    /// 이름과 이메일(`requestedScopes`)은 요청하지 않는다(MEM-12).
    nonisolated static func request() -> ASAuthorizationAppleIDRequest {
        ASAuthorizationAppleIDProvider().createRequest()
    }

    nonisolated static func credential(
        identityToken: Data?,
        authorizationCode: Data?
    ) -> Result<AppleCredential, SocialLoginError> {
        guard
            let token = identityToken.flatMap({ String(data: $0, encoding: .utf8) }),
            let code = authorizationCode.flatMap({ String(data: $0, encoding: .utf8) })
        else { return .failure(.failed) }
        return .success(AppleCredential(authorizationCode: code, identityToken: token))
    }

    /// 창을 닫아도 `.unknown`이 오는 기기가 있다(Apple ID에 로그인하지 않음). 탈퇴는 되돌리지 못해 취소로 본다.
    nonisolated static func socialError(_ error: any Error) -> SocialLoginError {
        switch (error as? ASAuthorizationError)?.code {
        case .canceled, .unknown: .canceled
        default: .failed
        }
    }
}

/// 로그인 창 하나의 요청. 끝날 때까지 `start`가 자신과 컨트롤러를 붙든다.
@MainActor
private final class AppleAuthorizationSession: NSObject {
    private var continuation: CheckedContinuation<Result<AppleCredential, SocialLoginError>, Never>?
    private var controller: ASAuthorizationController?

    func start() async -> Result<AppleCredential, SocialLoginError> {
        await withCheckedContinuation { continuation in
            self.continuation = continuation
            let controller = ASAuthorizationController(authorizationRequests: [LiveAppleAuthorizer.request()])
            controller.delegate = self
            controller.presentationContextProvider = self
            self.controller = controller
            controller.performRequests()
        }
    }

    private func finish(_ result: Result<AppleCredential, SocialLoginError>) {
        continuation?.resume(returning: result)
        continuation = nil
        controller = nil
    }
}

extension AppleAuthorizationSession: ASAuthorizationControllerDelegate {
    func authorizationController(
        controller: ASAuthorizationController,
        didCompleteWithAuthorization authorization: ASAuthorization
    ) {
        let credential = authorization.credential as? ASAuthorizationAppleIDCredential
        finish(LiveAppleAuthorizer.credential(
            identityToken: credential?.identityToken,
            authorizationCode: credential?.authorizationCode
        ))
    }

    func authorizationController(controller: ASAuthorizationController, didCompleteWithError error: any Error) {
        finish(.failure(LiveAppleAuthorizer.socialError(error)))
    }
}

extension AppleAuthorizationSession: ASAuthorizationControllerPresentationContextProviding {
    func presentationAnchor(for controller: ASAuthorizationController) -> ASPresentationAnchor {
        let windows = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap(\.windows)
        return windows.first(where: \.isKeyWindow) ?? ASPresentationAnchor()
    }
}
