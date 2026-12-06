import Foundation

/// 가족 안의 구성원(백엔드 spec 59). `leader`는 가족장인지다(FAM-20).
public struct FamilyMember: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    public let nickname: String?
    public let icon: String?
    public let leader: Bool
    /// 그 가족에 참여한 시각. 백엔드가 아직 내려 주지 않아 없는 경우가 있다(spec #33 "AI가 정한 것")
    public let joinedAt: Date?

    public init(id: String, nickname: String?, icon: String?, leader: Bool, joinedAt: Date?) {
        self.id = id
        self.nickname = nickname
        self.icon = icon
        self.leader = leader
        self.joinedAt = joinedAt
    }
}
