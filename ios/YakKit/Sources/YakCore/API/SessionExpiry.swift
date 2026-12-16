/// 로그인이 만료됐음을 알린다(NOTI-8). 실제 클라이언트는 토큰 갱신이 실패한 401에서 `expire()`를 부른다(#44).
public actor SessionExpiry {
    private var isExpired = false
    private var continuations: [Int: AsyncStream<Void>.Continuation] = [:]
    private var nextId = 0

    public init() {}

    /// 만료될 때마다 하나를 받는다. 이미 만료된 채로 구독하면 바로 하나를 받는다
    public func events() -> AsyncStream<Void> {
        let (stream, continuation) = AsyncStream<Void>.makeStream()
        nextId += 1
        let id = nextId
        continuations[id] = continuation
        continuation.onTermination = { [weak self] _ in
            Task { await self?.remove(id) }
        }
        if isExpired {
            continuation.yield()
        }
        return stream
    }

    public func expire() {
        isExpired = true
        for continuation in continuations.values {
            continuation.yield()
        }
    }

    /// 다시 로그인했다
    public func clear() {
        isExpired = false
    }

    private func remove(_ id: Int) {
        continuations[id] = nil
    }
}
