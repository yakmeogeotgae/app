import Observation
import YakCore

/// B5-JoinConfirm. 가족 이름을 보여 주고 확인받아야 참여한다(FAM-13).
@Observable
@MainActor
final class JoinConfirmViewModel {
    let check: InviteCheck
    let code: String
    private(set) var isJoining = false
    private(set) var showsSaveFailure = false

    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let onJoined: @MainActor (Family) -> Void
    @ObservationIgnored private let onRejected: @MainActor (JoinRejection) -> Void
    @ObservationIgnored private(set) var joinTask: Task<Void, Never>?
    /// 화면이 사라졌는지. 사라진 뒤의 거절과 실패는 버린다
    @ObservationIgnored private var isGone = false
    @ObservationIgnored private let requests: FamilyRequestGate

    init(
        check: InviteCheck,
        code: String,
        family: FamilyRepository,
        requests: FamilyRequestGate = FamilyRequestGate(),
        onJoined: @escaping @MainActor (Family) -> Void,
        onRejected: @escaping @MainActor (JoinRejection) -> Void
    ) {
        self.check = check
        self.code = code
        self.family = family
        self.requests = requests
        self.onJoined = onJoined
        self.onRejected = onRejected
    }

    /// 요청은 한 번만 보낸다(AC-28). 앞 화면의 참여가 아직 진행 중이어도 보내지 않는다.
    var canJoin: Bool {
        !isJoining && !requests.isBusy
    }

    func join() {
        guard !isJoining, requests.begin() else { return }
        isJoining = true
        // 화면이 먼저 사라져도 잠금이 남지 않게, 푸는 일은 Task가 맡는다
        let requests = requests
        joinTask = Task { [weak self] in
            defer { requests.end() }
            await self?.performJoin()
        }
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        join()
    }

    /// 화면이 사라졌다. 참여 요청은 멈추지 않는다. 서버가 참여를 처리했는데 앱이 모르면 안 되기 때문이다.
    func cancel() {
        isGone = true
    }

    private func performJoin() async {
        defer { isJoining = false }
        do {
            let outcome = try await family.join(check, code: code)
            if case let .joined(joined) = outcome {
                // 서버에서 이미 참여했으므로 화면을 떠났어도 그 가족으로 들어간다(AC-28).
                onJoined(joined)
                return
            }
            // 거절은 화면을 떠났으면 버린다. 떠난 흐름의 경로를 바꾸지 않는다.
            guard !isGone else { return }
            switch outcome {
            case .joined: break
            case .invalidCode: onRejected(.invalidCode)
            case .banned: onRejected(.banned)
            case let .limited(until): onRejected(.limited(until: until))
            }
        } catch {
            guard !isGone else { return }
            showsSaveFailure = true
        }
    }
}
