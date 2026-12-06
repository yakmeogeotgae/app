import Foundation
import Testing
@testable import YakCore

struct KoreanTimeTests {
    private let day = LocalDate(year: 2026, month: 12, day: 4)

    @Test(
        "시각은 0시대 오전, 12시대 낮, 13시부터 오후로 적는다 [#21 AC-5, App-2-Home, C1-HomeMissed, H5-LateNight]",
        arguments: [
            (0, 30, "오전 0:30"),
            (8, 0, "오전 8:00"),
            (11, 59, "오전 11:59"),
            (12, 0, "낮 12:00"),
            (12, 59, "낮 12:59"),
            (13, 0, "오후 1:00"),
            (19, 0, "오후 7:00"),
            (23, 40, "오후 11:40"),
        ]
    )
    func time(hour: Int, minute: Int, expected: String) {
        let date = day.at(LocalTime(hour: hour, minute: minute))

        #expect(KoreanTime.time(date) == expected)
    }

    @Test("날짜는 월, 일, 요일이다 [#21 AC-1, App-2-Home, H5-LateNight]")
    func date() {
        #expect(KoreanTime.date(day) == "12월 4일 금요일")
        #expect(KoreanTime.date(day.adding(days: 1)) == "12월 5일 토요일")
        #expect(KoreanTime.date(LocalDate(year: 2026, month: 12, day: 6)) == "12월 6일 일요일")
    }

    @Test(
        "양은 정수면 소수점 없이, 아니면 뒤의 0 없이 적는다 [#21 AC-5, App-2-Home]",
        arguments: [(0.5, "0.5"), (1.0, "1"), (2.0, "2"), (0.25, "0.25"), (1.5, "1.5")]
    )
    func amount(value: Double, expected: String) {
        #expect(DoseAmount.text(value) == expected)
    }
}
