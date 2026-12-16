import Foundation
import Observation
import YakCore
import YakDesign

/// B2-JoinCode. 6자리를 다 넣으면 바로 코드의 가족을 확인한다(FAM-11, FAM-13, FAM-14, FAM-21).
@Observable
@MainActor
final class JoinCodeViewModel {
    /// 칸의 코드. `CodeInput`이 대문자로 바꾸고 영문·숫자만 남긴다. 다시 입력하면 오류가 사라진다(AC-21)
    var code: String = "" {
        didSet {
            if !code.isEmpty, code != oldValue {
                error = nil
            }
        }
    }

    private(set) var error: JoinRejection?
    /// 입력을 막은 동안 풀리는 시각(FAM-21)
    private(set) var lockedUntil: Date?
    /// 풀리기까지 남은 초. 1초마다 줄어든다
    private(set) var remainingSeconds = 0
    private(set) var isChecking = false
    private(set) var showsSaveFailure = false
    /// 이미 참여한 가족. 다이얼로그로 알린다(FAM-13)
    private(set) var alreadyJoined: Family?

    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private let tick: @Sendable () async throws -> Void
    @ObservationIgnored private let onFound: @MainActor (InviteCheck, String) -> Void
    @ObservationIgnored private let onEnter: @MainActor (Family) -> Void
    @ObservationIgnored private var lastCode = ""
    @ObservationIgnored private let hold: @Sendable (Duration) async throws -> Void
    @ObservationIgnored private(set) var clearTask: Task<Void, Never>?
    @ObservationIgnored private(set) var checkTask: Task<Void, Never>?
    @ObservationIgnored private(set) var lockTask: Task<Void, Never>?

    /// - Parameter tick: 카운트다운의 1초. 앱은 1초를 기다리고, 테스트는 시계를 옮긴다.
    init(
        family: FamilyRepository,
        clock: AppClock,
        tick: @escaping @Sendable () async throws -> Void,
        onFound: @escaping @MainActor (InviteCheck, String) -> Void,
        onEnter: @escaping @MainActor (Family) -> Void,
        hold: @escaping @Sendable (Duration) async throws -> Void = { try await Task.sleep(for: $0) }
    ) {
        self.family = family
        self.clock = clock
        self.tick = tick
        self.onFound = onFound
        self.onEnter = onEnter
        self.hold = hold
    }

    var isLocked: Bool {
        lockedUntil != nil
    }

    var isError: Bool {
        error != nil
    }

    /// 칸 아래의 빨간 문구(10-exceptions 2절, 위키 `features/family.md`)
    var errorMessage: String? {
        switch error {
        case .invalidCode: String(localized: "join_error_invalid")
        case .banned: String(localized: "join_error_banned")
        case .limited, nil: nil
        }
    }

    /// 잠금의 남은 시간 문구(FAM-21)
    var lockMessage: String {
        String(localized: "join_locked_remaining \(remainingSeconds / 60) \(remainingSeconds % 60)")
    }

    /// 이미 참여한 가족 다이얼로그의 본문(FAM-13)
    func alreadyJoinedMessage(_ family: Family) -> String {
        String(localized: "join_already_message \(family.name)")
    }

    /// `CodeInput`이 6자리가 찼을 때 부른다(AC-20).
    func submit(_ code: String) {
        guard !isChecking, !isLocked, code.count == 6 else { return }
        isChecking = true
        lastCode = code
        clearTask?.cancel()
        checkTask = Task { [weak self] in
            await self?.performCheck(code)
        }
    }

    /// 참여 확인 화면에서 거절돼 돌아왔다(AC-30). 칸을 비우고 거절을 보여 준다.
    func apply(_ rejection: JoinRejection) {
        code = ""
        switch rejection {
        case let .limited(until):
            lock(until: until)
        case .invalidCode, .banned:
            error = rejection
        }
    }

    /// 이미 참여한 가족 다이얼로그의 확인(AC-23)
    func confirmAlreadyJoined() {
        guard let joined = alreadyJoined else { return }
        alreadyJoined = nil
        checkTask = Task { [weak self] in
            // 사용자가 고른 가족이라 저장한 뒤에는 화면을 떠났어도 그 가족으로 간다.
            await self?.family.select(joined)
            self?.onEnter(joined)
        }
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        submit(lastCode)
    }

    func cancel() {
        checkTask?.cancel()
        lockTask?.cancel()
        clearTask?.cancel()
    }

    /// 틀린 코드를 0.6초 보인 뒤 비운다(12-motion M12). 그 전에 글자를 고치면 오류가 사라지고 비우지 않는다.
    private func reject(_ rejection: JoinRejection, code submitted: String) {
        error = rejection
        let hold = hold
        clearTask = Task { [weak self] in
            do {
                try await hold(.seconds(ComponentMotion.codeErrorHold))
            } catch {
                return
            }
            guard let self, error != nil, code == submitted else { return }
            code = ""
        }
    }

    private func performCheck(_ code: String) async {
        defer { isChecking = false }
        do {
            let outcome = try await family.checkInvite(code: code)
            // 확인 중에 화면을 떠났으면 결과를 버린다. 떠난 흐름에 화면을 쌓지 않는다.
            guard !Task.isCancelled else { return }
            switch outcome {
            case let .found(check):
                self.code = ""
                onFound(check, code)
            case let .alreadyJoined(joined):
                alreadyJoined = joined
            case .invalidCode:
                reject(.invalidCode, code: code)
            case .banned:
                reject(.banned, code: code)
            case let .limited(until):
                apply(.limited(until: until))
            }
        } catch {
            // 오프라인, 5xx. 코드는 그대로 두고 다시 시도하게 한다(10-exceptions 7절).
            guard !Task.isCancelled else { return }
            showsSaveFailure = true
        }
    }

    private func lock(until: Date) {
        error = .limited(until: until)
        lockedUntil = until
        lockTask?.cancel()
        lockTask = Task { [weak self] in
            await self?.countDown(to: until)
        }
    }

    /// 풀리는 시각이 되면 잠금을 풀고 칸을 비운다(10-exceptions 2절 "0초가 되면 자동으로 풀어요").
    private func countDown(to until: Date) async {
        while true {
            let left = until.timeIntervalSince(clock.now)
            guard left > 0 else { break }
            remainingSeconds = Int(left.rounded(.up))
            do {
                try await tick()
            } catch {
                return // 화면이 사라짐
            }
        }
        lockedUntil = nil
        remainingSeconds = 0
        error = nil
        code = ""
    }
}
