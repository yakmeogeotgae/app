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

/// 테스트가 옮기는 시계
private final class TodayTestClock: AppClock {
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

/// 기다림을 기록하고, 테스트가 풀 때까지 기다린다
private final class Sleeper: Sendable {
    private let state = OSAllocatedUnfairLock(initialState: (durations: [Duration](), gates: [Gate]()))

    var durations: [Duration] {
        state.withLock { $0.durations }
    }

    func sleep(_ duration: Duration) async throws {
        let gate = Gate()
        state.withLock {
            $0.durations.append(duration)
            $0.gates.append(gate)
        }
        try await gate.wait()
    }

    /// 지금 기다리는 것을 모두 푼다
    func releaseAll() {
        let gates = state.withLock { state in
            defer { state.gates = [] }
            return state.gates
        }
        gates.forEach { $0.open() }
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
    let clock: TodayTestClock
    let sleeper = Sleeper()
    let viewModel: TodayViewModel

    init(_ scenario: MockScenario = .design, now: Date = at(20, 10)) async throws {
        clock = TodayTestClock(now)
        api = ControlledApi(mock: MockApiClient(clock: clock, scenario: scenario))
        let family = try #require(try await api.families().first { $0.id == ID.family })
        let sleeper = sleeper
        viewModel = TodayViewModel(
            family: family,
            repository: TodayRepository(api: api),
            clock: clock,
            sleep: { try await sleeper.sleep($0) }
        )
        await viewModel.load()
    }

    func row(_ doseId: String) -> DoseRowItem? {
        guard let content = viewModel.content else { return nil }
        let groups = content.groups + (content.fold?.groups ?? [])
        return (groups.flatMap(\.rows) + (content.dawn?.rows ?? [])).first { $0.id == doseId }
    }
}

// MARK: - 불러오기

@MainActor
struct TodayViewModelLoadTests {
    @Test("불러오면 오늘 화면의 값이 있다 [#21 AC-1]")
    func load() async throws {
        let harness = try await Harness()

        #expect(await harness.viewModel.load())
        #expect(harness.viewModel.phase == .loaded)
        #expect(harness.viewModel.content?.header.countText == "오늘 3/6")
    }

    @Test("처음 불러오기가 실패하면 오류 화면이다 [#21 AC-27]")
    func firstLoadFails() async throws {
        let clock = TodayTestClock(at(20, 10))
        let api = ControlledApi(mock: MockApiClient(clock: clock))
        api.failLoad(with: URLError(.notConnectedToInternet))
        let family = try #require(try await api.families().first)
        let viewModel = TodayViewModel(family: family, repository: TodayRepository(api: api), clock: clock)

        await viewModel.load()

        #expect(viewModel.phase == .failed)
        #expect(viewModel.content == nil)
    }

    @Test("다시 불러오기가 실패하면 보던 목록을 그대로 둔다 [#21 AC-27]")
    func reloadFailsKeepsContent() async throws {
        let harness = try await Harness()
        harness.api.failLoad(with: ApiError.server)

        let refreshed = await harness.viewModel.load()

        // 당겨서 새로고침은 실패하면 성공 문구를 보이지 않는다(#38 AC-3)
        #expect(!refreshed)
        #expect(harness.viewModel.phase == .loaded)
        #expect(harness.viewModel.content?.header.countText == "오늘 3/6")
    }

    @Test("다음 경계는 오후 10시 복용을 기록할 수 있게 되는 오후 9시다 [#21 AC-22, DOSE-12]")
    func nextRefreshDelay() async throws {
        let harness = try await Harness()

        #expect(harness.viewModel.nextRefreshDelay() == .seconds(50 * 60))
    }

    @Test("경계 시각까지 기다린 뒤 서버 값으로 다시 불러온다 [#21 AC-22]")
    func refreshAtBoundary() async throws {
        let harness = try await Harness()
        let loop = Task { await harness.viewModel.refreshAtBoundaries() }
        await settle()
        try await harness.api.mock.simulateRecord(doseId: ID.doseHeartPM, by: ID.sister, kind: .given)
        harness.clock.set(at(21, 0))

        harness.sleeper.releaseAll()
        await settle()
        loop.cancel()

        #expect(harness.sleeper.durations.first == .seconds(50 * 60))
        #expect(harness.viewModel.content?.header.countText == "오늘 4/6")
        #expect(harness.row(ID.doseKidney)?.state == .ready)
    }
}

// MARK: - 먹였어요

@MainActor
struct TodayViewModelGiveTests {
    @Test("먹였어요를 누르면 요청이 끝나기 전에 줄과 수가 바뀌고 되돌리기 토스트가 나온다 [#21 AC-11, AC-3, H2-DoseDone]")
    func giveIsImmediate() async throws {
        let harness = try await Harness()
        let gate = Gate()
        harness.api.holdGive(gate)

        harness.viewModel.give(ID.doseHeartPM)

        #expect(harness.row(ID.doseHeartPM)?.state == .done(
            memberIcon: .cloud,
            memberName: "태풍 (나)",
            timeText: "오후 8:10"
        ))
        #expect(harness.viewModel.content?.header.countText == "오늘 4/6")
        #expect(harness.viewModel.content?.header.mood == .cheer)
        #expect(harness.viewModel.toast?.toast == .given(
            message: "콩이 심장약을 먹였어요. 가족에게 알렸어요",
            doseId: ID.doseHeartPM
        ))
        #expect(harness.viewModel.celebration?.kind == .paw)
        gate.open()
        await settle()
        #expect(harness.api.giveCount == 1)
        #expect(harness.row(ID.doseHeartPM)?.state == .done(
            memberIcon: .cloud,
            memberName: "태풍 (나)",
            timeText: "오후 8:10"
        ))
    }

    @Test("놓친 복용을 먹였어요 하면 늦은 기록 토스트다 [#21 AC-12, DOSE-6]")
    func lateGive() async throws {
        let harness = try await Harness()

        harness.viewModel.give(ID.doseEarDrop)

        #expect(harness.viewModel.toast?.toast == .given(message: "오후 7:00 약을 늦게 기록했어요", doseId: ID.doseEarDrop))
    }

    @Test("요청이 끝나기 전에 다시 누르면 요청을 한 번만 보낸다 [#21 AC-13]")
    func doubleTap() async throws {
        let harness = try await Harness()
        let gate = Gate()
        harness.api.holdGive(gate)

        harness.viewModel.give(ID.doseHeartPM)
        harness.viewModel.give(ID.doseHeartPM)
        await settle()
        gate.open()
        await settle()
        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        #expect(harness.api.giveCount == 1)
    }

    @Test("기록할 수 있는 때보다 앞의 복용은 기록하지 않는다 [#21 AC-5, DOSE-12]")
    func waitIsIgnored() async throws {
        let harness = try await Harness()

        harness.viewModel.give(ID.doseKidney)
        await settle()

        #expect(harness.api.giveCount == 0)
        #expect(harness.viewModel.toast == nil)
    }

    @Test("오프라인으로 실패하면 누르기 전으로 돌아가고 기록 실패 토스트가 나온다 [#21 AC-15, AC-18]")
    func offlineFailure() async throws {
        let harness = try await Harness()
        harness.api.failGive(with: URLError(.notConnectedToInternet))

        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        #expect(harness.row(ID.doseHeartPM)?.state == .due)
        #expect(harness.viewModel.content?.header.countText == "오늘 3/6")
        #expect(harness.viewModel.content?.header.mood == .sad)
        #expect(harness.viewModel.toast?.toast == .failed(.give(ID.doseHeartPM)))
        #expect(harness.api.giveCount == 1)
    }

    @Test("5xx로 실패해도 되돌리고 다시 시도는 같은 복용을 다시 기록한다 [#21 AC-15]")
    func retryAfterServerError() async throws {
        let harness = try await Harness()
        harness.api.failGive(with: ApiError.server)
        harness.viewModel.give(ID.doseHeartPM)
        await settle()
        harness.api.failGive(with: nil)

        await harness.viewModel.retry(.give(ID.doseHeartPM))
        await settle()

        #expect(harness.api.giveCount == 2)
        #expect(harness.viewModel.content?.header.countText == "오늘 4/6")
    }

    @Test("409 이미 기록됨이면 되돌리고 서버 값으로 다시 불러오며 토스트를 닫는다 [#21 AC-16, DOSE-3]")
    func conflict() async throws {
        let harness = try await Harness()
        try await harness.api.mock.simulateRecord(doseId: ID.doseHeartPM, by: ID.sister, kind: .given)

        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        #expect(harness.row(ID.doseHeartPM)?.state == .done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:10"))
        #expect(harness.viewModel.toast?.toast == .dismiss)
        #expect(harness.viewModel.content?.header.mood != .cheer)
    }

    @Test("cheer와 펼친 묶음은 되돌리기 시간 5초 뒤에 끝난다 [#21 AC-3, AC-7]")
    func cheerEnds() async throws {
        let harness = try await Harness()
        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        harness.sleeper.releaseAll()
        await settle()

        #expect(harness.sleeper.durations == [.seconds(Motion.undoWindow)])
        #expect(harness.viewModel.content?.header.mood == .sad)
        #expect(harness.viewModel.content?.fold?.title == "4개 모두 챙겼어요")
    }

    @Test("그날 마지막 약이면 마스코트 효과 뒤에 다 챙김으로 바뀐다 [#21 AC-20, M3c·M7]")
    func lastDose() async throws {
        let harness = try await Harness(now: at(21, 30))
        harness.viewModel.give(ID.doseEarDrop)
        harness.viewModel.give(ID.doseHeartPM)
        await settle()
        harness.sleeper.releaseAll()
        await settle()

        harness.viewModel.give(ID.doseKidney)

        #expect(harness.viewModel.celebration?.kind == .mascot)
        #expect(harness.viewModel.content?.header.statusText == "챙겼어요")
        #expect(harness.viewModel.content?.header.mood == .cheer)
        await settle()
        harness.sleeper.releaseAll()
        await settle()
        #expect(harness.sleeper.durations.last == .seconds(ComponentMotion.donePop))
        #expect(harness.viewModel.content?.header.statusText == "다 챙겼어요")
        #expect(harness.viewModel.content?.header.mood == .sleep)
        #expect(harness.viewModel.content?.groups.isEmpty == true)
    }

    @Test("내일 새벽 복용은 오늘의 수에 넣지 않고 발도장이다 [#21 AC-24]")
    func dawnGive() async throws {
        let harness = try await Harness(.lateNight, now: at(23, 40))

        harness.viewModel.give(ID.doseThyroid)
        await settle()

        #expect(harness.viewModel.celebration?.kind == .paw)
        #expect(harness.viewModel.content?.header.countText == "오늘 6/6")
        #expect(harness.api.giveCount == 1)
    }
}

// MARK: - 되돌리기

@MainActor
struct TodayViewModelUndoTests {
    @Test("되돌리기는 내 기록을 취소하고 줄과 수를 되돌린다 [#21 AC-14, DOSE-7]")
    func undo() async throws {
        let harness = try await Harness()
        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        await harness.viewModel.undo(ID.doseHeartPM)

        #expect(harness.api.cancelCount == 1)
        #expect(harness.row(ID.doseHeartPM)?.state == .due)
        #expect(harness.viewModel.content?.header.countText == "오늘 3/6")
        #expect(harness.viewModel.content?.header.mood == .sad)
        #expect(harness.viewModel.toast?.toast == .canceled)
    }

    @Test("놓침 경계가 지난 복용을 되돌리면 놓침이다 [#21 AC-14, DOSE-8]")
    func undoAfterMissed() async throws {
        let harness = try await Harness()
        harness.viewModel.give(ID.doseEarDrop)
        await settle()

        await harness.viewModel.undo(ID.doseEarDrop)

        #expect(harness.row(ID.doseEarDrop)?.state == .miss)
    }

    @Test("기록 요청이 끝나기 전에 되돌리면 기록이 끝난 뒤 취소한다 [#21 AC-14]")
    func undoWhileGiving() async throws {
        let harness = try await Harness()
        let gate = Gate()
        harness.api.holdGive(gate)
        harness.viewModel.give(ID.doseHeartPM)

        let undo = Task { await harness.viewModel.undo(ID.doseHeartPM) }
        await settle()
        #expect(harness.api.cancelCount == 0)
        gate.open()
        await undo.value

        #expect(harness.api.cancelCount == 1)
        #expect(harness.row(ID.doseHeartPM)?.state == .due)
    }

    @Test("되돌리기가 오프라인으로 실패하면 먹임으로 돌아가고 다시 시도는 취소를 다시 한다 [#21 AC-17]")
    func undoFails() async throws {
        let harness = try await Harness()
        harness.viewModel.give(ID.doseHeartPM)
        await settle()
        harness.api.failCancel(with: URLError(.notConnectedToInternet))

        await harness.viewModel.undo(ID.doseHeartPM)

        #expect(harness.row(ID.doseHeartPM)?.state == .done(
            memberIcon: .cloud,
            memberName: "태풍 (나)",
            timeText: "오후 8:10"
        ))
        #expect(harness.viewModel.toast?.toast == .failed(.undo(ID.doseHeartPM)))
        harness.api.failCancel(with: nil)
        await harness.viewModel.retry(.undo(ID.doseHeartPM))
        #expect(harness.api.cancelCount == 2)
        #expect(harness.row(ID.doseHeartPM)?.state == .due)
    }

    @Test("다른 사람의 기록은 되돌리지 않는다 [#21 AC-14, DOSE-7]")
    func undoOthers() async throws {
        let harness = try await Harness()

        await harness.viewModel.undo(ID.doseHeartAM)

        #expect(harness.api.cancelCount == 0)
    }
}

// MARK: - 리뷰에서 더한 거절과 순서

@MainActor
struct TodayViewModelRejectTests {
    @Test(
        "기록이 403, 404로 거절되면 되돌리고 앞 토스트를 치우고 다시 불러온다 [#21 AC-16, #37 AC-11]",
        arguments: [ApiError.forbidden, ApiError.notFound]
    )
    func giveRejected(_ error: ApiError) async throws {
        let harness = try await Harness()
        harness.api.failGive(with: error)
        let loadsBefore = harness.api.loadCount

        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        #expect(harness.row(ID.doseHeartPM)?.state == .due)
        #expect(harness.viewModel.content?.header.countText == "오늘 3/6")
        // 404는 지워졌다고 알린다(#37 AC-11)
        #expect(harness.viewModel.toast?.toast == (error == .notFound ? .deleted : .dismiss))
        #expect(harness.api.loadCount > loadsBefore)
    }

    @Test("되돌리기가 오프라인이 아닌 이유로 거절되면 기록을 되돌려 보이고 다시 불러온다 [#21 AC-17]")
    func undoRejected() async throws {
        let harness = try await Harness()
        harness.viewModel.give(ID.doseHeartPM)
        await settle()
        harness.api.failCancel(with: ApiError.forbidden)
        let loadsBefore = harness.api.loadCount

        await harness.viewModel.undo(ID.doseHeartPM)

        #expect(harness.row(ID.doseHeartPM)?.state == .done(
            memberIcon: .cloud,
            memberName: "태풍 (나)",
            timeText: "오후 8:10"
        ))
        #expect(harness.viewModel.toast?.toast == .dismiss)
        #expect(harness.api.loadCount > loadsBefore)
    }

    @Test("기록 전에 읽기 시작한 불러오기가 기록 뒤에 와도 방금 한 기록을 지우지 않는다 [#21 AC-11]")
    func staleLoadAfterGive() async throws {
        let harness = try await Harness()
        let gate = Gate()
        harness.api.holdLoad(gate)
        let reload = Task { await harness.viewModel.load() }
        await settle()

        harness.viewModel.give(ID.doseHeartPM)
        await settle()
        gate.open()
        _ = await reload.value

        #expect(harness.viewModel.content?.header.countText == "오늘 4/6")
        #expect(harness.row(ID.doseHeartPM)?.state == .done(
            memberIcon: .cloud,
            memberName: "태풍 (나)",
            timeText: "오후 8:10"
        ))
    }
}

@MainActor
struct TodayViewModelMergeTests {
    @Test("불러오는 사이 먹였어요를 눌러도 그 불러오기의 다른 가족 기록이 함께 보인다 [#21 AC-23, 리뷰]")
    func loadAndGiveBothShow() async throws {
        let harness = try await Harness()
        try await harness.api.mock.simulateRecord(doseId: ID.doseEarDrop, by: ID.sister, kind: .given)
        let gate = Gate()
        harness.api.holdLoad(gate)
        let reload = Task { await harness.viewModel.load() }
        await settle()

        harness.viewModel.give(ID.doseHeartPM)
        await settle()
        gate.open()
        _ = await reload.value

        #expect(harness.viewModel.content?.header.countText == "오늘 5/6")
        #expect(harness.row(ID.doseEarDrop)?.state == .done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:10"))
    }

    @Test("새로고침 중에 다른 불러오기가 성공하면 새로고침도 성공이다 [#40]")
    func supersededReloadSucceeds() async throws {
        let harness = try await Harness()
        let gate = Gate()
        harness.api.holdLoad(gate)
        let pulled = Task { await harness.viewModel.load() }
        await settle()

        #expect(await harness.viewModel.load())
        gate.open()

        #expect(await pulled.value)
    }

    @Test("첫 불러오기가 취소되면 오류 화면으로 바꾸지 않는다 [#21 AC-27, 리뷰]")
    func canceledFirstLoad() async throws {
        let clock = TodayTestClock(at(20, 10))
        let api = ControlledApi(mock: MockApiClient(clock: clock))
        let family = try #require(try await api.families().first { $0.id == ID.family })
        let viewModel = TodayViewModel(family: family, repository: TodayRepository(api: api), clock: clock)
        api.holdLoad(Gate())
        let first = Task { await viewModel.load() }
        await settle()

        first.cancel()
        _ = await first.value

        #expect(viewModel.phase == .loading)
    }
}

@MainActor
struct TodayViewModelRunTests {
    @Test("앱이 앞에 오면 불러온다 [#21 AC-23]")
    func activeLoads() async throws {
        let clock = TodayTestClock(at(20, 10))
        let api = ControlledApi(mock: MockApiClient(clock: clock))
        let family = try #require(try await api.families().first { $0.id == ID.family })
        let viewModel = TodayViewModel(
            family: family, repository: TodayRepository(api: api), clock: clock,
            sleep: { _ in throw CancellationError() }
        )

        await viewModel.run(isActive: true)

        #expect(viewModel.phase == .loaded)
        #expect(api.loadCount == 2)
    }

    @Test("앱이 뒤에 있으면 불러오지 않는다 [#21 AC-23]")
    func inactiveSkips() async throws {
        let clock = TodayTestClock(at(20, 10))
        let api = ControlledApi(mock: MockApiClient(clock: clock))
        let family = try #require(try await api.families().first { $0.id == ID.family })
        let viewModel = TodayViewModel(family: family, repository: TodayRepository(api: api), clock: clock)

        await viewModel.run(isActive: false)

        #expect(viewModel.phase == .loading)
        #expect(api.loadCount == 0)
    }

    @Test("토스트의 되돌리기를 누르면 뷰모델이 취소를 보낸다 [#21 AC-14]")
    func undoTapped() async throws {
        let harness = try await Harness()
        harness.viewModel.give(ID.doseHeartPM)
        await settle()

        harness.viewModel.undoTapped(ID.doseHeartPM)
        await settle()

        #expect(harness.api.cancelCount == 1)
        #expect(harness.row(ID.doseHeartPM)?.state == .due)
    }
}

@MainActor
struct ScreenReloadTests {
    @Test("다시 불러오면 오늘의 값을 다시 읽는다 [#37 AC-2, AC-4]")
    func reload() async throws {
        let harness = try await Harness()
        let loads = harness.api.loadCount

        await ScreenReload.run(today: harness.viewModel, medication: nil, history: nil, family: nil)

        #expect(harness.api.loadCount > loads)
    }
}

// MARK: - 누른 푸시 (#43)

@MainActor
struct TodayViewModelPushTests {
    private func push(_ kind: PushPayload.Kind, doseId: String? = nil, at time: Date? = nil) -> PushPayload {
        PushPayload(kind: kind, familyId: ID.family, scheduledAt: time, doseId: doseId)
    }

    @Test("잔소리를 누르면 그 복용의 메뉴를 연다 [#43 AC-6, NOTI-18]")
    func nudgeOpensMenu() async throws {
        let harness = try await Harness()

        harness.viewModel.openPush(push(.nudge, doseId: MockData.ID.doseHeartPM))
        await settle()

        #expect(harness.viewModel.sheet?.doseId == MockData.ID.doseHeartPM)
    }

    @Test("이미 처리한 복용이면 메뉴 대신 기록한 사람을 알린다 [#43 AC-7]")
    func recordedDose() async throws {
        let harness = try await Harness()

        harness.viewModel.openPush(push(.doseDue, doseId: MockData.ID.doseHeartAM))
        await settle()

        #expect(harness.viewModel.sheet == nil)
        guard case let .alreadyRecorded(nickname) = harness.viewModel.toast?.toast else {
            Issue.record("토스트가 없다")
            return
        }
        #expect(!nickname.isEmpty)
    }

    @Test("복용이 여러 개이거나 놓침이면 그 시각으로 스크롤한다 [#43 AC-5]")
    func scrolls() async throws {
        let harness = try await Harness()

        harness.viewModel.openPush(push(.doseMissed, at: at(13, 0)))
        await settle()

        #expect(harness.viewModel.scrollTarget == at(13, 0))
        harness.viewModel.scrolled()
        #expect(harness.viewModel.scrollTarget == nil)
    }

    @Test("로그인이 만료돼 못 읽으면 누른 푸시를 남겨 다시 읽은 뒤에 연다 [#43 AC-10]")
    func keepsPushWhenExpired() async throws {
        let harness = try await Harness()
        harness.api.failLoad(with: ApiError.unauthorized)

        harness.viewModel.openPush(push(.nudge, doseId: MockData.ID.doseHeartPM))
        await settle()
        #expect(harness.viewModel.sheet == nil)

        harness.api.failLoad(with: nil)
        await harness.viewModel.load()

        #expect(harness.viewModel.sheet?.doseId == MockData.ID.doseHeartPM)
    }

    @Test("먹임 알림과 모르는 알림은 오늘 화면만 연다 [#43 AC-8]")
    func onlyToday() async throws {
        let harness = try await Harness()

        harness.viewModel.openPush(push(.doseGiven, at: at(20, 0)))
        await settle()

        #expect(harness.viewModel.sheet == nil)
        #expect(harness.viewModel.scrollTarget == nil)
    }
}

// MARK: - 누른 푸시의 가족 (#43)

@MainActor
struct PushOpenerTests {
    private let api = MockApiClient(clock: FixedClock(at(20, 10)))

    private func repository(_ store: InMemoryLastFamilyStore) -> FamilyRepository {
        FamilyRepository(api: api, lastFamilyStore: store)
    }

    @Test("다른 가족의 푸시는 그 가족으로 바꾸고 마지막 가족도 바꾼다 [#43 AC-4, NOTI-7]")
    func switchesFamily() async throws {
        let families = try await api.families()
        let flow = AppFlow()
        try flow.enterFamily(#require(families.first { $0.id == ID.family }))
        let payload = PushPayload(kind: .doseGiven, familyId: ID.studio)
        let inbox = PushInbox(pending: payload)
        let store = InMemoryLastFamilyStore(familyId: ID.family)

        await PushOpener.open(payload, inbox: inbox, flow: flow, family: repository(store), today: nil)

        #expect(flow.currentFamily?.id == ID.studio)
        #expect(flow.todayRequests == 1)
        #expect(await store.load() == ID.studio)
        // 그 가족의 오늘 화면이 생기면 마저 연다
        #expect(inbox.pending == payload)
    }

    @Test("지금 가족의 푸시는 오늘 탭을 요청하고 오늘 화면에 넘긴다 [#43 AC-4]")
    func sameFamily() async throws {
        let harness = try await Harness()
        let flow = AppFlow()
        try flow.enterFamily(#require(try await api.families().first { $0.id == ID.family }))
        let payload = PushPayload(kind: .nudge, familyId: ID.family, doseId: MockData.ID.doseHeartPM)
        let inbox = PushInbox(pending: payload)

        await PushOpener.open(
            payload, inbox: inbox, flow: flow,
            family: repository(InMemoryLastFamilyStore(familyId: nil)), today: harness.viewModel
        )
        await settle()

        #expect(flow.todayRequests == 1)
        #expect(inbox.pending == nil)
        #expect(harness.viewModel.sheet?.doseId == MockData.ID.doseHeartPM)
    }

    @Test("로그인이 만료됐으면 다른 가족의 푸시를 남긴다 [#43 AC-10]")
    func expired() async throws {
        let flow = AppFlow()
        try flow.enterFamily(#require(try await api.families().first { $0.id == ID.family }))
        let payload = PushPayload(kind: .nudge, familyId: ID.studio)
        let inbox = PushInbox(pending: payload)
        await api.simulateFailure(ApiError.unauthorized)

        await PushOpener.open(
            payload, inbox: inbox, flow: flow,
            family: repository(InMemoryLastFamilyStore(familyId: nil)), today: nil
        )

        #expect(inbox.pending == payload)
    }

    @Test("속하지 않은 가족의 푸시는 화면을 바꾸지 않는다 [#43 AC-9]")
    func unknownFamily() async throws {
        let flow = AppFlow()
        try flow.enterFamily(#require(try await api.families().first { $0.id == ID.family }))
        let payload = PushPayload(kind: .nudge, familyId: "family-unknown")
        let inbox = PushInbox(pending: payload)

        await PushOpener.open(
            payload, inbox: inbox, flow: flow,
            family: repository(InMemoryLastFamilyStore(familyId: nil)), today: nil
        )

        #expect(flow.currentFamily?.id == ID.family)
        #expect(flow.todayRequests == 0)
        #expect(inbox.pending == nil)
    }

    @Test("가족을 읽지 못하면 화면을 바꾸지 않는다 [#43 AC-9]")
    func familiesFail() async throws {
        let flow = AppFlow()
        try flow.enterFamily(#require(try await api.families().first { $0.id == ID.family }))
        let payload = PushPayload(kind: .nudge, familyId: ID.studio)
        let inbox = PushInbox(pending: payload)
        await api.simulateFailure(ApiError.server)

        await PushOpener.open(
            payload, inbox: inbox, flow: flow,
            family: repository(InMemoryLastFamilyStore(familyId: nil)), today: nil
        )

        #expect(flow.currentFamily?.id == ID.family)
        #expect(inbox.pending == nil)
    }

    @Test("탭 화면에 들어가기 전에는 푸시를 남긴다 [#43 AC-10]")
    func waitsForMain() async {
        let payload = PushPayload(kind: .nudge, familyId: ID.family)
        let inbox = PushInbox(pending: payload)

        await PushOpener.open(
            payload, inbox: inbox, flow: AppFlow(),
            family: repository(InMemoryLastFamilyStore(familyId: nil)), today: nil
        )

        #expect(inbox.pending == payload)
    }
}
