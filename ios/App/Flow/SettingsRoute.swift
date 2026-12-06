import YakCore

/// 설정과 그 위에 쌓는 화면(spec #34 "AI가 정한 것"). 가족 탭에서는 `FamilyTabRoute.settings`,
/// 가족 시작에서는 `FamilyRoute.settings`로 그 스택에 쌓는다.
enum SettingsRoute: Hashable {
    /// G1-Settings
    case settings
    /// G4-MyProfile. 설정이 불러온 지금 회원으로 연다
    case myProfile(Member)
    /// G5-NextLeader. draft의 `pendingChoice` 가족을 고른다
    case nextLeader(WithdrawDraft)
    /// G6-Withdraw
    case withdraw(WithdrawDraft)
}

extension SettingsRoute: CustomStringConvertible {
    /// 닉네임과 가족 이름을 로그에 남기지 않는다(architecture.md 보안의 기본).
    var description: String {
        switch self {
        case .settings: "settings"
        case .myProfile: "myProfile(<redacted>)"
        case .nextLeader: "nextLeader(<redacted>)"
        case .withdraw: "withdraw(<redacted>)"
        }
    }
}
