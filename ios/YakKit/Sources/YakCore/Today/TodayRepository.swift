import Foundation

/// 오늘 화면의 읽기와 기록. 던지는 오류는 모두 `AppError`다(architecture.md 계층의 책임).
public struct TodayRepository: Sendable {
    private let api: any ApiClient

    public init(api: any ApiClient) {
        self.api = api
    }

    /// 그 가족의 오늘과 내일의 복용, 반려동물, 약, 구성원. `now`가 오늘을 정한다(가족 시간대).
    /// 내가 그 가족에 없으면 404다.
    public func load(family: Family, now: Date) async throws(AppError) -> TodaySnapshot {
        let today = LocalDate(now)
        return try await call {
            async let me = api.me()
            async let families = api.families()
            async let pets = api.pets(familyId: family.id)
            async let medications = api.medications(familyId: family.id)
            async let doses = api.doses(familyId: family.id, date: today)
            async let tomorrowDoses = api.doses(familyId: family.id, date: today.adding(days: 1))
            guard let current = try await families.first(where: { $0.id == family.id }) else {
                throw AppError.notFound
            }
            return try await TodaySnapshot(
                day: today,
                doses: doses,
                tomorrowDoses: tomorrowDoses,
                pets: pets,
                medications: medications,
                members: current.members,
                meId: me.id
            )
        }
    }

    /// 먹였어요. 누른 시각이 남는다(DOSE-2, DOSE-13)
    public func give(doseId: String) async throws(AppError) -> Dose {
        try await call { try await api.give(doseId: doseId, givenAt: nil) }
    }

    /// 건너뛰기(DOSE-15). 사유가 없으면 nil이다
    public func skip(doseId: String, reason: String?) async throws(AppError) -> Dose {
        try await call { try await api.skip(doseId: doseId, reason: reason) }
    }

    /// 내 기록의 취소(DOSE-7). 되돌리기와 기록 시트가 쓴다
    public func cancel(doseId: String) async throws(AppError) -> Dose {
        try await call { try await api.cancelRecord(doseId: doseId) }
    }

    /// 그 가족에서 지금 잔소리를 받을 수 없는 사람(NOTI-16)
    public func nudgeWaits(familyId: String) async throws(AppError) -> [NudgeWait] {
        try await call { try await api.nudgeWaits(familyId: familyId) }
    }

    /// 잔소리(NOTI-4). 한 명이라도 대기 중이면 `AppError.cooldown`이다
    public func nudge(doseId: String, recipientIds: [String], message: String) async throws(AppError) {
        try await call { try await api.nudge(doseId: doseId, recipientIds: recipientIds, message: message) }
    }

    private func call<T>(_ body: () async throws -> T) async throws(AppError) -> T {
        do {
            return try await body()
        } catch {
            throw AppError(error)
        }
    }
}
