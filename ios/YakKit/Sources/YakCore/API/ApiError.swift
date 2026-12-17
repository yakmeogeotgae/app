import Foundation

/// 409 응답의 종류(04 9절).
public enum ApiConflict: Sendable, Equatable {
    /// 이미 기록됨. 먼저 기록한 사람, 시각, 먹임인지 건너뜀인지를 담는다(DOSE-3, DOSE-4)
    case alreadyRecorded(DoseRecord)
    /// 그사이 바뀜. 화면은 새로 불러온다
    case stale
}

/// 잔소리를 아직 받을 수 없는 사람과 남은 초(NOTI-16).
public struct NudgeWait: Sendable, Codable, Equatable, Hashable {
    public let memberId: String
    public let remainingSeconds: Int

    public init(memberId: String, remainingSeconds: Int) {
        self.memberId = memberId
        self.remainingSeconds = remainingSeconds
    }
}

/// ApiClient가 던지는 오류. Repository가 화면용 `AppError`로 바꾼다(architecture.md).
public enum ApiError: Error, Sendable, Equatable {
    /// 400 입력이 규칙 밖
    case badRequest
    /// 401 로그인 만료
    case unauthorized
    /// 403 권한 없음 (가족장 아님, 다른 사람의 기록)
    case forbidden
    /// 404 없음
    case notFound
    /// 409
    case conflict(ApiConflict)
    /// 409 그 소셜 계정으로 이미 가입함(백엔드 spec 15 `MEMBER_ALREADY_SIGNED_UP`)
    case alreadySignedUp
    /// 403 그 가족에서 차단됨(백엔드 spec 62 `FAMILY_BANNED`, FAM-14)
    case familyBanned
    /// 429 초대 코드를 여러 번 틀려 `until`까지 막힘(백엔드 spec 63 `FAMILY_INVITE_ATTEMPT_LIMITED`, FAM-21)
    case inviteLimited(until: Date)
    /// 409 같은 가족에 같은 이름의 반려동물이 있음(백엔드 spec 107 `PET_NAME_DUPLICATED`, PET-8)
    case petNameDuplicated
    /// 409 먹임이나 건너뛰기 기록이 있는 반려동물은 삭제하지 못함(PET-9)
    case petHasRecords
    /// 409 같은 가족에 같은 이름의 약이 있음(RX-16)
    case medicationNameDuplicated
    /// 409 그 반려동물에게 같은 약의 진행 중인 처방이 있음(RX-17, 백엔드 spec 123)
    case prescriptionAlreadyActive
    /// 409 다음 가족장을 골라야 탈퇴할 수 있음(백엔드 spec 65 `FAMILY_NEXT_LEADER_REQUIRED`, FAM-22)
    case nextLeaderRequired
    /// 429 고른 사람 중 한 명이라도 잔소리 대기 중(NOTI-16)
    case nudgeCooldown([NudgeWait])
    /// 5xx
    case server
}

extension NudgeWait: CustomStringConvertible, CustomDebugStringConvertible, CustomReflectable {
    public var description: String {
        "NudgeWait(remainingSeconds: \(remainingSeconds))"
    }

    public var debugDescription: String {
        description
    }

    public var customMirror: Mirror {
        Mirror(self, children: [:])
    }
}

/// 투약 기록, 건너뛴 사유, 회원 ID를 로그에 남기지 않는다(architecture.md 보안의 기본). Android `toString`과 같다.
extension ApiConflict: CustomStringConvertible, CustomDebugStringConvertible, CustomReflectable {
    public var description: String {
        switch self {
        case .alreadyRecorded: "alreadyRecorded"
        case .stale: "stale"
        }
    }

    public var debugDescription: String {
        description
    }

    /// `dump`와 `Mirror`도 연관 값을 펼치지 않는다.
    public var customMirror: Mirror {
        Mirror(self, children: [:])
    }
}

extension ApiError: CustomStringConvertible, CustomDebugStringConvertible, CustomReflectable {
    public var description: String {
        switch self {
        case .badRequest: "ApiError.badRequest"
        case .unauthorized: "ApiError.unauthorized"
        case .forbidden: "ApiError.forbidden"
        case .notFound: "ApiError.notFound"
        case let .conflict(conflict): "ApiError.conflict(\(conflict))"
        case .alreadySignedUp: "ApiError.alreadySignedUp"
        case .familyBanned: "ApiError.familyBanned"
        case .inviteLimited: "ApiError.inviteLimited"
        case .petNameDuplicated: "ApiError.petNameDuplicated"
        case .petHasRecords: "ApiError.petHasRecords"
        case .medicationNameDuplicated: "ApiError.medicationNameDuplicated"
        case .prescriptionAlreadyActive: "ApiError.prescriptionAlreadyActive"
        case .nextLeaderRequired: "ApiError.nextLeaderRequired"
        case let .nudgeCooldown(waits): "ApiError.nudgeCooldown(\(waits.count))"
        case .server: "ApiError.server"
        }
    }

    public var debugDescription: String {
        description
    }

    /// `dump`와 `Mirror`도 연관 값을 펼치지 않는다.
    public var customMirror: Mirror {
        Mirror(self, children: [:])
    }
}
