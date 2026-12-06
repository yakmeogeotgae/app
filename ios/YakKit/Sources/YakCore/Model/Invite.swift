import Foundation

/// 가족의 초대 코드. `expiresAt`부터 쓸 수 없다(FAM-5, FAM-11).
public struct Invite: Sendable, Codable, Equatable, Hashable {
    public let code: String
    public let expiresAt: Date

    public init(code: String, expiresAt: Date) {
        self.code = code
        self.expiresAt = expiresAt
    }
}
