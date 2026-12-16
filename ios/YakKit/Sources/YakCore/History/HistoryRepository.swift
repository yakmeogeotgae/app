import Foundation

/// 기록 탭의 서버 값 한 벌(#31)
public struct HistorySnapshot: Sendable, Equatable {
    /// 고른 달의 표시. 고른 반려동물이 있으면 그 반려동물의 것이다
    public let marks: [DoseDayMark]
    /// 고른 날의 복용과 가족의 값. 고른 날이 없으면 `doses`가 비어 있다
    public let day: TodaySnapshot

    /// 오늘 복용의 예정 시각. 고른 날과 상관없이 다시 불러올 때를 정한다
    public let todayScheduledAts: [Date]

    public init(marks: [DoseDayMark], day: TodaySnapshot, todayScheduledAts: [Date]) {
        self.todayScheduledAts = todayScheduledAts
        self.marks = marks
        self.day = day
    }
}

/// 기록 탭의 읽기. 던지는 오류는 모두 `AppError`다.
public struct HistoryRepository: Sendable {
    private let api: any ApiClient

    public init(api: any ApiClient) {
        self.api = api
    }

    public func load(
        family: Family,
        month: YearMonth,
        date: LocalDate?,
        petId: String?,
        today: LocalDate
    ) async throws(AppError) -> HistorySnapshot {
        do {
            async let me = api.me()
            async let families = api.families()
            async let pets = api.pets(familyId: family.id)
            async let medications = api.medications(familyId: family.id)
            async let marks = api.doseMarks(familyId: family.id, month: month, petId: petId)
            async let todayDoses = api.doses(familyId: family.id, date: today)
            let doses: [Dose] = if let date, date != today {
                try await api.doses(familyId: family.id, date: date)
            } else if date != nil {
                try await todayDoses
            } else {
                []
            }
            guard let current = try await families.first(where: { $0.id == family.id }) else {
                throw AppError.notFound
            }
            return try await HistorySnapshot(
                marks: marks,
                day: TodaySnapshot(
                    day: date ?? month.firstDay,
                    doses: doses,
                    tomorrowDoses: [],
                    pets: pets,
                    medications: medications,
                    members: current.members,
                    meId: me.id
                ),
                todayScheduledAts: todayDoses.map(\.scheduledAt)
            )
        } catch {
            throw AppError(error)
        }
    }
}
