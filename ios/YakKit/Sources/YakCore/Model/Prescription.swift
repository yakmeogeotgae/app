import Foundation

/// 처방의 하루 중 복용 시각과 그 시각의 양(RX-11, RX-15).
public struct DoseTime: Sendable, Codable, Equatable, Hashable {
    public let time: LocalTime
    public let amount: Double

    public init(time: LocalTime, amount: Double) {
        self.time = time
        self.amount = amount
    }
}

/// 반려동물에게 건 약. 종료한 처방은 `endedAt`이 있다.
public struct Prescription: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    public let petId: String
    public let medicationId: String
    public let `repeat`: RepeatRule
    public let times: [DoseTime]
    public let startDate: LocalDate
    public let endDate: LocalDate?
    public let endedAt: Date?
    /// 서버는 끝낸 시각을 주지 않아 시각과 따로 둔다(#44)
    private let ended: Bool?

    public var isEnded: Bool {
        ended ?? (endedAt != nil)
    }

    /// 취소하지 않은 먹임이나 건너뛰기 기록이 있는지(RX-20). 서버가 주지 않으면 nil이다.
    public let hasRecords: Bool?
    /// 며칠마다를 세는 기준일(RX-14). 없으면 시작일이다.
    public let intervalStartDate: LocalDate?

    public init(
        id: String,
        petId: String,
        medicationId: String,
        repeat: RepeatRule,
        times: [DoseTime],
        startDate: LocalDate,
        endDate: LocalDate?,
        endedAt: Date?,
        hasRecords: Bool? = nil,
        intervalStartDate: LocalDate? = nil,
        isEnded: Bool? = nil
    ) {
        self.id = id
        self.petId = petId
        self.medicationId = medicationId
        self.repeat = `repeat`
        self.times = times
        self.startDate = startDate
        self.endDate = endDate
        self.endedAt = endedAt
        ended = isEnded
        self.hasRecords = hasRecords
        self.intervalStartDate = intervalStartDate
    }

    /// 며칠마다를 세는 기준일
    public var anchorDate: LocalDate {
        intervalStartDate ?? startDate
    }

    /// 종료하지 않았고, 끝나는 날이 없거나 오늘(가족 시간대)이나 그 뒤다(RX-6, RX-13).
    public func isOngoing(on today: LocalDate) -> Bool {
        !isEnded && (endDate.map { $0 >= today } ?? true)
    }
}
