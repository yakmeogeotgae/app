import Testing
@testable import YakCore

struct JosaTests {
    @Test("받침이 없는 이름에는 가, 를, 는, 예요를 붙인다 [#15 AC-9]")
    func withoutFinalConsonant() {
        #expect(Josa.attach("콩이", .iGa) == "콩이가")
        #expect(Josa.attach("초코", .eulReul) == "초코를")
        #expect(Josa.attach("보리", .eunNeun) == "보리는")
        #expect(Josa.attach("누나", .ieyoYeyo) == "누나예요")
    }

    @Test("받침이 있는 이름에는 이, 을, 은, 이에요를 붙인다 [#15 AC-9]")
    func withFinalConsonant() {
        #expect(Josa.attach("태풍", .iGa) == "태풍이")
        #expect(Josa.attach("태풍", .eulReul) == "태풍을")
        #expect(Josa.attach("콩이네", .eunNeun) == "콩이네는")
        #expect(Josa.attach("심장약", .ieyoYeyo) == "심장약이에요")
    }

    @Test("ㄹ 받침도 받침으로 센다 [#15 AC-9]")
    func rieulIsFinalConsonant() {
        #expect(Josa.attach("하늘", .iGa) == "하늘이")
    }

    @Test("영문으로 끝나면 끝 글자의 한국어 읽기를 따른다 [#15 AC-10, MEM-8]", arguments: [
        ("Mom", "Mom이"), ("Coco", "Coco가"), ("Bell", "Bell이"), ("Ben", "Ben이"),
        ("Star", "Star이"), ("MAX", "MAX가"), ("Tom", "Tom이"),
    ])
    func latinEnding(name: String, expected: String) {
        #expect(Josa.attach(name, .iGa) == expected)
    }

    @Test("숫자로 끝나면 숫자의 한국어 읽기를 따른다 [#15 AC-10, MEM-8]", arguments: [
        ("Mom2", "Mom2가"), ("보리3", "보리3이"), ("콩0", "콩0이"), ("콩1", "콩1이"),
        ("콩4", "콩4가"), ("콩5", "콩5가"), ("콩6", "콩6이"), ("콩7", "콩7이"),
        ("콩8", "콩8이"), ("콩9", "콩9가"),
    ])
    func digitEnding(name: String, expected: String) {
        #expect(Josa.attach(name, .iGa) == expected)
    }

    @Test("이름 뒤의 공백은 받침을 볼 때 빼고 붙인다 [#15 AC-9]")
    func trailingSpaces() {
        #expect(Josa.attach("콩이 ", .eulReul) == "콩이를")
    }

    @Test("숫자에 붙은 단위로 끝나면 단위를 읽은 소리를 따른다 [#68]", arguments: [
        ("약 5.4mg", "약 5.4mg을"), ("약 1g", "약 1g을"), ("약 50 mcg", "약 50 mcg을"), ("약 2kg", "약 2kg을"), ("약 ½g", "약 ½g을"),
        ("시럽 5ml", "시럽 5ml를"), ("시럽 5mL", "시럽 5mL를"), ("Mg", "Mg를"),
    ])
    func unitEnding(name: String, expected: String) {
        #expect(Josa.attach(name, .eulReul) == expected)
    }

    @Test("빈 이름에는 받침이 없다고 본다")
    func emptyName() {
        #expect(Josa.attach("", .iGa) == "가")
    }
}
