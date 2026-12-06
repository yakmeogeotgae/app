import Foundation
import YakCore

/// 가족 시작 화면(B1)과 가족 바꾸기 시트(B7)에서 여는 흐름의 화면(04 6절).
/// 반려동물 등록은 가족을 만든 뒤라 뒤로 갈 수 없어 경로에 두지 않는다(`AppFlow.petSetupFamily`).
enum FamilyRoute: Hashable {
    case familyName
    case joinCode
    case joinConfirm(InviteCheck, code: String)
    /// 가족 시작(B1)의 톱니바퀴로 연 설정(#34, FAM-19)
    case settings(SettingsRoute)
}

/// 가족 흐름의 첫 화면.
enum FamilyEntry: String, Identifiable {
    case create
    case join

    var id: String {
        rawValue
    }

    var route: FamilyRoute {
        switch self {
        case .create: .familyName
        case .join: .joinCode
        }
    }
}

/// 초대 코드 화면이 보여 줄 거절(FAM-14, FAM-21). 참여 확인 화면에서 거절되면 초대 코드 화면으로 돌아와 보여 준다.
enum JoinRejection: Equatable {
    case invalidCode
    case banned
    case limited(until: Date)
}

extension FamilyRoute: CustomStringConvertible {
    /// 초대 코드와 가족 이름을 로그에 남기지 않는다(architecture.md 보안의 기본).
    var description: String {
        switch self {
        case .familyName: "familyName"
        case .joinCode: "joinCode"
        case .joinConfirm: "joinConfirm(<redacted>)"
        case let .settings(route): "settings(\(route))"
        }
    }
}
