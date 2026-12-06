import Foundation

/// 서버와 주고받는 JSON의 설정. 시각은 오프셋 없는 `yyyy-MM-dd'T'HH:mm:ss`이고 서울 시각이다(백엔드 spec 10 AC-14·15).
public enum YakJSON {
    public static func makeDecoder() -> JSONDecoder {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .custom { decoder in
            let container = try decoder.singleValueContainer()
            let text = try container.decode(String.self)
            guard let date = parseDateTime(text) else {
                throw DecodingError.dataCorruptedError(in: container, debugDescription: "서버 시각 형식이 아니다")
            }
            return date
        }
        return decoder
    }

    public static func makeEncoder() -> JSONEncoder {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.sortedKeys, .withoutEscapingSlashes]
        encoder.dateEncodingStrategy = .custom { date, encoder in
            var container = encoder.singleValueContainer()
            try container.encode(formatDateTime(date))
        }
        return encoder
    }

    /// `yyyy-MM-dd'T'HH:mm:ss` → 서울 시각. 오프셋이 있거나 형식이 다르면 nil이다.
    static func parseDateTime(_ text: String) -> Date? {
        let halves = text.split(separator: "T", omittingEmptySubsequences: false)
        guard halves.count == 2, let day = LocalDate(string: String(halves[0])) else { return nil }
        let clock = halves[1].split(separator: ":", omittingEmptySubsequences: false)
        guard clock.count == 3, clock.allSatisfy({ $0.count == 2 }),
              let time = LocalTime(string: "\(clock[0]):\(clock[1])"),
              let second = Int(clock[2]), (0 ..< 60).contains(second)
        else { return nil }
        return day.at(time).addingTimeInterval(TimeInterval(second))
    }

    /// 서울 시각 → `yyyy-MM-dd'T'HH:mm:ss`. 초 아래 자리는 버린다.
    static func formatDateTime(_ date: Date) -> String {
        let parts = FamilyCalendar.calendar.dateComponents([.year, .month, .day, .hour, .minute, .second], from: date)
        return String(
            format: "%04d-%02d-%02dT%02d:%02d:%02d",
            parts.year ?? 0, parts.month ?? 0, parts.day ?? 0,
            parts.hour ?? 0, parts.minute ?? 0, parts.second ?? 0
        )
    }
}
