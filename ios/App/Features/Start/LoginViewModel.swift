import Observation
import YakCore

/// App-1-Login. 소셜 로그인 뒤 회원이면 들어가고, 아니면 가입을 시작한다(MEM-1, MEM-3).
@Observable
@MainActor
final class LoginViewModel {
    /// 로그인 중. 다시 눌러도 요청을 보내지 않는다(AC-10)
    private(set) var isSigningIn = false
    /// 로그인하지 못한 수단. 있으면 다이얼로그를 보여 준다(AC-9)
    private(set) var failedProvider: SocialProvider?

    @ObservationIgnored private let socialLogin: any SocialLoginClient
    @ObservationIgnored private let auth: AuthRepository
    @ObservationIgnored private let onSignedIn: @MainActor (LaunchDestination) -> Void
    @ObservationIgnored private let onNeedsSignup: @MainActor (SocialProvider, String) -> Void
    @ObservationIgnored private(set) var signInTask: Task<Void, Never>?

    init(
        socialLogin: any SocialLoginClient,
        auth: AuthRepository,
        onSignedIn: @escaping @MainActor (LaunchDestination) -> Void,
        onNeedsSignup: @escaping @MainActor (SocialProvider, String) -> Void
    ) {
        self.socialLogin = socialLogin
        self.auth = auth
        self.onSignedIn = onSignedIn
        self.onNeedsSignup = onNeedsSignup
    }

    func signIn(with provider: SocialProvider) {
        guard !isSigningIn else { return }
        isSigningIn = true
        signInTask = Task { [weak self] in
            await self?.performSignIn(with: provider)
        }
    }

    func dismissFailure() {
        failedProvider = nil
    }

    func cancel() {
        signInTask?.cancel()
    }

    private func performSignIn(with provider: SocialProvider) async {
        defer { isSigningIn = false }
        let providerToken: String
        do {
            providerToken = try await socialLogin.signIn(with: provider)
        } catch .canceled {
            return // 취소하면 조용히 머문다(10-exceptions 1절)
        } catch {
            failedProvider = provider
            return
        }
        do {
            let outcome = try await auth.login(provider: provider, providerToken: providerToken)
            guard !Task.isCancelled else { return }
            switch outcome {
            case let .signedIn(destination): onSignedIn(destination)
            case .needsSignup: onNeedsSignup(provider, providerToken)
            }
        } catch {
            // 소셜 로그인 확인에 실패하면 안내를 보여 주고 다시 시작한다(features/member-login.md).
            failedProvider = provider
        }
    }
}
