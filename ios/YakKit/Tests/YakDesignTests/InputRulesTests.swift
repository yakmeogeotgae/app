import Testing
@testable import YakDesign

/// 입력 칸의 글자 수와 초대 코드 칸의 거르기 [#12 AC-13, AC-14]
@Suite("입력")
struct InputRulesTests {
    @Test("글자 수가 최대를 넘으면 넘은 값으로 보이고 넘음으로 표시한다", arguments: [
        (29, "29/30", false),
        (30, "30/30", false),
        (31, "31/30", true),
    ])
    func counterOverLimit(count: Int, text: String, isOver: Bool) {
        let counter = FieldCounter(text: String(repeating: "가", count: count), limit: 30)
        #expect(counter.text == text)
        #expect(counter.isOver == isOver)
    }

    @Test("글자 수는 이모지와 결합 문자를 한 글자로 센다")
    func counterCountsGraphemes() {
        #expect(FieldCounter(text: "우리집🏠", limit: 30).text == "4/30")
    }

    @Test("초대 코드의 소문자는 대문자로 바뀐다")
    func codeUppercases() {
        #expect(CodeFilter.filter("kg4a2x") == "KG4A2X")
    }

    @Test("초대 코드에 영문과 숫자가 아닌 글자는 들어가지 않는다")
    func codeRejectsOtherCharacters() {
        #expect(CodeFilter.filter("K-G 4!가ａ2") == "KG42")
    }

    @Test("초대 코드는 6자 뒤의 글자를 버린다", arguments: [
        ("KG4A2", "KG4A2"),
        ("KG4A2X", "KG4A2X"),
        ("KG4A2XP", "KG4A2X"),
    ])
    func codeKeepsSix(raw: String, expected: String) {
        #expect(CodeFilter.filter(raw) == expected)
    }

    @Test("6칸이 처음 찼을 때만 완료한 코드를 준다", arguments: [
        ("KG4A2", "KG4A2X", "KG4A2X"),
        ("KG4A", "KG4A2", nil),
        ("KG4A2X", "KG4A2X", nil),
        ("", "KG4A2X", "KG4A2X"),
    ] as [(String, String, String?)])
    func codeCompletesOnce(old: String, new: String, expected: String?) {
        #expect(CodeFilter.completedCode(old: old, new: new) == expected)
    }

    /// 칸에 붙여넣거나 친 값을 onChange처럼 흘려, 완료가 몇 번 불리는지 센다.
    private func simulate(typing new: String, after old: String) -> (code: String, completions: [String]) {
        var code = new
        var previous = old
        var completions: [String] = []
        while true {
            let change = CodeFilter.change(old: previous, new: code)
            if let completed = change.completed {
                completions.append(completed)
            }
            guard let replacement = change.replacement else { break }
            previous = code
            code = replacement
        }
        return (code, completions)
    }

    @Test("[#12 AC-14] 소문자·뒤 공백이 섞인 붙여넣기와 소문자 6번째 글자도 완료가 한 번 불린다", arguments: [
        ("", "kg4a2x"),
        ("", "KG4A2X "),
        ("KG4A2", "KG4A2x"),
        ("", "KG4A2X"),
    ])
    func codeChangeCompletesOnceThroughNormalization(old: String, new: String) {
        let result = simulate(typing: new, after: old)
        #expect(result.code == "KG4A2X")
        #expect(result.completions == ["KG4A2X"])
    }

    @Test("[#12 AC-14] 6칸이 차지 않으면 완료하지 않는다")
    func codeChangeDoesNotCompleteShort() {
        #expect(simulate(typing: "kg4a", after: "").completions.isEmpty)
    }

    @Test("화면이 센 글자 수를 주면 그 수로 보여 준다 [#17 AC-16, MEM-7]")
    func counterWithGivenCount() {
        let counter = FieldCounter(count: 31, limit: 30)

        #expect(counter.text == "31/30")
        #expect(counter.isOver)
        #expect(!FieldCounter(count: 30, limit: 30).isOver)
    }

    @Test("글자 수는 최대를 넘었을 때만 빨강이고, 문자 오류나 빈 값에서는 빨강이 아니다 [#17 AC-17·18·19, 10-exceptions 1절]")
    func counterWarning() {
        #expect(FieldCounter(count: 31, limit: 30).isOver)
        #expect(!FieldCounter(count: 30, limit: 30).isOver)
        #expect(!FieldCounter(count: 29, limit: 30).isOver)
        #expect(!FieldCounter(count: 3, limit: 30).isOver)
        #expect(!FieldCounter(count: 0, limit: 30).isOver)
    }

    @Test("꺼진 칩을 누르면 selection 햅틱이 울리고 켜진 칩을 다시 누르면 울리지 않는다 [#46, 12-motion 1절]")
    func chipHaptic() {
        #expect(ChoiceChipRules.playsHaptic(isSelected: false))
        #expect(!ChoiceChipRules.playsHaptic(isSelected: true))
    }
}
