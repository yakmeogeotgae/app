import Foundation
import Observation
import YakCore

/// 기록 탭의 상태(#31). 고른 달, 날, 반려동물을 서버 값으로 불러온다. 가족을 바꾸면 새로 만든다.
@MainActor
@Observable
final class HistoryViewModel {
    enum Phase: Equatable {
        case loading
        /// 지금 고른 것을 한 번도 읽지 못함(AC-14)
        case failed
        case loaded
    }

    /// 지금 가족. 같은 가족의 값(이름, 구성원)이 바뀌면 화면이 갱신한다
    var family: Family
    private(set) var phase: Phase = .loading
    private(set) var content: HistoryContent?
    /// 오늘 복용의 예정 시각. 바뀌면 화면이 경계 시각의 기다림을 다시 시작한다
    private(set) var boundaries: [Date] = []

    @ObservationIgnored private let repository: HistoryRepository
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private let sleep: @Sendable (Duration) async throws -> Void
    @ObservationIgnored private var selection: HistoryContent.Selection
    @ObservationIgnored private var loaded: (selection: HistoryContent.Selection, snapshot: HistorySnapshot)?
    @ObservationIgnored private let loads = LatestLoad()
    /// 다른 날이나 달을 고르기 전에는 선택이 오늘을 따라간다. 뷰모델은 탭을 열기 전에 만들어진다(AC-1)
    @ObservationIgnored private var followsToday = true
    /// 고른 것을 바꿔 시작한 불러오기. 다시 바꾸면 앞의 것을 취소한다
    @ObservationIgnored private(set) var selectionTask: Task<Void, Never>?

    init(
        family: Family,
        repository: HistoryRepository,
        clock: AppClock,
        sleep: @escaping @Sendable (Duration) async throws -> Void = { try await Task.sleep(for: $0) }
    ) {
        self.family = family
        self.repository = repository
        self.clock = clock
        self.sleep = sleep
        let today = LocalDate(clock.now)
        selection = HistoryContent.Selection(month: YearMonth(today), date: today, petId: nil)
    }

    /// 화면이 앞에 있으면 불러오고 경계 시각마다 다시 불러온다(AC-15)
    func run(isActive: Bool) async {
        guard isActive else { return }
        await load()
        while !Task.isCancelled {
            do {
                try await sleep(nextRefreshDelay())
            } catch {
                return
            }
            await load()
        }
    }

    @discardableResult
    func load() async -> Bool {
        await loads.run { await self.load(isLatest: $0) }
    }

    private func load(isLatest: @MainActor () -> Bool) async -> Bool {
        followToday()
        let target = selection
        let today = LocalDate(clock.now)
        do {
            let snapshot = try await repository.load(
                family: family, month: target.month, date: target.date, petId: target.petId, today: today
            )
            guard isLatest() else { return false }
            // 고른 반려동물이 별이 됐으면 `전체`로 돌아간다(PET-10).
            if let petId = target.petId, !snapshot.day.pets.contains(where: { $0.id == petId && !$0.isStarred }) {
                return await selectAllAfterLoss()
            }
            loaded = (target, snapshot)
            phase = .loaded
            if boundaries != snapshot.todayScheduledAts {
                boundaries = snapshot.todayScheduledAts
            }
            rebuild()
            return true
        } catch {
            guard isLatest(), !Task.isCancelled else { return false }
            // 고른 반려동물이 지워졌다(백엔드 spec 168 AC-14)
            if error == .notFound, target.petId != nil {
                return await selectAllAfterLoss()
            }
            if loaded?.selection != target {
                phase = .failed
            }
            return false
        }
    }

    /// 오류 화면의 `다시 시도`
    func retry() {
        reload()
    }

    /// 뒤의 날짜와 다른 달의 날짜는 무시한다(AC-4)
    func selectDay(_ date: LocalDate) {
        guard date <= LocalDate(clock.now), YearMonth(date) == selection.month, date != selection.date else { return }
        followsToday = date == LocalDate(clock.now)
        select(month: selection.month, date: date, petId: selection.petId)
    }

    func selectPet(_ petId: String?) {
        guard petId != selection.petId else { return }
        select(month: selection.month, date: selection.date, petId: petId)
    }

    /// 이번 달이면 오늘, 지난 달이면 마지막 날, 뒤의 달이면 고른 날이 없다(AC-6)
    func moveMonth(by months: Int) {
        let month = selection.month.adding(months: months)
        let today = LocalDate(clock.now)
        let current = YearMonth(today)
        let date: LocalDate? = if month == current {
            today
        } else if month.firstDay < current.firstDay {
            month.lastDay
        } else {
            nil
        }
        followsToday = month == current
        select(month: month, date: date, petId: selection.petId)
    }

    private func followToday() {
        let today = LocalDate(clock.now)
        guard followsToday, selection.date != today else { return }
        selection = HistoryContent.Selection(month: YearMonth(today), date: today, petId: selection.petId)
        rebuild()
    }

    private func select(month: YearMonth, date: LocalDate?, petId: String?) {
        selection = HistoryContent.Selection(month: month, date: date, petId: petId)
        rebuild()
        reload()
    }

    private func reload() {
        selectionTask?.cancel()
        selectionTask = Task { [weak self] in
            await self?.load()
        }
    }

    private func selectAllAfterLoss() async -> Bool {
        selection = HistoryContent.Selection(month: selection.month, date: selection.date, petId: nil)
        rebuild()
        return await load()
    }

    private func nextRefreshDelay() -> Duration {
        let now = clock.now
        let next = TimeRules.nextRefresh(scheduledAts: boundaries, now: now)
        return .milliseconds(Int64((next.timeIntervalSince(now) * 1000).rounded(.up)))
    }

    /// 읽은 값 가운데 지금 고른 것에 맞는 부분만 보인다
    private func rebuild() {
        guard let loaded else { return }
        let (key, snapshot) = loaded
        content = HistoryContent(
            selection: selection,
            pets: snapshot.day.pets,
            marks: key.month == selection.month && key.petId == selection.petId ? snapshot.marks : nil,
            snapshot: key.date == selection.date ? snapshot.day : nil,
            now: clock.now
        )
    }
}
