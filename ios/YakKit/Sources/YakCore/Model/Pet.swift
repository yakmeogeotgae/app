import Foundation

/// 반려동물의 종류(PET-3).
public enum PetSpecies: String, Sendable, Codable, CaseIterable {
    case dog = "DOG"
    case cat = "CAT"
}

/// 반려동물. 별로 보낸 반려동물은 `starredAt`이 있다(PET-6).
public struct Pet: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    public let familyId: String
    public let species: PetSpecies
    public let name: String
    /// 준비된 아이콘의 이름(`dog1` …). 화면이 `PetIcon(rawValue:)`로 바꾼다.
    public let icon: String
    public let starredAt: Date?
    /// 서버는 보낸 시각을 주지 않아 시각과 따로 둔다(#44)
    private let starred: Bool?

    public var isStarred: Bool {
        starred ?? (starredAt != nil)
    }

    public init(
        id: String,
        familyId: String,
        species: PetSpecies,
        name: String,
        icon: String,
        starredAt: Date?,
        isStarred: Bool? = nil
    ) {
        self.id = id
        self.familyId = familyId
        self.species = species
        self.name = name
        self.icon = icon
        self.starredAt = starredAt
        starred = isStarred
    }
}
