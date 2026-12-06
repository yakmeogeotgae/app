import Observation
import YakCore

/// H1-Splash. 로그인 상태를 확인하고 갈 곳을 정한다(04 6절).
@Observable
@MainActor
final class SplashViewModel {
    /// 확인하지 못한 이유. 전체 화면 오류는 #37에서 보여 준다. 그때까지 스플래시에 머문다
    private(set) var error: AppError?

    @ObservationIgnored private let auth: AuthRepository
    @ObservationIgnored private let family: FamilyRepository?
    @ObservationIgnored private let prepare: @Sendable () async -> Void
    @ObservationIgnored private let onFinish: @MainActor (LaunchDestination) -> Void
    @ObservationIgnored private let onRemoved: @MainActor ([RemovalNotice]) -> Void

    /// - Parameters:
    ///   - family: 로그인돼 있으면 내보내짐 안내를 확인한다(NOTI-6). nil이면 확인하지 않는다
    ///   - prepare: 확인 전에 할 일. 디버그 빌드의 `-YakSession`이 토큰을 지우거나 넣는다.
    init(
        auth: AuthRepository,
        family: FamilyRepository? = nil,
        prepare: @escaping @Sendable () async -> Void = {},
        onFinish: @escaping @MainActor (LaunchDestination) -> Void,
        onRemoved: @escaping @MainActor ([RemovalNotice]) -> Void = { _ in }
    ) {
        self.auth = auth
        self.family = family
        self.prepare = prepare
        self.onFinish = onFinish
        self.onRemoved = onRemoved
    }

    /// 화면의 `.task`가 부른다. 화면이 사라지면 취소된다.
    func start() async {
        await prepare()
        do {
            let destination = try await auth.restore()
            // 안내를 불러오지 못하면 안내 없이 넘어간다. 다음에 열 때 다시 확인한다(spec #18 "AI가 정한 것").
            let notices = destination == .login ? [] : await (try? family?.removalNotices()) ?? []
            guard !Task.isCancelled else { return }
            if notices.isEmpty {
                onFinish(destination)
            } else {
                onRemoved(notices)
            }
        } catch {
            self.error = error
        }
    }
}
