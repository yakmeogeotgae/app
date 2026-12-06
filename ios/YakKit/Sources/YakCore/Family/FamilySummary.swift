/// 가족 바꾸기 시트(B7)의 한 줄. 반려동물 수에 별로 보낸 반려동물은 없다(PET-10).
public struct FamilySummary: Sendable, Equatable, Identifiable {
    public let family: Family
    public let memberCount: Int
    public let petCount: Int
    public let isLeader: Bool

    public var id: String {
        family.id
    }

    public init(family: Family, memberCount: Int, petCount: Int, isLeader: Bool) {
        self.family = family
        self.memberCount = memberCount
        self.petCount = petCount
        self.isLeader = isLeader
    }
}
