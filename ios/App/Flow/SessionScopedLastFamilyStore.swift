import os
import YakCore

/// 로그인 세션의 세대 값. 로그아웃과 탈퇴에서 하나 올린다(spec #34 AC-15).
final class SessionCounter: Sendable {
    private let state = OSAllocatedUnfairLock(initialState: 0)

    var value: Int {
        state.withLock { $0 }
    }

    func advance() {
        state.withLock { $0 += 1 }
    }
}

/// 만들 때의 세대 값이 지금과 다르면 쓰지 않는 마지막 가족 저장소.
/// 로그아웃 전에 보낸 가족 요청이 늦게 끝나도 `lastFamilyId`를 다시 쓰지 않는다(#18 보안 리뷰, spec #34 AC-15).
struct SessionScopedLastFamilyStore: LastFamilyStore {
    private let base: any LastFamilyStore
    private let session: SessionCounter
    private let generation: Int

    init(base: any LastFamilyStore, session: SessionCounter) {
        self.base = base
        self.session = session
        generation = session.value
    }

    func load() async -> String? {
        await base.load()
    }

    func save(_ familyId: String) async {
        guard session.value == generation else { return }
        await base.save(familyId)
    }

    func clear() async {
        await base.clear()
    }
}
