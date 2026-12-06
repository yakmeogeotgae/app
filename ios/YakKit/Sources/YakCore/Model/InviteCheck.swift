/// 초대 코드로 확인한 가족. `joined`는 이미 그 가족의 구성원인지다(FAM-13, 백엔드 spec 61).
public struct InviteCheck: Sendable, Codable, Equatable, Hashable {
    public let familyId: String
    public let familyName: String
    public let joined: Bool

    public init(familyId: String, familyName: String, joined: Bool) {
        self.familyId = familyId
        self.familyName = familyName
        self.joined = joined
    }
}

extension InviteCheck: CustomStringConvertible {
    /// 가족 이름을 로그에 남기지 않는다(architecture.md 보안의 기본).
    public var description: String {
        "InviteCheck(familyId: \(familyId), joined: \(joined), <redacted>)"
    }
}
