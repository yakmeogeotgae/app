import Observation
import YakCore

/// H1-Splash. 로그인 상태를 확인하고 갈 곳을 정한다(04 6절).
@Observable
@MainActor
final class SplashViewModel {
    /// 확인하지 못한 이유. 전체 화면 오류는 #37에서 보여 준다. 그때까지 스플래시에 머문다
    private(set) var error: AppError?

    @ObservationIgnored private let auth: AuthRepository
    @ObservationIgnored private let onFinish: @MainActor (LaunchDestination) -> Void

    init(auth: AuthRepository, onFinish: @escaping @MainActor (LaunchDestination) -> Void) {
        self.auth = auth
        self.onFinish = onFinish
    }

    /// 화면의 `.task`가 부른다. 화면이 사라지면 취소된다.
    func start() async {
        do {
            let destination = try await auth.restore()
            guard !Task.isCancelled else { return }
            onFinish(destination)
        } catch {
            self.error = error
        }
    }
}
