import Foundation
import Testing
@testable import YakCore

struct TimeRulesTests {
    typealias Cases = TimeRulesCases

    @Test(
        "기록이 없는 복용의 줄 상태, 기록·잔소리 가능, 상태가 공유 사례와 같다 [#15 AC-1, AC-2, DOSE-5·12·14, NOTI-4]",
        arguments: Cases.shared.cases
    )
    func unrecordedDose(item: Cases.Row) {
        let scheduledAt = Cases.date(item.scheduled)
        let now = Cases.date(item.now)

        #expect(TimeRules.rowTiming(scheduledAt: scheduledAt, now: now).rawValue == item.row)
        #expect(TimeRules.canRecord(scheduledAt: scheduledAt, now: now) == item.canRecord)
        #expect(TimeRules.canNudge(scheduledAt: scheduledAt, now: now) == item.canNudge)
        #expect(TimeRules.unrecordedStatus(scheduledAt: scheduledAt, now: now).rawValue == item.status)
    }

    @Test(
        "실제 먹인 시각의 범위는 예정 1시간 전부터 지금까지다 [#15 AC-3, DOSE-13]",
        arguments: Cases.shared.givenTimeRange
    )
    func givenTimeRange(item: Cases.GivenTimeRange) {
        let range = TimeRules.givenTimeRange(scheduledAt: Cases.date(item.scheduled), now: Cases.date(item.now))

        #expect(range == Cases.date(item.earliest) ... Cases.date(item.latest))
    }

    @Test("기록할 수 있는 때보다 앞이면 실제 먹인 시각의 범위가 없다 [#15 AC-3, DOSE-12]")
    func givenTimeRangeBeforeWindow() {
        let range = TimeRules.givenTimeRange(scheduledAt: Cases.date("08:00"), now: Cases.date("06:59:59"))

        #expect(range == nil)
    }

    @Test(
        "취소 뒤 상태는 취소한 시각이 놓침의 경계 앞인지로 정한다 [#15 AC-4, DOSE-8]",
        arguments: Cases.shared.afterCancel
    )
    func statusAfterCancel(item: Cases.AfterCancel) {
        let status = TimeRules.statusAfterCancel(
            scheduledAt: Cases.date(item.scheduled),
            canceledAt: Cases.date(item.cancelAt)
        )

        #expect(status.rawValue == item.status)
    }

    @Test("건너뛰기는 예정한 날의 0시부터 밤 12시 전까지만 된다 [#15 AC-5, DOSE-15]", arguments: Cases.shared.skip)
    func canSkip(item: Cases.Skip) {
        #expect(TimeRules.canSkip(scheduledAt: Cases.date(item.scheduled), now: Cases.date(item.now)) == item.canSkip)
    }

    @Test("취소는 기록한 사람이 예정한 날의 밤 12시 전에만 한다 [#15 AC-6, DOSE-7]", arguments: Cases.shared.cancel)
    func canCancel(item: Cases.Cancel) {
        let result = TimeRules.canCancel(
            scheduledAt: Cases.date(item.scheduled),
            now: Cases.date(item.now),
            isRecorder: item.isRecorder
        )

        #expect(result == item.canCancel)
    }

    @Test("잔소리는 마지막으로 받은 때부터 10분을 기다린다 [#15 AC-7, NOTI-16]", arguments: Cases.shared.nudgeCooldown)
    func nudgeWait(item: Cases.NudgeCooldown) {
        let seconds = TimeRules.nudgeWaitSeconds(
            lastReceivedAt: item.lastReceivedAt.map(Cases.date),
            now: Cases.date(item.now)
        )

        #expect(seconds == item.waitSeconds)
    }

    @Test(
        "밤 11시부터 다음 날 0시~1시 전의 복용을 내일 새벽 구역에 보인다 [#21 AC-24, DOSE-12]",
        arguments: Cases.shared.tomorrowDawn
    )
    func tomorrowDawn(item: Cases.TomorrowDawn) {
        let result = TimeRules.isTomorrowDawn(scheduledAt: Cases.date(item.scheduled), now: Cases.date(item.now))

        #expect(result == item.inTomorrowDawn)
    }

    @Test(
        "다음에 다시 불러올 때는 복용의 경계, 밤 11시, 자정 중 지금 뒤의 가장 이른 시각이다 [#21 AC-22, DOSE-5·12·14]",
        arguments: Cases.shared.nextRefresh
    )
    func nextRefresh(item: Cases.NextRefresh) {
        let next = TimeRules.nextRefresh(scheduledAts: [Cases.date(item.scheduled)], now: Cases.date(item.now))

        #expect(next == Cases.date(item.next))
    }

    @Test("복용이 없으면 다음에 다시 불러올 때는 밤 11시나 자정이다 [#21 AC-22]")
    func nextRefreshWithoutDoses() {
        #expect(TimeRules.nextRefresh(scheduledAts: [], now: Cases.date("09:00")) == Cases.date("23:00:00"))
        #expect(TimeRules.nextRefresh(scheduledAts: [], now: Cases.date("23:00")) == Cases.date("+1d 00:00:00"))
    }

    @Test("복용이 여럿이면 가장 이른 경계에 다시 불러온다 [#21 AC-22, DOSE-5·12]")
    func nextRefreshOfSeveralDoses() {
        let scheduledAts = [Cases.date("08:00"), Cases.date("13:00"), Cases.date("20:00")]

        #expect(TimeRules.nextRefresh(scheduledAts: scheduledAts, now: Cases.date("09:05")) == Cases.date("12:00:00"))
    }
}

/// 기기의 시간대(`NSTimeZone.default`)를 바꾸는 테스트. 프로세스 전체의 값이라 이 묶음은 차례로 돈다.
@Suite(.serialized)
struct TimeRulesDeviceTimeZoneTests {
    private typealias Cases = TimeRulesCases

    /// 기기의 시간대를 잠시 바꿔 `body`를 돌리고 되돌린다.
    private func withDeviceTimeZone<T>(_ identifier: String, _ body: () throws -> T) throws -> T {
        let original = NSTimeZone.default
        NSTimeZone.default = try #require(TimeZone(identifier: identifier))
        defer { NSTimeZone.default = original }
        return try body()
    }

    @Test("기기의 시간대가 서울이 아니어도 판정이 서울일 때와 같다 [#15 AC-8]", arguments: ["America/New_York", "Pacific/Kiritimati"])
    func deviceTimeZoneDoesNotChangeRules(identifier: String) throws {
        // 서울 08:00의 복용은 뉴욕에서 전날 18:00이다. 뉴욕의 하루로 판정하면 마감, 0시, 놓침이 달라진다.
        let scheduledAt = Cases.date("08:00")
        let probes = ["06:59:59", "07:00:00", "09:01:00", "00:00:00", "23:59:59", "+1d 00:00:00", "-1d 23:59:59"]
            .map(Cases.date)
        func judge() -> [String] {
            probes.map { now in
                [
                    TimeRules.rowTiming(scheduledAt: scheduledAt, now: now).rawValue,
                    "\(TimeRules.canRecord(scheduledAt: scheduledAt, now: now))",
                    "\(TimeRules.canSkip(scheduledAt: scheduledAt, now: now))",
                    "\(TimeRules.canCancel(scheduledAt: scheduledAt, now: now, isRecorder: true))",
                    TimeRules.unrecordedStatus(scheduledAt: scheduledAt, now: now).rawValue,
                ].joined(separator: " ")
            }
        }

        let inSeoul = try withDeviceTimeZone("Asia/Seoul", judge)
        let elsewhere = try withDeviceTimeZone(identifier, judge)

        #expect(elsewhere == inSeoul)
        // 기대값은 사례 파일과 DOSE-14·15: 23:59:59까지 기록·건너뛰기·취소, 다음 날 0시에 닫힘, 전날에는 건너뛰기 못 함
        #expect(elsewhere[4] == "miss true true true MISSED")
        #expect(elsewhere[5] == "closed false false false MISSED")
        #expect(elsewhere[6] == "wait false false true PENDING")
    }
}
