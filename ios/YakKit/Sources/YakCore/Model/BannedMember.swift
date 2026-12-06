import Foundation

/// 가족장이 내보내 그 가족에서 차단된 회원(FAM-14, FAM-15, 백엔드 spec 62).
public struct BannedMember: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    public let nickname: String?
    public let icon: String?
    /// 내보낸 시각. 백엔드가 아직 내려 주지 않아 없는 경우가 있다(spec #33 "AI가 정한 것")
    public let bannedAt: Date?

    public init(id: String, nickname: String?, icon: String?, bannedAt: Date?) {
        self.id = id
        self.nickname = nickname
        self.icon = icon
        self.bannedAt = bannedAt
    }
}
