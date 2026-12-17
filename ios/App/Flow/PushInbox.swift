import Observation
import YakCore

/// 누른 푸시와 FCM 토큰의 갱신을 화면에 넘긴다. 누른 푸시는 탭 화면에 들어가 열 때까지 남는다(#43 AC-10).
@Observable
@MainActor
final class PushInbox {
    /// 앱 대리자와 화면이 함께 쓴다
    nonisolated static let shared = PushInbox()

    private(set) var pending: PushPayload?
    /// FCM 토큰이 바뀐 횟수. 바뀌면 다시 등록한다(AC-1)
    private(set) var tokenRevision = 0

    nonisolated init(pending: PushPayload? = nil) {
        _pending = pending
    }

    func receive(_ payload: PushPayload) {
        pending = payload
    }

    /// `payload`가 아직 남아 있을 때만 지운다. 그새 누른 다른 푸시는 남긴다
    func consume(_ payload: PushPayload) {
        if pending == payload {
            pending = nil
        }
    }

    func tokenChanged() {
        tokenRevision += 1
    }
}

/// 누른 푸시의 가족으로 바꾸고 화면을 연다(#43 AC-4, AC-9).
@MainActor
enum PushOpener {
    /// 지금 가족이 다르면 바꾸기만 하고, 그 가족의 오늘 화면이 생기면 다시 불려 연다.
    static func open(
        _ payload: PushPayload,
        inbox: PushInbox,
        flow: AppFlow,
        family: FamilyRepository,
        today: TodayViewModel?
    ) async {
        guard let current = flow.currentFamily else { return }
        if current.id != payload.familyId {
            // 속하지 않은 가족이거나 읽지 못하면 화면을 바꾸지 않는다
            let found: Family?
            do {
                found = try await family.families().first { $0.id == payload.familyId }
            } catch AppError.unauthorized {
                // 다시 로그인한 뒤에 연다(AC-10)
                return
            } catch {
                found = nil
            }
            guard !Task.isCancelled, inbox.pending == payload else { return }
            guard let found else {
                inbox.consume(payload)
                return
            }
            await family.select(found)
            flow.showPushTarget(found)
            return
        }
        guard let today, today.family.id == payload.familyId else { return }
        inbox.consume(payload)
        flow.showPushTarget(current)
        today.openPush(payload)
    }
}
