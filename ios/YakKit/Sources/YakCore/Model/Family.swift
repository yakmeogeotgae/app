/// 가족. 가족장은 구성원 중 한 명이다(FAM-8).
public struct Family: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    public let name: String
    public let leaderId: String
    public let members: [Member]

    public init(id: String, name: String, leaderId: String, members: [Member]) {
        self.id = id
        self.name = name
        self.leaderId = leaderId
        self.members = members
    }
}
