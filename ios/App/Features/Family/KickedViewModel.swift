import Observation
import YakCore

/// B6-Kicked. 내보내진 가족마다 한 번씩 알려 준다(NOTI-6).
@Observable
@MainActor
final class KickedViewModel {
    private(set) var notices: [RemovalNotice]
    private(set) var isWorking = false
    private(set) var showsSaveFailure = false

    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let onFinished: @MainActor (Family?) -> Void
    @ObservationIgnored private(set) var confirmTask: Task<Void, Never>?

    /// - Parameter onFinished: 안내를 모두 확인했다. 속한 가족이 있으면 지금 가족, 없으면 nil이다
    init(notices: [RemovalNotice], family: FamilyRepository, onFinished: @escaping @MainActor (Family?) -> Void) {
        self.notices = notices
        self.family = family
        self.onFinished = onFinished
    }

    var notice: RemovalNotice? {
        notices.first
    }

    func confirm() {
        guard !isWorking, let notice else { return }
        isWorking = true
        confirmTask = Task { [weak self] in
            await self?.performConfirm(notice)
        }
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        confirm()
    }

    /// 화면이 사라지면 작업을 멈춘다. 서버의 확인 처리는 다시 확인해도 성공이다(404를 성공으로 본다).
    func cancel() {
        confirmTask?.cancel()
    }

    private func performConfirm(_ notice: RemovalNotice) async {
        defer { isWorking = false }
        do {
            try await family.confirmRemoval(notice)
            guard notices.count == 1 else {
                notices.removeFirst()
                return
            }
            // 마지막 안내는 갈 가족을 읽은 뒤에 지운다. 읽지 못하면 안내를 남겨 `다시 시도`가 처음부터 다시 한다.
            let next = try await family.currentFamily()
            guard !Task.isCancelled else { return }
            notices.removeFirst()
            onFinished(next)
        } catch {
            showsSaveFailure = true
        }
    }
}
