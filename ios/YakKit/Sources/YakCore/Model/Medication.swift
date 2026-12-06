/// 약의 단위(RX-15). 화면의 글자는 문구 키로 바꾼다.
public enum DoseUnit: String, Sendable, Codable, CaseIterable {
    /// 정
    case tablet = "TABLET"
    /// ml
    case ml = "ML"
    /// mg
    case mg = "MG"
    /// 포
    case packet = "PACKET"
    /// 캡슐
    case capsule = "CAPSULE"
    /// 방울
    case drop = "DROP"
    /// 개
    case piece = "PIECE"
    /// 스푼
    case spoon = "SPOON"
    /// 회
    case times = "TIMES"
}

/// 가족의 약 목록에 있는 약(RX-2).
public struct Medication: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    public let familyId: String
    public let name: String
    public let unit: DoseUnit
    public let memo: String?

    public init(id: String, familyId: String, name: String, unit: DoseUnit, memo: String?) {
        self.id = id
        self.familyId = familyId
        self.name = name
        self.unit = unit
        self.memo = memo
    }
}
