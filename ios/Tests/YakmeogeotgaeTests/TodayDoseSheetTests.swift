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
        viewModel = TodayViewModel(family: family, repository: TodayRepository(api: api), clock: clock)
        await viewModel.load()
    }

    func row(_ doseId: String) -> DoseRowItem? {
        guard let content = viewModel.content else { return nil }
        let groups = content.groups + (content.fold?.groups ?? [])
        return (groups.flatMap(\.rows) + (content.dawn?.rows ?? [])).first { $0.id == doseId }
    }

    var actions: DoseSheetContent.Actions? {
        guard case let .actions(actions) = viewModel.sheet?.body else { return nil }
        return actions
    }

    var record: DoseSheetContent.Record? {
        guard case let .record(record) = viewModel.sheet?.body else { return nil }
        return record
    }
}

// MARK: - 시트

@MainActor
struct TodayDoseSheetTests {
    @Test("놓친 줄을 누르면 먹였어요, 건너뛰기, 잔소리가 있는 시트다 [#22 AC-1, AC-2]")
    func missedRow() async throws {
        let harness = try await Harness()

        harness.viewModel.rowTapped(ID.doseEarDrop)

        #expect(harness.viewModel.sheet?.title == "귀약 3방울")
        #expect(harness.viewModel.sheet?.subtitle == "보리 · 오후 7:00 · 놓침")
        #expect(harness.viewModel.sheet?.isMissed == true)
        #expect(harness.actions == .init(give: .available, canSkip: true, canNudge: true))
    }

    @Test("아직 기록할 수 없는 줄은 언제부터인지 글자로 보이고 건너뛸 수 있다 [#22 AC-2, AC-3]")
    func waitingRow() async throws {
        let harness = try await Harness()

        harness.viewModel.rowTapped(ID.doseKidney)

        #expect(harness.actions == .init(
            give: .from("오후 9:00부터 기록할 수 있어요"),
            canSkip: true,
            canNudge: false
        ))
        #expect(harness.viewModel.sheet?.isMissed == false)
    }

    @Test("내일 새벽 줄은 건너뛸 수 없다 [#22 AC-2, DOSE-15]")
    func dawnRow() async throws {
        let harness = try await Harness(.lateNight, now: at(23, 40))

        harness.viewModel.rowTapped(ID.doseThyroid)

        #expect(harness.actions == .init(give: .available, canSkip: false, canNudge: false))
    }

    @Test("내가 기록한 줄은 취소할 수 있는 기록 시트다 [#22 AC-10]")
    func myRecord() async throws {
        let harness = try await Harness()
        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        harness.viewModel.rowTapped(ID.doseHeartPM)

        #expect(harness.record?.isSkip == false)
        #expect(harness.record?.recorderName == "태풍 (나)")
        #expect(harness.record?.timeText == "오후 8:10")
        #expect(harness.record?.canCancel == true)
        #expect(harness.record?.othersNote == nil)
    }

    @Test("가족장도 다른 사람의 기록은 취소하지 못하고 안내만 본다 [#22 AC-11, DOSE-7]")
    func othersRecord() async throws {
        let harness = try await Harness()

        harness.viewModel.rowTapped(ID.doseHeartAM)

        #expect(harness.record?.canCancel == false)
        #expect(harness.record?.othersNote == "기록을 남긴 엄마만 취소할 수 있어요")
    }

    @Test("시트의 먹였어요는 시트를 닫고 줄의 먹였어요와 같다 [#22 AC-4]")
    func giveFromSheet() async throws {
        let harness = try await Harness()
        harness.viewModel.rowTapped(ID.doseHeartPM)

        harness.viewModel.giveFromSheet()
        await settle()

        #expect(harness.viewModel.sheet == nil)
        #expect(harness.api.giveCount == 1)
        #expect(harness.row(ID.doseHeartPM)?.state == .done(
            memberIcon: .cloud, memberName: "태풍 (나)", timeText: "오후 8:10"
        ))
    }

    @Test("시트가 열린 동안 그 복용이 기록되면 시트를 닫는다 [#22 AC-22]")
    func closesWhenRecorded() async throws {
        let harness = try await Harness()
        harness.viewModel.rowTapped(ID.doseHeartPM)
        try await harness.api.mock.simulateRecord(doseId: ID.doseHeartPM, by: ID.sister, kind: .given)

        await harness.viewModel.load()

        #expect(harness.viewModel.sheet == nil)
    }
}

// MARK: - 건너뛰기

@MainActor
struct TodayViewModelSkipTests {
    private func openSkip(_ harness: Harness) {
        harness.viewModel.rowTapped(ID.doseHeartPM)
        harness.viewModel.openSkip()
    }

    @Test("건너뛰기 시트는 약과 시각을 보이고 사유는 비어 있다 [#22 AC-5]")
    func skipSheet() async throws {
        let harness = try await Harness()

        openSkip(harness)

        #expect(harness.viewModel.sheet?.body == .skip(summary: "콩이 심장약 0.5정 · 오후 8:00"))
        #expect(harness.viewModel.skipReason.isEmpty)
        #expect(harness.viewModel.canConfirmSkip)
    }

    @Test("사유가 200자를 넘으면 건너뛸 수 없다 [#22 AC-7, DOSE-15]")
    func reasonLimit() async throws {
        let harness = try await Harness()
        openSkip(harness)

        harness.viewModel.skipReason = String(repeating: "가", count: 200)
        #expect(harness.viewModel.canConfirmSkip)
        harness.viewModel.skipReason += "가"

        #expect(!harness.viewModel.canConfirmSkip)
        harness.viewModel.confirmSkip()
        #expect(harness.viewModel.sheet != nil)
    }

    @Test("건너뛰면 바로 건너뜀 줄이 되고 앞뒤 공백을 지운 사유를 보낸다 [#22 AC-8, AC-9]")
    func skip() async throws {
        let harness = try await Harness()
        openSkip(harness)
        harness.viewModel.skipReason = "  병원에서 쉬래요 \n"

        harness.viewModel.confirmSkip()

        #expect(harness.viewModel.sheet == nil)
        #expect(harness.viewModel.toast?.toast == .skipped)
        #expect(harness.row(ID.doseHeartPM)?.state == .skip(
            memberIcon: .cloud, memberName: "태풍 (나)", timeText: "오후 8:10", reason: "병원에서 쉬래요"
        ))
        await settle()
        #expect(harness.api.skipReasons == ["병원에서 쉬래요"])
    }

    @Test("사유가 비었으면 없이 보낸다 [#22 AC-8]")
    func emptyReason() async throws {
        let harness = try await Harness()
        openSkip(harness)
        harness.viewModel.skipReason = "   "

        harness.viewModel.confirmSkip()
        await settle()

        #expect(harness.api.skipReasons == [nil])
    }

    @Test("건너뛰기가 실패하면 되돌리고 다시 시도는 같은 사유로 보낸다 [#22 AC-16]")
    func skipFails() async throws {
        let harness = try await Harness()
        harness.api.failSkip(with: URLError(.notConnectedToInternet))
        openSkip(harness)
        harness.viewModel.skipReason = "토해서 못 먹였어요"

        harness.viewModel.confirmSkip()
        await settle()

        #expect(harness.row(ID.doseHeartPM)?.state == .due)
        #expect(harness.viewModel.toast?.toast == .failed(.skip(ID.doseHeartPM, reason: "토해서 못 먹였어요")))
        harness.api.failSkip(with: nil)
        await harness.viewModel.retry(.skip(ID.doseHeartPM, reason: "토해서 못 먹였어요"))
        await settle()
        #expect(harness.api.skipReasons.last == "토해서 못 먹였어요")
    }
}

// MARK: - 취소

@MainActor
struct TodayViewModelCancelTests {
    private func recorded(_ harness: Harness, skip: Bool = false) async {
        if skip {
            harness.viewModel.rowTapped(ID.doseHeartPM)
            harness.viewModel.openSkip()
            harness.viewModel.confirmSkip()
        } else {
            harness.viewModel.give(ID.doseHeartPM)
        }
        await settle()
        harness.viewModel.rowTapped(ID.doseHeartPM)
    }

    @Test("놓침 시각 전의 취소 다이얼로그 [#22 AC-12]")
    func cancelDialog() async throws {
        let harness = try await Harness()
        await recorded(harness)

        harness.viewModel.requestCancel()

        #expect(harness.viewModel.sheet == nil)
        #expect(harness.viewModel.dialog?.kind == .cancel(
            doseId: ID.doseHeartPM,
            title: "기록을 취소할까요?",
            message: "콩이 심장약 0.5정 (오후 8:00) 기록을 지워요.",
            confirm: "기록 취소"
        ))
    }

    @Test("놓침 시각 뒤의 취소 다이얼로그 [#22 AC-13, DOSE-8]")
    func cancelAfterMiss() async throws {
        let harness = try await Harness()
        await recorded(harness)
        harness.clock.set(at(21, 1))

        harness.viewModel.requestCancel()

        #expect(harness.viewModel.dialog?.kind == .cancel(
            doseId: ID.doseHeartPM,
            title: "취소하면 놓침이 돼요",
            message: "예정 시각에서 1시간이 지났어요. 취소한 뒤 밤 12시 전까지는 다시 기록하거나 건너뛸 수 있어요.",
            confirm: "기록 취소"
        ))
    }

    @Test("건너뛰기 취소 다이얼로그 [#22 AC-14]")
    func cancelSkipDialog() async throws {
        let harness = try await Harness()
        await recorded(harness, skip: true)

        harness.viewModel.requestCancel()

        #expect(harness.viewModel.dialog?.kind == .cancel(
            doseId: ID.doseHeartPM,
            title: "건너뛰기를 취소할까요?",
            message: "콩이 심장약 0.5정 (오후 8:00)을 다시 먹일 약으로 돌려요.",
            confirm: "건너뛰기 취소"
        ))
    }

    @Test("취소를 확인하면 줄이 돌아가고 토스트가 나온다 [#22 AC-15]")
    func confirmCancel() async throws {
        let harness = try await Harness()
        await recorded(harness)
        harness.viewModel.requestCancel()

        harness.viewModel.confirmCancel(ID.doseHeartPM)
        await settle()

        #expect(harness.viewModel.dialog == nil)
        #expect(harness.row(ID.doseHeartPM)?.state == .due)
        #expect(harness.viewModel.toast?.toast == .canceled)
        #expect(harness.api.cancelCount == 1)
    }
}

// MARK: - 충돌

@MainActor
struct TodayViewModelConflictTests {
    @Test("누나가 먼저 먹였으면 다이얼로그가 알려 주고 줄은 누나의 기록이다 [#22 AC-17]")
    func alreadyGiven() async throws {
        let harness = try await Harness(.conflictGiven)

        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        #expect(harness.viewModel.dialog?.kind == .alreadyRecorded(
            memberIcon: .sun,
            title: "이미 누나가 기록했어요",
            message: "콩이 심장약 0.5정을 오후 8:10에 먹였다고 남겼어요. 두 번 먹이지 않게 확인해 주세요."
        ))
        #expect(harness.viewModel.toast?.toast == .dismiss)
        #expect(harness.row(ID.doseHeartPM)?.state == .done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:10"))
    }

    @Test("누나가 먼저 건너뛰었으면 건너뛰기를 취소해 달라고 안내한다 [#22 AC-18]")
    func alreadySkipped() async throws {
        let harness = try await Harness(.conflictSkipped)

        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        #expect(harness.viewModel.dialog?.kind == .alreadyRecorded(
            memberIcon: .sun,
            title: "이미 누나가 건너뛰었어요",
            message: "먹였다면 누나에게 건너뛰기를 취소해 달라고 해 주세요."
        ))
    }

    @Test("밤 12시가 지난 뒤의 거절은 시간이 지났다는 다이얼로그다 [#22 AC-20, DOSE-14]")
    func timePassed() async throws {
        let harness = try await Harness()
        harness.api.failGive(with: ApiError.conflict(.stale))
        let gate = Gate()
        harness.api.holdGive(gate)
        harness.viewModel.give(ID.doseHeartPM)
        harness.clock.set(day.adding(days: 1).at(LocalTime(hour: 0, minute: 1)))

        gate.open()
        await settle()

        #expect(harness.viewModel.dialog?.kind == .timePassed)
    }

    @Test("밤 12시 전의 그사이 바뀜은 새로 불러왔다는 다이얼로그다 [#22 AC-21]")
    func stale() async throws {
        let harness = try await Harness()
        harness.api.failGive(with: ApiError.conflict(.stale))

        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        #expect(harness.viewModel.dialog?.kind == .stale)
    }
}
