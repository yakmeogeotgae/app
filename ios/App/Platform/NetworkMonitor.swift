import Network

/// 인터넷이 이어져 있는지. 바뀔 때마다 값을 준다.
protocol NetworkMonitor: Sendable {
    func connections() -> AsyncStream<Bool>
}

struct PathNetworkMonitor: NetworkMonitor {
    func connections() -> AsyncStream<Bool> {
        AsyncStream { continuation in
            let monitor = NWPathMonitor()
            monitor.pathUpdateHandler = { path in
                continuation.yield(path.status == .satisfied)
            }
            continuation.onTermination = { _ in monitor.cancel() }
            monitor.start(queue: .global(qos: .utility))
        }
    }
}

/// 디버그 상황과 테스트용. `base`가 있으면 그 값을 넘기고, `set`으로 덮는다.
final class SimulatedNetworkMonitor: NetworkMonitor {
    private let stream: AsyncStream<Bool>
    private let continuation: AsyncStream<Bool>.Continuation
    private let base: (any NetworkMonitor)?

    init(base: (any NetworkMonitor)? = nil) {
        self.base = base
        (stream, continuation) = AsyncStream<Bool>.makeStream()
        if base == nil {
            continuation.yield(true)
        }
    }

    /// 구독은 하나만 한다
    func connections() -> AsyncStream<Bool> {
        if let base {
            let continuation = continuation
            Task { // lint: task-ok 디버그 전달은 앱이 사는 동안 이어진다
                for await isConnected in base.connections() {
                    continuation.yield(isConnected)
                }
            }
        }
        return stream
    }

    func set(isConnected: Bool) {
        continuation.yield(isConnected)
    }
}
