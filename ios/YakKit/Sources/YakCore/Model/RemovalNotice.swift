/// 확인하지 않은 내보내짐 안내(NOTI-6, 백엔드 spec 62).
public struct RemovalNotice: Sendable, Codable, Equatable, Hashable {
    public let familyId: String
    public let familyName: String

    public init(familyId: String, familyName: String) {
        self.familyId = familyId
        self.familyName = familyName
    }
}

extension RemovalNotice: CustomStringConvertible {
    /// 가족 이름을 로그에 남기지 않는다(architecture.md 보안의 기본).
    public var description: String {
        "RemovalNotice(familyId: \(familyId), <redacted>)"
    }
}
