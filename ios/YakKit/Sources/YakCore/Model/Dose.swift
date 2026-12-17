import Foundation

/// 기록의 종류.
public enum DoseRecordKind: String, Sendable, Codable {
    case given = "GIVEN"
    case skipped = "SKIPPED"
}

/// 사람이 복용에 남긴 먹임이나 건너뛰기. 취소한 기록도 `canceledAt`과 함께 남는다(DOSE-7).
public struct DoseRecord: Sendable, Codable, Equatable, Hashable {
    public let kind: DoseRecordKind
    public let memberId: String
    public let recordedAt: Date
    public let givenAt: Date?
    public let skipReason: String?
    public let canceledAt: Date?

    public init(
        kind: DoseRecordKind,
        memberId: String,
        recordedAt: Date,
        givenAt: Date?,
        skipReason: String?,
        canceledAt: Date?
    ) {
        self.kind = kind
        self.memberId = memberId
        self.recordedAt = recordedAt
        self.givenAt = givenAt
        self.skipReason = skipReason
        self.canceledAt = canceledAt
    }
}

/// 처방에 따라 예정 시각에 먹이는 한 번. 반려동물마다 따로다(DOSE-9).
public struct Dose: Sendable, Codable, Equatable, Hashable, Identifiable {
    public let id: String
    public let prescriptionId: String
    public let petId: String
    public let medicationId: String
    public let scheduledAt: Date
    /// 이 복용의 양. 처방의 양을 바꿔도 지난 복용은 그대로다(RX-14).
    public let amount: Double
    public let status: DoseStatus
    /// 지금 기록의 회원. 기록이 없으면 nil이다.
    public let recordedBy: String?
    public let recordedAt: Date?
    public let givenAt: Date?
    public let skipReason: String?
    /// 취소한 것을 포함한 기록, 오래된 것부터.
    public let history: [DoseRecord]

    public init(
        id: String,
        prescriptionId: String,
        petId: String,
        medicationId: String,
        scheduledAt: Date,
        amount: Double,
        status: DoseStatus,
        recordedBy: String?,
        recordedAt: Date?,
        givenAt: Date?,
        skipReason: String?,
        history: [DoseRecord]
    ) {
        self.id = id
        self.prescriptionId = prescriptionId
        self.petId = petId
        self.medicationId = medicationId
        self.scheduledAt = scheduledAt
        self.amount = amount
        self.status = status
        self.recordedBy = recordedBy
        self.recordedAt = recordedAt
        self.givenAt = givenAt
        self.skipReason = skipReason
        self.history = history
    }

    /// 취소하지 않은 기록. 많아야 하나다(DOSE-3, R-MED-11).
    public var activeRecord: DoseRecord? {
        history.last { $0.canceledAt == nil }
    }
}

/// 회원 ID와 건너뛴 사유를 로그에 남기지 않는다(architecture.md 보안의 기본). Android `toString`과 같다.
extension DoseRecord: CustomStringConvertible, CustomDebugStringConvertible, CustomReflectable {
    public var description: String {
        "DoseRecord(\(kind))"
    }

    public var debugDescription: String {
        description
    }

    public var customMirror: Mirror {
        Mirror(self, children: [:])
    }
}

extension Dose: CustomStringConvertible, CustomDebugStringConvertible, CustomReflectable {
    public var description: String {
        "Dose(\(status))"
    }

    public var debugDescription: String {
        description
    }

    public var customMirror: Mirror {
        Mirror(self, children: [:])
    }
}
