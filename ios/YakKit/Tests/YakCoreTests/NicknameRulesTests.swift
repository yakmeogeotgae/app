import Testing
@testable import YakCore

struct NicknameRulesTests {
    @Test("앞뒤 공백을 지우고 글자 사이의 연속한 띄어쓰기를 한 칸으로 줄인다 [#17 AC-16, MEM-7]")
    func normalize() {
        #expect(NicknameRules.normalize("  누나  ") == "누나")
        #expect(NicknameRules.normalize("콩이   누나") == "콩이 누나")
        #expect(NicknameRules.normalize("  콩이   누나  ") == "콩이 누나")
    }

    @Test("글자 수는 줄인 값의 유니코드 코드 포인트로 센다 [#17 AC-16, MEM-7]")
    func count() {
        #expect(NicknameRules.count("  콩이   누나  ") == 5)
        #expect(NicknameRules.count("Mom2") == 4)
        #expect(NicknameRules.count("") == 0)
    }

    @Test("빈 값과 공백만 있는 값은 거절한다 [#17 AC-17, MEM-7]", arguments: ["", " ", "   "])
    func emptyRejected(input: String) {
        #expect(NicknameRules.validate(input) == .empty)
    }

    @Test("줄인 뒤 1자와 30자는 받고 31자는 거절한다 [#17 AC-18, MEM-7]")
    func lengthBoundary() {
        #expect(NicknameRules.validate("가") == nil)
        #expect(NicknameRules.validate(String(repeating: "가", count: 29)) == nil)
        #expect(NicknameRules.validate(String(repeating: "가", count: 30)) == nil)
        #expect(NicknameRules.validate(String(repeating: "가", count: 31)) == .tooLong)
        #expect(NicknameRules.validate("  " + String(repeating: "a", count: 30) + "  ") == nil)
    }

    @Test("완성된 한글, 영문, 숫자, 글자 사이 띄어쓰기는 받는다 [#17 AC-19, MEM-8]", arguments: ["누나", "Mom2", "콩이 누나", "ABCxyz09", "가힣"])
    func allowed(input: String) {
        #expect(NicknameRules.validate(input) == nil)
    }

    @Test(
        "한글 낱자, 기호, 이모지, 한자, 일본어, 보이지 않는 문자는 거절한다 [#17 AC-19, MEM-8]",
        arguments: [
            "ㅋㅋ", "누나!", "엄마🐶", "金", "ねこ", "누\u{200B}나", "누\u{00A0}나", "\u{1100}\u{1161}", "누나\t엄마", "누나\n엄마", "a_b",
            "Ａ",
        ]
    )
    func rejected(input: String) {
        #expect(NicknameRules.validate(input) == .invalidCharacters)
    }

    @Test("오류가 여럿이면 문자 오류를 길이 오류보다 먼저 알린다 [#17 AC-18·19]")
    func order() {
        #expect(NicknameRules.validate(String(repeating: "가", count: 31) + "!") == .invalidCharacters)
    }

    @Test("회원 아이콘은 디자인의 8개다 [#17 AC-15, MEM-11]")
    func profileIcons() {
        #expect(ProfileIcons.all == ["sun", "flower", "leaf", "cloud", "star", "moon", "heart", "drop"])
    }
}
