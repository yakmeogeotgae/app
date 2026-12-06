/// 회원. 다른 모델은 회원을 `id`로 가리킨다.
public struct Member: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    /// 탈퇴한 회원은 없다(MEM-15).
    public let nickname: String?
    /// 준비된 아이콘의 이름(`sun`, `flower` …). 화면이 `MemberIcon(rawValue:)`로 바꾼다. 탈퇴한 회원은 없다.
    public let icon: String?

    public init(id: String, nickname: String?, icon: String?) {
        self.id = id
        self.nickname = nickname
        self.icon = icon
    }

    /// 탈퇴한 회원의 기록에는 닉네임과 아이콘이 남지 않는다(MEM-15, R-MEMBER-4).
    public var isWithdrawn: Bool {
        nickname == nil
    }
}
