import Foundation

/// 푸시의 데이터(백엔드 spec 194~196). 값은 모두 문자열이고, 화면을 열기 전에 서버 값으로 다시 확인한다(ADR-0010).
public struct PushPayload: Sendable, Equatable {
    public enum Kind: String, Sendable {
        case doseDue = "DOSE_DUE"
        case doseMissed = "DOSE_MISSED"
        case doseGiven = "DOSE_GIVEN"
        case nudge = "NUDGE"
        /// 모르는 종류. 그 가족의 오늘 화면을 연다
        case other
    }

    public let kind: Kind
    public let familyId: String
    public let scheduledAt: Date?
    /// 복용이 하나일 때만 있다
    public let doseId: String?

    public init(kind: Kind, familyId: String, scheduledAt: Date? = nil, doseId: String? = nil) {
        self.kind = kind
        self.familyId = familyId
        self.scheduledAt = scheduledAt
        self.doseId = doseId
    }

    /// `familyId`가 없으면 열 화면이 없어 nil이다
    public init?(data: [String: String]) {
        guard let familyId = data["familyId"], !familyId.isEmpty else { return nil }
        self.init(
            kind: data["type"].flatMap(Kind.init(rawValue:)) ?? .other,
            familyId: familyId,
            scheduledAt: data["scheduledAt"].flatMap(YakJSON.parseDateTime),
            doseId: data["doseId"]
        )
    }
}
