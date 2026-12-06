import Foundation
import Testing
@testable import YakCore

/// `shared/time-rules-cases.json`. 두 앱의 테스트가 같은 파일을 읽는다. 사례를 테스트 코드에 복사하지 않는다.
struct TimeRulesCases: Decodable {
    struct Row: Decodable, CustomTestStringConvertible {
        let scheduled: String
        let now: String
        let row: String
        let canRecord: Bool
        let canNudge: Bool
        let status: String
        var testDescription: String {
            "\(scheduled) @ \(now)"
        }
    }

    struct GivenTimeRange: Decodable, CustomTestStringConvertible {
        let scheduled: String
        let now: String
        let earliest: String
        let latest: String
        var testDescription: String {
            "\(scheduled) @ \(now)"
        }
    }

    struct AfterCancel: Decodable, CustomTestStringConvertible {
        let scheduled: String
        let cancelAt: String
        let status: String
        var testDescription: String {
            "\(scheduled) 취소 \(cancelAt)"
        }
    }

    struct Skip: Decodable, CustomTestStringConvertible {
        let scheduled: String
        let now: String
        let canSkip: Bool
        var testDescription: String {
            "\(scheduled) @ \(now)"
        }
    }

    struct Cancel: Decodable, CustomTestStringConvertible {
        let scheduled: String
        let now: String
        let isRecorder: Bool
        let canCancel: Bool
        var testDescription: String {
            "\(scheduled) @ \(now) 기록한 사람 \(isRecorder)"
        }
    }

    struct NudgeCooldown: Decodable, CustomTestStringConvertible {
        let lastReceivedAt: String?
        let now: String
        let waitSeconds: Int
        var testDescription: String {
            "\(lastReceivedAt ?? "없음") @ \(now)"
        }
    }

    struct TomorrowDawn: Decodable, CustomTestStringConvertible {
        let scheduled: String
        let now: String
        let inTomorrowDawn: Bool
        var testDescription: String {
            "\(scheduled) @ \(now)"
        }
    }

    struct NextRefresh: Decodable, CustomTestStringConvertible {
        let scheduled: String
        let now: String
        let next: String
        var testDescription: String {
            "\(scheduled) @ \(now)"
        }
    }

    let cases: [Row]
    let givenTimeRange: [GivenTimeRange]
    let afterCancel: [AfterCancel]
    let skip: [Skip]
    let cancel: [Cancel]
    let nudgeCooldown: [NudgeCooldown]
    let tomorrowDawn: [TomorrowDawn]
    let nextRefresh: [NextRefresh]

    static let shared: TimeRulesCases = {
        let url = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent() // Support
            .deletingLastPathComponent() // YakCoreTests
            .deletingLastPathComponent() // Tests
            .deletingLastPathComponent() // YakKit
            .deletingLastPathComponent() // ios
            .deletingLastPathComponent() // 저장소
            .appendingPathComponent("shared/time-rules-cases.json")
        do {
            return try JSONDecoder().decode(TimeRulesCases.self, from: Data(contentsOf: url))
        } catch {
            fatalError("사례 파일을 읽지 못했다: \(url.path) \(error)")
        }
    }()

    /// 사례의 기준일. 예정 시각은 늘 이 날이다.
    static let baseDay = LocalDate(year: 2026, month: 12, day: 4)

    /// `HH:mm[:ss]`, 앞에 `+1d ` 또는 `-1d `가 붙으면 기준일의 다음 날, 전날이다.
    static func date(_ text: String) -> Date {
        var day = baseDay
        var clock = Substring(text)
        if let space = clock.firstIndex(of: " ") {
            let offset = clock[..<space]
            day = baseDay.adding(days: offset == "+1d" ? 1 : offset == "-1d" ? -1 : 0)
            precondition(offset == "+1d" || offset == "-1d", "모르는 날짜 표시: \(text)")
            clock = clock[clock.index(after: space)...]
        }
        let parts = clock.split(separator: ":").compactMap { Int($0) }
        precondition(parts.count == 2 || parts.count == 3, "모르는 시각: \(text)")
        let seconds = parts[0] * 3600 + parts[1] * 60 + (parts.count == 3 ? parts[2] : 0)
        return day.startOfDay.addingTimeInterval(TimeInterval(seconds))
    }
}
