import Foundation
import os
import Testing
import YakCore
import YakDesign
@testable import Yakmeogeotgae

@MainActor
private func settle() async {
    for _ in 0 ..< 50 {
        await Task.yield()
    }
}

@MainActor
struct HistoryViewModelTests {
    private typealias ID = MockData.ID

    private let clock = FixedClock(MockData.designTime)
    private var today: LocalDate {
        LocalDate(MockData.designTime)
    }

    private func make() async throws -> (HistoryViewModel, ControlledApi) {
        let api = ControlledApi(mock: MockApiClient(clock: clock))
        let family = try #require(await api.families().first { $0.id == ID.family })
        let viewModel = HistoryViewModel(family: family, repository: HistoryRepository(api: api), clock: clock)
        await viewModel.load()
        return (viewModel, api)
    }

    private func day(_ viewModel: HistoryViewModel, _ number: Int) throws -> HistoryContent.Day {
        try #require(viewModel.content?.days.first { $0.date.day == number })
    }

    @Test("새로고침 중에 다른 불러오기가 성공하면 새로고침도 성공이다 [#161]")
    func supersededReloadSucceeds() async throws {
        let (viewModel, api) = try await make()
        let gate = Gate()
        api.holdLoad(gate)
        let pulled = Task { await viewModel.load() }
        await settle()

        #expect(await viewModel.load())
        gate.open()

        #expect(await pulled.value)
    }

    @Test("처음에는 전체와 오늘이 선택되고 별이 된 반려동물은 칩에 없다 [#31 AC-1, AC-7]")
    func initialState() async throws {
        let (viewModel, _) = try await make()

        #expect(viewModel.content?.chips.map(\.name) == ["전체", "콩이", "보리"])
        #expect(viewModel.content?.chips.map(\.isSelected) == [true, false, false])
        #expect(viewModel.content?.monthTitle == "2026년 12월")
        #expect(try day(viewModel, 4).isSelected)
        #expect(viewModel.content?.list?.title == "12월 4일 금요일")
        #expect(viewModel.content?.list?.rows.count == 6)
        #expect(viewModel.content?.summary == nil)
    }

    @Test("날짜마다 서버의 표시가 있고 뒤의 날짜는 누를 수 없다 [#31 AC-3, AC-4]")
    func marksAndFutureDays() async throws {
        let (viewModel, _) = try await make()

        #expect(try day(viewModel, 1).mark == .completed)
        #expect(try day(viewModel, 2).mark == .missed)
        #expect(try day(viewModel, 5).mark == nil)
        #expect(try day(viewModel, 5).isFuture)
        viewModel.selectDay(today.adding(days: 1))
        #expect(try day(viewModel, 4).isSelected)
    }

    @Test("지난 날짜의 목록에 늦은 기록과 탈퇴한 회원과 건너뜀이 보인다 [#31 AC-10, AC-11]")
    func pastDayRows() async throws {
        let (viewModel, _) = try await make()

        viewModel.selectDay(today.adding(days: -1))
        await viewModel.selectionTask?.value

        let states = viewModel.content?.list?.rows.map(\.state)
        #expect(states == [
            .done(memberIcon: .cloud, memberName: "태풍 (나)", timeText: "오전 8:06"),
            .done(memberIcon: .flower, memberName: "엄마", timeText: "오전 8:15"),
            .skip(memberIcon: .leaf, memberName: "아빠", timeText: "오후 1:05", reason: "병원에서 쉬래요"),
            .done(memberIcon: .sun, memberName: "누나", timeText: "오후 9:20 · 늦게 기록"),
            .done(memberIcon: nil, memberName: "탈퇴한 회원", timeText: "오후 10:02"),
        ])
    }

    @Test("오늘의 기록 없는 줄은 놓침 시각 뒤면 놓침이고 그 전이면 비어 있다 [#31 AC-12]")
    func unrecordedRows() async throws {
        let (viewModel, _) = try await make()

        #expect(viewModel.content?.list?.rows.map(\.state).suffix(3) == [.closed, .upcoming, .upcoming])
    }

    @Test("반려동물을 고르면 표시와 목록과 카드가 그 반려동물의 것이고 고른 날은 그대로다 [#31 AC-8, AC-9]")
    func petFilter() async throws {
        let (viewModel, _) = try await make()

        viewModel.selectPet(ID.kongi)
        await viewModel.selectionTask?.value

        #expect(viewModel.content?.summary?.title == "콩이의 12월")
        #expect(viewModel.content?.summary?.detail == "놓친 날 1일 · 모두 챙긴 날 2일")
        #expect(viewModel.content?.list?.rows.allSatisfy { $0.petName == "콩이" } == true)
        #expect(try day(viewModel, 4).isSelected)
        #expect(try day(viewModel, 4).mark == nil)
    }

    @Test("지난 달은 마지막 날, 뒤의 달은 고른 날이 없고, 이번 달은 오늘이다 [#31 AC-6]")
    func monthMove() async throws {
        let (viewModel, _) = try await make()

        viewModel.moveMonth(by: -1)
        await viewModel.selectionTask?.value
        #expect(viewModel.content?.monthTitle == "2026년 11월")
        #expect(try day(viewModel, 30).isSelected)
        #expect(viewModel.content?.list?.rows.isEmpty == true)

        viewModel.moveMonth(by: 2)
        await viewModel.selectionTask?.value
        #expect(viewModel.content?.monthTitle == "2027년 1월")
        #expect(viewModel.content?.list == nil)

        viewModel.moveMonth(by: -1)
        await viewModel.selectionTask?.value
        #expect(try day(viewModel, 4).isSelected)
    }

    @Test("날짜를 바꾼 뒤 불러오기가 실패하면 오류 화면이고, 다시 시도하면 보인다 [#31 AC-14]")
    func failureAfterSelection() async throws {
        let (viewModel, api) = try await make()
        api.failLoad(with: URLError(.notConnectedToInternet))

        viewModel.selectDay(today.adding(days: -1))
        await viewModel.selectionTask?.value
        #expect(viewModel.phase == .failed)

        api.failLoad(with: nil)
        viewModel.retry()
        await viewModel.selectionTask?.value
        #expect(viewModel.phase == .loaded)
    }

    @Test("같은 선택을 다시 불러오다 실패하면 보던 화면을 둔다 [#31 AC-14]")
    func failureOnRefresh() async throws {
        let (viewModel, api) = try await make()
        let before = viewModel.content
        #expect(await viewModel.load())
        api.failLoad(with: URLError(.notConnectedToInternet))

        let refreshed = await viewModel.load()

        #expect(!refreshed)
        #expect(viewModel.phase == .loaded)
        #expect(viewModel.content == before)
    }

    @Test("늦게 온 앞 선택의 결과는 버린다 [#31 AC-15]")
    func staleResultIsDropped() async throws {
        let (viewModel, api) = try await make()
        let gate = Gate()
        api.holdLoad(gate)

        let first = Task { await viewModel.load() }
        await settle()
        viewModel.selectDay(today.adding(days: -2))
        await viewModel.selectionTask?.value
        gate.open()
        _ = await first.value

        #expect(viewModel.content?.list?.title == "12월 2일 수요일")
    }

    @Test("지난 날짜를 보고 있어도 오늘의 다음 경계 시각까지 기다렸다가 다시 불러온다 [#31 AC-15]")
    func waitsForTodaysBoundary() async throws {
        let delays = Delays()
        let api = ControlledApi(mock: MockApiClient(clock: clock))
        let family = try #require(await api.families().first { $0.id == ID.family })
        let viewModel = HistoryViewModel(
            family: family, repository: HistoryRepository(api: api), clock: clock,
            sleep: { try delays.record($0, stoppingAfter: 2) }
        )
        viewModel.selectDay(today.adding(days: -1))
        await viewModel.selectionTask?.value
        let before = api.loadCount

        await viewModel.run(isActive: true)

        // 오후 8:10의 다음 경계는 신장 영양제의 기록 가능 시각(오후 9:00)이다.
        #expect(delays.values.first == .seconds(50 * 60))
        // 처음 한 번과 첫 기다림 뒤 한 번. 지난 날짜는 한 번에 날짜 둘을 읽는다.
        #expect(api.loadCount - before == 4)
    }

    @Test("탭을 열기 전에 날짜가 지나면 새 오늘이 선택된다 [#31 AC-1]")
    func followsTodayUntilChosen() async throws {
        let moving = MovingDayClock(MockData.designTime)
        let api = MockApiClient(clock: moving)
        let family = try #require(await api.families().first { $0.id == ID.family })
        let viewModel = HistoryViewModel(family: family, repository: HistoryRepository(api: api), clock: moving)

        moving.advance(days: 28)
        await viewModel.load()

        #expect(viewModel.content?.monthTitle == "2027년 1월")
        #expect(viewModel.content?.days.first { $0.isSelected }?.date.day == 1)
    }

    @Test("별로 보낸 반려동물의 복용은 목록과 표시에 없다 [#31 AC-7, PET-10]")
    func starredPetIsHidden() async throws {
        let (viewModel, _) = try await make()

        viewModel.selectDay(today.adding(days: -3))
        await viewModel.selectionTask?.value

        #expect(try day(viewModel, 1).mark == .completed)
        #expect(viewModel.content?.list?.rows.contains { $0.id == ID.doseChocoLeft } == false)
    }

    @Test("별이 됐거나 지워진 반려동물을 고르면 전체로 돌아간다", arguments: [ID.choco, ID.nabi])
    func lostPetFallsBackToAll(petId: String) async throws {
        // lint-vm: covers AppError.notFound
        let (viewModel, _) = try await make()

        viewModel.selectPet(petId)
        await viewModel.selectionTask?.value

        #expect(viewModel.phase == .loaded)
        #expect(viewModel.content?.chips.map(\.isSelected) == [true, false, false])
        #expect(viewModel.content?.summary == nil)
    }

    @Test("처음 불러오기가 실패하면 오류 화면이다 [#31 AC-14]")
    func firstLoadFailure() async throws {
        let api = ControlledApi(mock: MockApiClient(clock: clock))
        let family = try #require(await api.families().first { $0.id == ID.family })
        let viewModel = HistoryViewModel(family: family, repository: HistoryRepository(api: api), clock: clock)
        api.failLoad(with: URLError(.notConnectedToInternet))

        await viewModel.load()

        #expect(viewModel.phase == .failed)
    }

    @Test("예정 1시간의 분이 끝난 뒤에 남긴 먹임만 늦게 기록이다 [#31 AC-10, DOSE-5]", arguments: [
        (0, 59, "오전 8:59"), (1, 0, "오전 9:00"), (1, 1, "오전 9:01 · 늦게 기록"),
    ])
    func lateBoundary(hours: Int, minutes: Int, expected: String) async throws {
        let api = MockApiClient(clock: clock)
        let family = try #require(await api.families().first { $0.id == ID.family })
        let day = today.adding(days: -1)
        let scheduled = day.at(LocalTime(hour: 8, minute: 0))
        let recorded = scheduled.addingTimeInterval(TimeInterval(hours * 3600 + minutes * 60))
        let record = DoseRecord(
            kind: .given, memberId: ID.mom, recordedAt: recorded, givenAt: nil, skipReason: nil, canceledAt: nil
        )
        let dose = Dose(
            id: "dose", prescriptionId: "rx", petId: ID.kongi, medicationId: ID.heart, scheduledAt: scheduled,
            amount: 1, status: .given, recordedBy: ID.mom, recordedAt: recorded, givenAt: nil, skipReason: nil,
            history: [record]
        )
        let snapshot = try await TodaySnapshot(
            day: day, doses: [dose], tomorrowDoses: [], pets: api.pets(familyId: ID.family),
            medications: api.medications(familyId: ID.family), members: family.members, meId: ID.taepung
        )

        let content = HistoryContent(
            selection: .init(month: YearMonth(day), date: day, petId: nil),
            pets: snapshot.pets, marks: [], snapshot: snapshot, now: MockData.designTime
        )

        #expect(content.list?.rows.first?.state
            == .done(memberIcon: .flower, memberName: "엄마", timeText: expected))
    }
}

private final class Delays: Sendable {
    private let state = OSAllocatedUnfairLock(initialState: [Duration]())

    var values: [Duration] {
        state.withLock { $0 }
    }

    /// `limit`번째 기다림에서 던져 `run`의 반복을 끝낸다
    func record(_ delay: Duration, stoppingAfter limit: Int) throws {
        let count = state.withLock { delays in
            delays.append(delay)
            return delays.count
        }
        if count >= limit {
            throw CancellationError()
        }
    }
}

private final class MovingDayClock: AppClock {
    private let state: OSAllocatedUnfairLock<Date>

    init(_ now: Date) {
        state = OSAllocatedUnfairLock(initialState: now)
    }

    var now: Date {
        state.withLock { $0 }
    }

    func advance(days: Int) {
        state.withLock { $0 = $0.addingTimeInterval(TimeInterval(days * 86400)) }
    }
}
