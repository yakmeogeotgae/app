/// 약 이름과 메모의 규칙(RX-10, RX-16).
public enum MedicationRules {
    public static let nameMaxLength = 30
    public static let memoMaxLength = 200

    public enum NameError: Sendable, Equatable {
        case empty
        /// 줄바꿈 같은 제어 문자
        case controlCharacter
        case tooLong
    }

    /// 앞뒤 띄어쓰기를 지우고 연속한 띄어쓰기를 한 칸으로 줄인다.
    public static func normalize(_ name: String) -> String {
        NicknameRules.normalize(name)
    }

    /// 줄인 이름의 유니코드 코드 포인트 수
    public static func nameCount(_ name: String) -> Int {
        normalize(name).unicodeScalars.count
    }

    public static func memoCount(_ memo: String) -> Int {
        memo.unicodeScalars.count
    }

    public static func validate(name: String) -> NameError? {
        let normalized = normalize(name)
        if normalized.isEmpty {
            return .empty
        }
        if normalized.unicodeScalars.contains(where: { $0.properties.generalCategory == .control }) {
            return .controlCharacter
        }
        return normalized.unicodeScalars.count > nameMaxLength ? .tooLong : nil
    }

    public static func isValid(memo: String) -> Bool {
        memoCount(memo) <= memoMaxLength
    }

    /// 영문 대소문자만 다르면 같은 이름이다.
    public static func isSameName(_ lhs: String, _ rhs: String) -> Bool {
        normalize(lhs).lowercased() == normalize(rhs).lowercased()
    }
}
