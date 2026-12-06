import Foundation
import Testing
@testable import YakCore

struct YakJSONTests {
    private struct Box<Value: Codable & Equatable>: Codable, Equatable {
        let value: Value
    }

    private func decode<Value: Codable & Equatable>(_ type: Value.Type, _ json: String) throws -> Value {
        try YakJSON.makeDecoder().decode(Box<Value>.self, from: Data(json.utf8)).value
    }

    private func encode(_ value: some Codable & Equatable) throws -> String {
        let data = try YakJSON.makeEncoder().encode(Box(value: value))
        return String(decoding: data, as: UTF8.self)
    }

    @Test("오프셋 없는 서버 시각을 서울 시각으로 읽는다 [#15 AC-25]")
    func decodesServerDateTimeAsSeoul() throws {
        let date = try decode(Date.self, #"{"value":"2026-12-04T20:00:00"}"#)

        // 2026-12-04 20:00 서울 = 2026-12-04 11:00 UTC
        #expect(date == Date(timeIntervalSince1970: 1_796_382_000))
    }

    @Test("시각을 오프셋 없는 서울 시각 문자열로 쓰고 초 아래 자리는 버린다 [#15 AC-25]")
    func encodesServerDateTime() throws {
        let date = Date(timeIntervalSince1970: 1_796_382_000.75)

        #expect(try encode(date) == #"{"value":"2026-12-04T20:00:00"}"#)
    }

    @Test("오프셋이 있거나 형식이 다른 시각은 읽지 않는다 [#15 AC-25]", arguments: [
        "2026-12-04T20:00:00+09:00",
        "2026-12-04T20:00:00Z",
        "2026-12-04 20:00:00",
        "2026-12-04T20:00",
        "2026-13-04T20:00:00",
    ])
    func rejectsOtherDateTimeFormats(text: String) {
        #expect(throws: DecodingError.self) {
            try decode(Date.self, #"{"value":"\#(text)"}"#)
        }
    }

    @Test("날짜는 yyyy-MM-dd로 읽고 쓴다 [#15 AC-25]")
    func codesLocalDate() throws {
        let date = try decode(LocalDate.self, #"{"value":"2026-12-04"}"#)

        #expect(date == LocalDate(year: 2026, month: 12, day: 4))
        #expect(try encode(date) == #"{"value":"2026-12-04"}"#)
    }

    @Test("하루 중 시각은 HH:mm으로 읽고 쓴다 [#15 AC-25]")
    func codesLocalTime() throws {
        let time = try decode(LocalTime.self, #"{"value":"08:05"}"#)

        #expect(time == LocalTime(hour: 8, minute: 5))
        #expect(try encode(time) == #"{"value":"08:05"}"#)
    }

    @Test("범위 밖의 날짜와 시각은 읽지 않는다 [#15 AC-25]")
    func rejectsInvalidLocalValues() {
        #expect(throws: DecodingError.self) { try decode(LocalDate.self, #"{"value":"2026-02-30"}"#) }
        #expect(throws: DecodingError.self) { try decode(LocalTime.self, #"{"value":"24:00"}"#) }
        #expect(throws: DecodingError.self) { try decode(LocalTime.self, #"{"value":"8:00"}"#) }
    }

    @Test("서울 날짜의 0시와 그 날짜의 시각을 구한다")
    func localDateToDate() {
        let day = LocalDate(year: 2026, month: 12, day: 4)

        #expect(day.startOfDay == Date(timeIntervalSince1970: 1_796_310_000)) // 12-04 00:00 서울
        #expect(day.at(LocalTime(hour: 20, minute: 0)) == Date(timeIntervalSince1970: 1_796_382_000))
        #expect(LocalDate(Date(timeIntervalSince1970: 1_796_309_999)) == LocalDate(year: 2026, month: 12, day: 3))
        #expect(day.adding(days: 1) == LocalDate(year: 2026, month: 12, day: 5))
    }
}
