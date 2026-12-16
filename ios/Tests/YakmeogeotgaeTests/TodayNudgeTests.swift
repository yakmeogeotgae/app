import Foundation
import os
import Testing
import YakCore
import YakDesign
@testable import Yakmeogeotgae

private typealias ID = MockData.ID
private let day = LocalDate(year: 2026, month: 12, day: 4)

private func at(_ hour: Int, _ minute: Int) -> Date {
    day.at(LocalTime(hour: hour, minute: minute))
}

private final class MovingClock: AppClock {
    private let current: OSAllocatedUnfairLock<Date>

    init(_ now: Date) {
        current = OSAllocatedUnfairLock(initialState: now)
    }

    var now: Date {
        current.withLock { $0 }
    }

    func set(_ date: Date) {
        current.withLock { $0 = date }
    }
}

@MainActor
private func settle() async {
    for _ in 0 ..< 50 {
        await Task.yield()
    }
}

@MainActor
private struct Harness {
    let api: ControlledApi
    let clock: MovingClock
    let viewModel: TodayViewModel

    init(_ scenario: MockScenario = .design, now: Date = at(20, 10)) async throws {
        clock = MovingClock(now)
        api = ControlledApi(mock: MockApiClient(clock: clock, scenario: scenario))
        let family = try #require(try await api.families().first { $0.id == ID.family })
        viewModel = TodayViewModel(
            family: family, repository: TodayRepository(api: api), clock: clock, sleep: { _ in }
        )
        await viewModel.load()
    }

    /// 잔소리 시트를 열고 대기 시간까지 읽는다
    func open(_ doseId: String = ID.doseHeartPM) async throws -> NudgeViewModel {
        viewModel.openNudge(doseId)
        let nudge = try #require(viewModel.nudge)
        await nudge.load()
        return nudge
    }
}

@MainActor
struct TodayNudgeTests {
    @Test("복용 시트의 잔소리하기는 나를 뺀 구성원이 모두 선택된 시트를 연다 [#29 AC-1, AC-3, AC-8]")
    func open() async throws {
        let harness = try await Harness()
        harness.viewModel.rowTapped(ID.doseHeartPM)

        harness.viewModel.openNudgeFromSheet()
        let nudge = try #require(harness.viewModel.nudge)
        await nudge.load()

        #expect(harness.viewModel.sheet?.body == .nudge(summary: "콩이 심장약 0.5정 · 오후 8:00"))
        #expect(nudge.recipients.map(\.name) == ["누나", "엄마", "아빠"])
        #expect(nudge.recipients.map(\.isSelected) == [true, true, true])
        #expect(nudge.sendCount == 3)
        #expect(nudge.messages == ["약 먹일 시간이에요", "콩이 약 챙겨 주세요", "먹였으면 기록해 주세요"])
        #expect(nudge.selectedMessage == 0)
        #expect(nudge.banner == nil)
    }

    @Test("예정 시각 전이거나 처리한 복용은 시트를 열지 않는다 [#29 AC-2, NOTI-4]")
    func notNudgeable() async throws {
        let harness = try await Harness()

        harness.viewModel.openNudge(ID.doseKidney)
        #expect(harness.viewModel.sheet == nil)
        harness.viewModel.openNudge(ID.doseHeartAM)
        #expect(harness.viewModel.sheet == nil)
    }

    @Test("대기 중인 사람은 남은 분이 있고 고를 수 없고, 시간이 지나면 고를 수 있다 [#29 AC-4, AC-5]")
    func waiting() async throws {
        let harness = try await Harness(.nudgeWaiting)

        let nudge = try await harness.open()

        let dad = try #require(nudge.recipients.last)
        #expect(dad.waitMinutes == 6)
        #expect(!dad.isSelected)
        #expect(nudge.sendCount == 2)
        nudge.toggle(ID.dad)
        #expect(nudge.sendCount == 2)

        harness.clock.set(at(20, 15).addingTimeInterval(1))
        nudge.tick()
        #expect(nudge.recipients.last?.waitMinutes == 1)
        harness.clock.set(at(20, 16))
        nudge.tick()
        #expect(nudge.recipients.last?.waitMinutes == nil)
        nudge.toggle(ID.dad)
        #expect(nudge.sendCount == 3)
    }

    @Test("구성원이 모두 대기 중이면 배너가 뜨고 보낼 수 없다 [#29 AC-6]")
    func allWaiting() async throws {
        let harness = try await Harness()
        try await harness.api.mock.nudge(
            doseId: ID.doseHeartPM, recipientIds: [ID.sister, ID.mom, ID.dad], message: "약"
        )

        let nudge = try await harness.open()

        #expect(nudge.banner == "고른 사람이 모두 10분 안에 이미 잔소리를 받았어요. 누나는 10분 뒤에 보낼 수 있어요."
            + " 엄마는 10분 뒤에 보낼 수 있어요. 아빠는 10분 뒤에 보낼 수 있어요.")
        #expect(!nudge.canSend)
    }

    @Test("아무도 고르지 않으면 보낼 수 없다 [#29 AC-7]")
    func noneSelected() async throws {
        let harness = try await Harness()
        let nudge = try await harness.open()

        for recipient in nudge.recipients {
            nudge.toggle(recipient.id)
        }

        #expect(!nudge.canSend)
    }

    @Test("보내면 시트가 닫히고 받는 사람의 토스트가 뜬다 [#29 AC-9]")
    func send() async throws {
        let harness = try await Harness(.nudgeWaiting)
        _ = try await harness.open()

        harness.viewModel.confirmNudge(flies: true)
        await settle()

        #expect(harness.viewModel.sheet == nil)
        #expect(harness.viewModel.toast?.toast == .nudged("누나, 엄마에게 잔소리를 보냈어요"))
        #expect(harness.viewModel.nudge?.isSent == true)
    }

    @Test("고른 사람에게 고른 문구를 보낸다 [#29 AC-8, AC-9]")
    func sendsChoice() async throws {
        let harness = try await Harness()
        let nudge = try await harness.open()
        nudge.toggle(ID.mom)
        nudge.select(message: 1)

        harness.viewModel.confirmNudge(flies: false)
        await settle()

        #expect(harness.api.lastNudge?.recipientIds == [ID.sister, ID.dad])
        #expect(harness.api.lastNudge?.message == "콩이 약 챙겨 주세요")
    }

    @Test("카운트다운은 분이 바뀔 때마다 다시 그리고 대기가 끝나면 멈춘다 [#29 AC-5]")
    func countDown() async throws {
        let clock = MovingClock(at(20, 10))
        let api = ControlledApi(mock: MockApiClient(clock: clock, scenario: .nudgeWaiting))
        let family = try #require(try await api.families().first { $0.id == ID.family })
        let viewModel = TodayViewModel(
            family: family, repository: TodayRepository(api: api), clock: clock,
            sleep: { duration in clock.set(clock.now.addingTimeInterval(TimeInterval(duration.components.seconds))) }
        )
        await viewModel.load()
        viewModel.openNudge(ID.doseHeartPM)
        let nudge = try #require(viewModel.nudge)
        await nudge.load()

        await nudge.countDown()

        #expect(clock.now == at(20, 16))
        #expect(nudge.recipients.last?.waitMinutes == nil)
    }

    @Test("시트를 연 동안 다시 불러왔더니 기록돼 있으면 시트를 닫는다 [#29 AC-14]")
    func recordedOnReload() async throws {
        let harness = try await Harness()
        _ = try await harness.open()
        try await harness.api.mock.simulateRecord(doseId: ID.doseHeartPM, by: ID.sister, kind: .given)

        await harness.viewModel.load()

        #expect(harness.viewModel.sheet == nil)
    }

    @Test("보내는 중에 눌러도 요청은 하나다 [#29 AC-10]")
    func doubleTap() async throws {
        let harness = try await Harness()
        _ = try await harness.open()
        let gate = Gate()
        harness.api.holdNudge(gate)

        harness.viewModel.confirmNudge(flies: false)
        harness.viewModel.confirmNudge(flies: false)
        await settle()
        gate.open()
        await settle()

        #expect(harness.api.nudgeCount == 1)
    }

    @Test("429면 시트가 남고 대기 중인 사람의 선택이 풀리고 배너가 알려 준다 [#29 AC-11]")
    func cooldown() async throws {
        // lint-vm: covers AppError.cooldown
        let harness = try await Harness()
        let nudge = try await harness.open()
        try await harness.api.mock.nudge(doseId: ID.doseHeartPM, recipientIds: [ID.dad], message: "약")

        harness.viewModel.confirmNudge(flies: false)
        await settle()

        #expect(harness.viewModel.sheet != nil)
        #expect(nudge.banner == "아빠는 10분 뒤에 보낼 수 있어요.")
        #expect(nudge.sendCount == 2)
        #expect(harness.viewModel.toast == nil)
    }

    @Test("보내는 사이에 누가 기록하면 시트를 닫고 그 기록을 알린다 [#29 AC-12]")
    func recordedMeanwhile() async throws {
        let harness = try await Harness()
        _ = try await harness.open()
        try await harness.api.mock.simulateRecord(doseId: ID.doseHeartPM, by: ID.sister, kind: .given)

        harness.viewModel.confirmNudge(flies: false)
        await settle()

        #expect(harness.viewModel.sheet == nil)
        guard case let .alreadyRecorded(_, title, _) = harness.viewModel.dialog?.kind else {
            Issue.record("다이얼로그가 없다")
            return
        }
        #expect(title == "이미 누나가 기록했어요")
    }

    @Test("오프라인이면 시트를 두고 저장 실패 다이얼로그를 띄우며 다시 시도는 같은 요청을 보낸다 [#29 AC-13]")
    func offline() async throws {
        let harness = try await Harness()
        _ = try await harness.open()
        harness.api.failNudge(with: URLError(.notConnectedToInternet))

        harness.viewModel.confirmNudge(flies: false)
        await settle()
        #expect(harness.viewModel.sheet != nil)
        #expect(harness.viewModel.dialog?.kind == .nudgeFailed)

        // 시트를 닫고 다른 복용의 시트를 열어도 실패한 요청을 다시 보낸다
        harness.viewModel.closeSheet()
        harness.viewModel.openNudge(ID.doseEarDrop)
        harness.api.failNudge(with: nil)
        harness.viewModel.retryNudge()
        await settle()
        #expect(harness.api.nudgeCount == 2)
        #expect(harness.viewModel.toast?.toast == .nudged("누나, 엄마, 아빠에게 잔소리를 보냈어요"))
    }

    @Test("밤 12시가 지난 뒤에 누르면 보내지 않고 알린다 [#29 AC-14]")
    func expired() async throws {
        let harness = try await Harness()
        _ = try await harness.open()
        harness.clock.set(at(24, 0))

        harness.viewModel.confirmNudge(flies: false)
        await settle()

        #expect(harness.api.nudgeCount == 0)
        #expect(harness.viewModel.dialog?.kind == .timePassed)
    }
}
