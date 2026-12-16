import Foundation

/// 화면이 다루는 오류(architecture.md 상태와 데이터 흐름). Repository가 `ApiError`와 네트워크 오류를 바꾼다.
/// 보여 줄 것은 `docs/04-native-spec.md` 9절과 `10-exceptions-and-copy.md` 7절이다.
public enum AppError: Error, Sendable, Equatable {
    case conflict(ApiConflict)
    case cooldown([NudgeWait])
    case forbidden
    case notFound
    case unauthorized
    case offline
    case server

    public init(_ error: any Error) {
        if let appError = error as? AppError {
            self = appError
        } else if let apiError = error as? ApiError {
            self = Self(apiError)
        } else if let urlError = error as? URLError, Self.offlineCodes.contains(urlError.code) {
            self = .offline
        } else {
            self = .server
        }
    }

    private init(_ error: ApiError) {
        switch error {
        case let .conflict(conflict): self = .conflict(conflict)
        // 그사이 가족의 구성원이 바뀌었다. 탈퇴는 Repository가 먼저 결과로 바꾼다.
        case .nextLeaderRequired, .petHasRecords: self = .conflict(.stale)
        case let .nudgeCooldown(waits): self = .cooldown(waits)
        case .forbidden, .familyBanned: self = .forbidden
        case .notFound: self = .notFound
        case .unauthorized: self = .unauthorized
        // 앱이 입력을 먼저 검사하므로 400과 가입 충돌은 서버의 문제로 본다.
        // 가입 충돌, 입력 제한, 같은 이름은 Repository가 먼저 결과로 바꾼다. 여기 오면 서버의 문제로 본다.
        case .badRequest, .alreadySignedUp, .inviteLimited, .petNameDuplicated, .medicationNameDuplicated,
             .prescriptionAlreadyActive, .server: self = .server
        }
    }

    private static let offlineCodes: Set<URLError.Code> = [
        .notConnectedToInternet, .networkConnectionLost, .timedOut, .cannotConnectToHost,
        .cannotFindHost, .dnsLookupFailed, .dataNotAllowed, .internationalRoamingOff,
    ]
}

/// 투약 기록과 회원 ID를 로그에 남기지 않는다(architecture.md 보안의 기본). Android `toString`과 같다.
extension AppError: CustomStringConvertible, CustomDebugStringConvertible, CustomReflectable {
    public var description: String {
        switch self {
        case let .conflict(conflict): "AppError.conflict(\(conflict))"
        case let .cooldown(waits): "AppError.cooldown(\(waits.count))"
        case .forbidden: "AppError.forbidden"
        case .notFound: "AppError.notFound"
        case .unauthorized: "AppError.unauthorized"
        case .offline: "AppError.offline"
        case .server: "AppError.server"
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
