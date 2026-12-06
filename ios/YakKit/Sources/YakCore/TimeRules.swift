import Foundation

/// 기록이 없는 복용의 줄 상태. `DoseRow`의 오른쪽 영역을 정한다(14-components 2절).
public enum DoseRowTiming: String, Sendable, CaseIterable {
    /// 예정 1시간 전보다 앞. 기록하지 못한다
    case wait
    /// 예정 1시간 전 ~ 예정 전. 먹였어요만
    case ready
    /// 예정 ~ 예정+1시간의 분 끝. 잔소리와 먹였어요
    case due
    /// 놓침 ~ 예정한 날의 밤 12시 전. 잔소리와 먹였어요
    case miss
    /// 예정한 날의 밤 12시가 지남. 버튼 없음
    case closed
}

/// 시간 판정의 한 곳(04 7절). 모든 함수는 예정 시각과 지금 시각을 받는 순수 함수다.
/// 하루는 가족 시간대(Asia/Seoul)의 0시부터 다음 날 0시 전까지다.
public enum TimeRules {
    /// 예정 1시간 전부터 기록한다(DOSE-12, DOSE-13). 놓침도 예정+1시간에서 센다(DOSE-5).
    static let hour: TimeInterval = 3600
    /// 한 사람이 같은 가족에서 잔소리를 다시 받기까지 600초(NOTI-16 "10분").
    public static let nudgeCooldownSeconds = 600

    // MARK: - 기록이 없는 복용

    public static func rowTiming(scheduledAt: Date, now: Date) -> DoseRowTiming {
        if now >= deadline(of: scheduledAt) {
            return .closed
        }
        if now < recordableFrom(scheduledAt) {
            return .wait
        }
        if now < scheduledAt {
            return .ready
        }
        if now < missedFrom(scheduledAt) {
            return .due
        }
        return .miss
    }

    /// 예정 1시간 전 ≤ 지금 < 예정한 날의 밤 12시 (DOSE-12, DOSE-14)
    public static func canRecord(scheduledAt: Date, now: Date) -> Bool {
        now >= recordableFrom(scheduledAt) && now < deadline(of: scheduledAt)
    }

    /// 예정 ≤ 지금 < 예정한 날의 밤 12시 (NOTI-4). 먹였거나 건너뛴 복용인지는 부르는 쪽이 본다.
    public static func canNudge(scheduledAt: Date, now: Date) -> Bool {
        now >= scheduledAt && now < deadline(of: scheduledAt)
    }

    /// 예정+1시간의 분이 끝났거나 예정한 날이 지났으면 놓침이다 (DOSE-5, DOSE-14).
    public static func unrecordedStatus(scheduledAt: Date, now: Date) -> DoseStatus {
        now >= missedFrom(scheduledAt) || now >= deadline(of: scheduledAt) ? .missed : .pending
    }

    // MARK: - 기록

    /// 실제 먹인 시각의 범위: 예정 1시간 전 ... 지금 (DOSE-13). 기록할 수 있는 때보다 앞이면 nil이다.
    public static func givenTimeRange(scheduledAt: Date, now: Date) -> ClosedRange<Date>? {
        let earliest = recordableFrom(scheduledAt)
        guard now >= earliest else { return nil }
        return earliest ... now
    }

    /// 예정한 날의 0시 ≤ 지금 < 예정한 날의 밤 12시 (DOSE-15)
    public static func canSkip(scheduledAt: Date, now: Date) -> Bool {
        now >= dayStart(of: scheduledAt) && now < deadline(of: scheduledAt)
    }

    /// 기록한 사람만, 예정한 날의 밤 12시 전까지 (DOSE-7). 가족장도 다른 사람의 기록은 취소하지 못한다.
    public static func canCancel(scheduledAt: Date, now: Date, isRecorder: Bool) -> Bool {
        isRecorder && now < deadline(of: scheduledAt)
    }

    /// 취소한 뒤의 상태 (DOSE-8): 놓침의 경계 앞이면 아직 먹이지 않음, 뒤면 놓침.
    public static func statusAfterCancel(scheduledAt: Date, canceledAt: Date) -> DoseStatus {
        unrecordedStatus(scheduledAt: scheduledAt, now: canceledAt)
    }

    // MARK: - 잔소리

    /// 그 사람이 잔소리를 다시 받기까지 남은 초. 올림하고, 받을 수 있으면 0이다 (NOTI-16).
    public static func nudgeWaitSeconds(lastReceivedAt: Date?, now: Date) -> Int {
        guard let lastReceivedAt else { return 0 }
        let remaining = lastReceivedAt.timeIntervalSince(now) + TimeInterval(nudgeCooldownSeconds)
        return max(0, Int(remaining.rounded(.up)))
    }

    // MARK: - 오늘 화면

    /// 그날 밤 11시. 이때부터 다음 날 0시~1시 전의 복용을 미리 기록할 수 있어 오늘 화면에 보인다(DOSE-12).
    public static func lateNightFrom(_ now: Date) -> Date {
        dayStart(of: now).addingTimeInterval(23 * hour)
    }

    /// 지금이 밤 11시 이후이고, 예정이 다음 날 0시 ≤ 예정 < 1시인지 (DOSE-12, 10-exceptions 5절 `내일 새벽`).
    public static func isTomorrowDawn(scheduledAt: Date, now: Date) -> Bool {
        let tomorrow = deadline(of: now)
        return now >= lateNightFrom(now) && scheduledAt >= tomorrow && scheduledAt < tomorrow.addingTimeInterval(hour)
    }

    /// 화면을 다시 불러올 때: 복용마다 기록 가능·예정·놓침·마감과, 지금 날의 밤 11시·자정 중 지금 뒤의 가장 이른 시각(04 7절).
    public static func nextRefresh(scheduledAts: [Date], now: Date) -> Date {
        let day = [lateNightFrom(now), deadline(of: now)]
        let doses = scheduledAts.flatMap { [recordableFrom($0), $0, missedFrom($0), deadline(of: $0)] }
        return (day + doses).filter { $0 > now }.min() ?? deadline(of: now)
    }

    // MARK: - 경계 시각

    /// 예정한 날의 0시
    public static func dayStart(of scheduledAt: Date) -> Date {
        FamilyCalendar.calendar.startOfDay(for: scheduledAt)
    }

    /// 예정한 날의 밤 12시 (다음 날 0시). 이 시각부터 기록, 건너뛰기, 취소, 잔소리를 하지 못한다.
    public static func deadline(of scheduledAt: Date) -> Date {
        LocalDate(scheduledAt).adding(days: 1).startOfDay
    }

    /// 예정 1시간 전
    public static func recordableFrom(_ scheduledAt: Date) -> Date {
        scheduledAt.addingTimeInterval(-hour)
    }

    /// 놓침이 되는 시각: 예정+1시간이 든 분이 끝나는 때. 8:00 → 9:01:00 (DOSE-5).
    public static func missedFrom(_ scheduledAt: Date) -> Date {
        let oneHourLater = scheduledAt.addingTimeInterval(hour).timeIntervalSinceReferenceDate
        return Date(timeIntervalSinceReferenceDate: (oneHourLater / 60).rounded(.down) * 60 + 60)
    }
}
