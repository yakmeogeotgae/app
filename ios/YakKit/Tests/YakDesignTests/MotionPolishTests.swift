import Testing
@testable import YakDesign

struct MotionPolishTests {
    @Test("새로고침이 성공하면 문구를 보이고, 실패하면 바로 돌아간다 [#38 AC-2·3]")
    func refreshFinished() {
        #expect(MascotRefreshState.finished(success: true) == .done)
        #expect(MascotRefreshState.finished(success: false) == .idle)
    }

    @Test("동작 줄이기면 코드 글자는 크기 없이 페이드한다 [#38 AC-10]")
    func codePop() {
        #expect(CodePop.of(reduceMotion: false) == .scale)
        #expect(CodePop.of(reduceMotion: true) == .fade)
    }

    @Test("동작 줄이기면 마스코트, 뼈대, 체크 선, 점, 숫자 굴림이 움직이지 않는다 [#38 AC-10]")
    func stillWhenReduced() {
        #expect(!MotionRule.moves(reduceMotion: true))
        #expect(MotionRule.moves(reduceMotion: false))
    }
}
