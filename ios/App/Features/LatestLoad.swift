/// 겹친 불러오기는 가장 늦게 시작한 것의 결과를 함께 돌려준다. 앞의 것이 밀려도 당겨서 새로고침은 성공을 안다.
@MainActor
final class LatestLoad {
    private var latest = 0
    private var outcome: Bool?
    private var waiters: [CheckedContinuation<Bool, Never>] = []

    /// `load`는 `isLatest`가 거짓이면 읽은 값을 버린다. 그때 돌려주는 값은 쓰지 않는다.
    func run(_ load: @MainActor (_ isLatest: @MainActor () -> Bool) async -> Bool) async -> Bool {
        latest += 1
        let token = latest
        outcome = nil
        let success = await load { token == latest }
        if token == latest {
            outcome = success
            let resumed = waiters
            waiters = []
            resumed.forEach { $0.resume(returning: success) }
            return success
        }
        return await awaitLatest()
    }

    private func awaitLatest() async -> Bool {
        while true {
            let value: Bool = if let outcome {
                outcome
            } else {
                await withCheckedContinuation { waiters.append($0) }
            }
            let seen = latest
            // 앞 것을 취소하고 곧바로 다시 시작하는 쪽이 먼저 돌게 한 번 양보한다.
            await Task.yield()
            if seen == latest, outcome != nil { return value }
        }
    }
}
