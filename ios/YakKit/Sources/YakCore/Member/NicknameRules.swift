/// 닉네임이 규칙에 맞지 않는 이유. 화면은 하나만 보여 준다.
public enum NicknameError: Sendable, Equatable {
    /// 줄인 뒤 0자(MEM-7)
    case empty
    /// 완성된 한글, 영문, 숫자, 띄어쓰기가 아닌 문자(MEM-8)
    case invalidCharacters
    /// 줄인 뒤 31자 이상(MEM-7)
    case tooLong
}

/// 닉네임의 규칙(MEM-7, MEM-8). 서버도 같은 규칙으로 다시 검사한다.
public enum NicknameRules {
    /// 줄인 뒤의 최대 글자 수(MEM-7)
    public static let maxLength = 30

    /// 앞뒤 띄어쓰기를 지우고 글자 사이의 연속한 띄어쓰기를 한 칸으로 줄인다(MEM-7).
    /// 띄어쓰기는 U+0020만이다. 다른 공백 문자는 MEM-8의 보이지 않는 문자로 거절한다.
    public static func normalize(_ input: String) -> String {
        input.unicodeScalars
            .split(separator: " ", omittingEmptySubsequences: true)
            .map { String(String.UnicodeScalarView($0)) }
            .joined(separator: " ")
    }

    /// 줄인 값의 유니코드 코드 포인트 수(MEM-7).
    public static func count(_ input: String) -> Int {
        normalize(input).unicodeScalars.count
    }

    /// 규칙에 맞으면 nil이다. 오류가 여럿이면 빈 값, 문자, 길이 순서로 하나만 준다.
    public static func validate(_ input: String) -> NicknameError? {
        let normalized = normalize(input)
        if normalized.isEmpty {
            return .empty
        }
        if !normalized.unicodeScalars.allSatisfy(isAllowed) {
            return .invalidCharacters
        }
        if normalized.unicodeScalars.count > maxLength {
            return .tooLong
        }
        return nil
    }

    private static func isAllowed(_ scalar: Unicode.Scalar) -> Bool {
        switch scalar.value {
        case 0x20: true // 띄어쓰기
        case 0x30 ... 0x39: true // 0-9
        case 0x41 ... 0x5A, 0x61 ... 0x7A: true // A-Z, a-z
        case 0xAC00 ... 0xD7A3: true // 가-힣
        default: false
        }
    }
}
