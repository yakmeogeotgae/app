import Testing
@testable import YakDesign

/// 토스트의 보이는 시간과 바꾸기 [#12 AC-19]
@Suite("토스트")
@MainActor
struct ToastCenterTests {
    @Test("되돌리기가 없는 토스트는 3초, 있는 토스트는 5초 보인다")
    func durations() {
        let plain = AppToastItem(icon: .check, message: "저장했어요")
        let retry = AppToastItem(icon: .cloudOff, message: "인터넷 연결을 확인해 주세요", action: .init(title: "다시 시도") {})
        let undo = AppToastItem(icon: .check, message: "콩이 심장약을 먹였어요", action: .init(title: "되돌리기", isUndo: true) {})
        #expect(plain.duration == .seconds(3))
        #expect(retry.duration == .seconds(3))
        #expect(undo.duration == .seconds(5))
    }

    @Test("토스트는 자기 시간만큼 기다린 뒤 사라진다")
    func dismissesAfterDuration() async {
        let recorder = SleepRecorder()
        let center = ToastCenter(sleep: { await recorder.record($0) })
        center.show(AppToastItem(icon: .check, message: "콩이 심장약을 먹였어요", action: .init(title: "되돌리기", isUndo: true) {}))
        #expect(center.current != nil)

        await center.timerTask?.value

        #expect(center.current == nil)
        #expect(await recorder.durations == [.seconds(5)])
    }

    @Test("새 토스트가 오면 앞 토스트를 바로 바꾸고, 앞 토스트의 시간이 다 되어도 새 토스트는 남는다")
    func newToastReplaces() {
        let center = ToastCenter(sleep: { _ in throw CancellationError() })
        let first = AppToastItem(icon: .copy, message: "초대 코드를 복사했어요")
        let second = AppToastItem(icon: .skip, message: "건너뛰었어요. 가족에게 알렸어요")

        center.show(first)
        center.show(second)
        center.expire(id: first.id)

        #expect(center.current?.id == second.id)
        center.expire(id: second.id)
        #expect(center.current == nil)
    }

    @Test("행동 글자를 누르면 그 행동을 부르고 토스트를 닫는다")
    func actionRunsAndDismisses() throws {
        var undone = 0
        let center = ToastCenter(sleep: { _ in throw CancellationError() })
        center.show(AppToastItem(icon: .check, message: "콩이 처방을 끝냈어요", action: .init(title: "되돌리기", isUndo: true) {
            undone += 1
        }))

        let item = try #require(center.current)
        center.performAction(id: item.id)

        #expect(undone == 1)
        #expect(center.current == nil)
    }

    @Test("새 토스트로 바뀌어 내려가는 앞 토스트의 행동을 누르면 무시하고 새 토스트를 남긴다 [#46]")
    func staleActionIgnored() {
        var undone = 0
        let center = ToastCenter(sleep: { _ in throw CancellationError() })
        let old = AppToastItem(icon: .check, message: "콩이 심장약을 먹였어요", action: .init(title: "되돌리기", isUndo: true) {
            undone += 1
        })
        let new = AppToastItem(icon: .copy, message: "초대 코드를 복사했어요")

        center.show(old)
        center.show(new)
        center.performAction(id: old.id)

        #expect(undone == 0)
        #expect(center.current?.id == new.id)
    }
}

private actor SleepRecorder {
    private(set) var durations: [Duration] = []
    func record(_ duration: Duration) {
        durations.append(duration)
    }
}
