/// 이 기기의 FCM 토큰. 구현은 앱 타깃의 Firebase다.
public protocol PushTokens: Sendable {
    /// 받지 못하면 nil이다
    func currentToken() async -> String?
    /// 로그아웃과 탈퇴 뒤에 이 토큰으로는 푸시가 오지 않게 한다(NOTI-8)
    func deleteToken() async
}

/// Firebase 설정이 없는 빌드와 테스트가 쓴다
public struct NoPushTokens: PushTokens {
    public init() {}

    public func currentToken() async -> String? {
        nil
    }

    public func deleteToken() async {}
}
