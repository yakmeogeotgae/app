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
    /// 429 받는 사람이 모두 잔소리 대기 중
    case nudgeCooldown([NudgeWait])
    /// 5xx
    case server
}
