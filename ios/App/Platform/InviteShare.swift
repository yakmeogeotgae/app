/// `카카오톡으로 보내기`(10-exceptions 2절). 카카오톡 공유를 쓸 수 없으면 시스템 공유 시트를 연다(spec #41 AC-8, AC-9).
@MainActor
final class InviteShare {
    /// 앱 키가 없으면 nil이다
    let kakao: (any KakaoGateway)?
    let systemSheet: @MainActor (String) -> Void
    /// 카카오톡 공유는 서버 응답을 기다린다. 그동안 다시 누른 것은 무시한다
    private var isSending = false

    init(kakao: (any KakaoGateway)?, systemSheet: @escaping @MainActor (String) -> Void) {
        self.kakao = kakao
        self.systemSheet = systemSheet
    }

    func send(_ text: String) async {
        guard !isSending else { return }
        isSending = true
        defer { isSending = false }
        if let kakao {
            do {
                try await kakao.shareText(text)
                return
            } catch {
                // 카카오톡이 없거나 보내지 못하면 시스템 공유 시트로 넘어간다.
            }
        }
        systemSheet(text)
    }
}
