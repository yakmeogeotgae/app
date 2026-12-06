import SwiftUI
import Testing
@testable import YakDesign

/// 부품 안의 고정 문구는 문구 카탈로그의 키로 읽는다 [#12 AC-25, 10-exceptions 5절]
@Suite("부품 문구")
struct DesignTextTests {
    @Test("문구 키마다 10-exceptions-and-copy.md의 문구를 읽는다")
    func keysResolveToCopy() {
        #expect(DesignText.doseGive == "먹였어요")
        #expect(DesignText.doseNudge == "잔소리")
        #expect(DesignText.doseWaitFrom("오후 9:00") == "오후 9:00부터")
        #expect(DesignText.doseWaitRecord == "기록할 수 있어요")
        #expect(DesignText.doseMissed == "놓침")
        #expect(DesignText.badgeDone == "먹임")
        #expect(DesignText.badgeSkip == "건너뜀")
        #expect(DesignText.badgeMiss == "놓침")
        #expect(DesignText.foldExpand == "펼치기")
        #expect(DesignText.foldCollapse == "접기")
        #expect(DesignText.back == "뒤로")
        #expect(DesignText.close == "닫기")
    }
}

/// 발도장 효과 [#12 AC-23, 12-motion 3절 M3b]
@Suite("발도장")
struct PawBurstTests {
    @Test("평소에는 발도장 두 개가 0.1초 차이로 찍힌다")
    func twoPawsStaggered() {
        let paws = PawBurst<Int>.paws(reduceMotion: false)
        #expect(paws.map(\.delay) == [0, 0.1])
    }

    @Test("동작 줄이기가 켜져 있으면 발도장이 나오지 않는다")
    func noPawsWhenReduceMotion() {
        #expect(PawBurst<Int>.paws(reduceMotion: true).isEmpty)
    }
}

@Suite("동작 줄이기")
struct ReduceMotionTests {
    @Test("[#12 AC-24] 동작 줄이기면 다이얼로그·토스트가 페이드로만 나타난다")
    func entranceFadesWhenReduced() {
        #expect(AppEntrance.dialog(reduceMotion: true) == .fade)
        #expect(AppEntrance.toast(reduceMotion: true) == .fade)
        #expect(AppEntrance.dialog(reduceMotion: false) == .scaleFade)
        #expect(AppEntrance.toast(reduceMotion: false) == .slideUpFade)
        #expect(AppEntrance.sheet(reduceMotion: true) == .fade)
        #expect(AppEntrance.sheet(reduceMotion: false) == .slideUp)
    }

    @Test("[#12 AC-24] 동작 줄이기면 버튼 누름이 크기 대신 0.15초 페이드다", arguments: [true, false])
    func pressFadesWhenReduced(isPressed: Bool) {
        let reduced = PressFeedback.of(isPressed: isPressed, reduceMotion: true)
        #expect(reduced.scale == 1)
        #expect(reduced.opacity == (isPressed ? PressFeedback.reducedOpacity : 1))
        #expect(reduced.animation == .easeInOut(duration: Motion.reducedFade))
        let normal = PressFeedback.of(isPressed: isPressed, reduceMotion: false)
        #expect(normal.scale == (isPressed ? Motion.pressScale : 1))
        #expect(normal.opacity == 1)
    }

    @Test("[#12 AC-15] 동작 줄이기면 흔들지 않는다")
    func shakeOffWhenReduced() {
        #expect(ShakeRule.plays(reduceMotion: false))
        #expect(!ShakeRule.plays(reduceMotion: true))
    }

    @Test("[#12 AC-24] 동작 줄이기면 애니메이션이 0.15초 페이드로 바뀐다")
    func animationResolvesToFade() {
        #expect(Motion.reducedFade == 0.15)
        #expect(Motion.resolve(Motion.spring, reduceMotion: true) == .easeInOut(duration: Motion.reducedFade))
        #expect(Motion.resolve(Motion.spring, reduceMotion: false) == Motion.spring)
    }

    @Test("[#12 AC-15] 초대 코드 칸은 오류가 될 때만 흔들림·햅틱 신호를 올린다")
    func codeErrorTriggerOnlyOnError() {
        #expect(CodeErrorTrigger.next(count: 0, isError: true) == 1)
        #expect(CodeErrorTrigger.next(count: 1, isError: false) == 1)
        #expect(CodeErrorTrigger.next(count: 1, isError: true) == 2)
    }

    @Test("[#12 AC-15] 오류면 모든 칸의 테두리가 miss다")
    func codeCellBorder() {
        #expect(CodeCellStyle.border(isError: true, isCurrent: false) == AppColor.miss)
        #expect(CodeCellStyle.border(isError: true, isCurrent: true) == AppColor.miss)
        #expect(CodeCellStyle.border(isError: false, isCurrent: true) == AppColor.accent)
        #expect(CodeCellStyle.border(isError: false, isCurrent: false) == nil)
    }
}

@Suite("시트 끌기")
struct SheetDragTests {
    @Test("[#12 AC-16] 높이의 30%를 넘게 끌거나 700보다 빠르게 튕기면 닫힌다", arguments: [
        (CGFloat(91), CGFloat(0), true),
        (CGFloat(89), CGFloat(0), false),
        (CGFloat(10), CGFloat(701), true),
        (CGFloat(10), CGFloat(699), false),
    ])
    func dismissThreshold(translation: CGFloat, velocity: CGFloat, expected: Bool) {
        #expect(SheetDrag.shouldDismiss(translation: translation, velocity: velocity, height: 300) == expected)
    }
}
