import Foundation

/// 테스트가 직접 여는 문. 오류 지연(0.4초)을 대신한다.
final class Gate: Sendable {
    private let stream: AsyncStream<Void>
    private let continuation: AsyncStream<Void>.Continuation

    init() {
        (stream, continuation) = AsyncStream<Void>.makeStream()
    }

    func wait() async throws {
        for await _ in stream {
            return
        }
        try Task.checkCancellation()
    }

    func open() {
        continuation.yield()
    }
}
