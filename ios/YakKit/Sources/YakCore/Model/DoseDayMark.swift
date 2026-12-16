/// 달력 날짜의 표시(DOSE-10). 표시가 없는 날은 값이 없다.
public enum DoseMark: String, Sendable, Codable {
    /// 놓친 복용이 하나라도 있다
    case missed = "MISSED"
    /// 모두 먹였거나 건너뛰었다
    case completed = "COMPLETED"
}

public struct DoseDayMark: Sendable, Codable, Equatable {
    public let date: LocalDate
    public let mark: DoseMark

    public init(date: LocalDate, mark: DoseMark) {
        self.date = date
        self.mark = mark
    }
}
