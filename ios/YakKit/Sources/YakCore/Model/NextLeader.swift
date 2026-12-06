/// 가족장이 탈퇴할 때 그 가족을 맡을 구성원(FAM-22). 백엔드 spec 65의 `nextLeaders` 항목이다.
public struct NextLeader: Sendable, Codable, Equatable, Hashable {
    public let familyId: String
    public let memberId: String

    public init(familyId: String, memberId: String) {
        self.familyId = familyId
        self.memberId = memberId
    }
}
