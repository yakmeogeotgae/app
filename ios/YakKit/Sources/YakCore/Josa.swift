/// 이름 뒤에 받침에 맞는 조사를 붙인다(10-exceptions 3절: 콩이가, 초코를, 보리는).
/// 이름은 한글, 영문, 숫자, 띄어쓰기만 받는다(MEM-8, PET-8).
public enum Josa {
    public enum Particle: Sendable, CaseIterable {
        /// 이/가
        case iGa
        /// 을/를
        case eulReul
        /// 은/는
        case eunNeun
        /// 이에요/예요
        case ieyoYeyo

        fileprivate func text(hasFinalConsonant: Bool) -> String {
            switch self {
            case .iGa: hasFinalConsonant ? "이" : "가"
            case .eulReul: hasFinalConsonant ? "을" : "를"
            case .eunNeun: hasFinalConsonant ? "은" : "는"
            case .ieyoYeyo: hasFinalConsonant ? "이에요" : "예요"
            }
        }
    }

    /// 이름의 끝 공백을 지우고 조사를 붙인다.
    public static func attach(_ word: String, _ particle: Particle) -> String {
        let trimmed = String(word.reversed().drop(while: \.isWhitespace).reversed())
        return trimmed + particle.text(hasFinalConsonant: hasFinalConsonant(trimmed))
    }

    /// 끝 글자에 받침이 있는지. 영문과 숫자는 한국어로 읽은 소리를 따른다.
    static func hasFinalConsonant(_ word: String) -> Bool {
        guard let last = word.unicodeScalars.last else { return false }
        switch last.value {
        case 0xAC00 ... 0xD7A3:
            return (last.value - 0xAC00) % 28 != 0
        default:
            return finalConsonantEndings.contains(Character(last).lowercased())
        }
    }

    /// 0 영, 1 일, 3 삼, 6 육, 7 칠, 8 팔, L 엘, M 엠, N 엔, R 알
    private static let finalConsonantEndings: Set<String> = ["0", "1", "3", "6", "7", "8", "l", "m", "n", "r"]
}
