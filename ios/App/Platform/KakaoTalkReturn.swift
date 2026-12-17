import Foundation

/// 카카오톡 로그인을 한 번만 끝낸다. SDK는 리다이렉트 주소를 받을 때만 콜백을 불러서, 카카오톡에서 아무것도 누르지 않고
/// 돌아오면 기다림이 끝나지 않는다. 그때는 취소로 끝낸다(spec #41 AC-3).
@MainActor
final class KakaoTalkReturn {
    private var completion: ((Result<String, any Error>) -> Void)?
    private var hasLeft = false
    private var hasRedirect = false
    private let canceled: any Error
    /// 앱이 앞으로 온 뒤 리다이렉트 주소를 기다리는 시간
    private let grace: @Sendable () async -> Void

    init(
        canceled: any Error,
        grace: @escaping @Sendable () async -> Void,
        completion: @escaping (Result<String, any Error>) -> Void
    ) {
        self.canceled = canceled
        self.grace = grace
        self.completion = completion
    }

    /// 이미 끝났으면 false다
    @discardableResult
    func finish(_ result: Result<String, any Error>) -> Bool {
        guard let completion else { return false }
        self.completion = nil
        completion(result)
        return true
    }

    func didLeave() {
        hasLeft = true
    }

    func didRedirect() {
        hasRedirect = true
    }

    /// 앱이 다시 앞으로 왔다. 리다이렉트를 받았으면 토큰 요청이 남아 있어 SDK의 콜백을 기다린다.
    func didReturn() async {
        guard hasLeft else { return }
        await grace()
        if !hasRedirect {
            finish(.failure(canceled))
        }
    }
}
