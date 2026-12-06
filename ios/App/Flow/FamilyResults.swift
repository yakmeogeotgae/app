import YakCore

/// 가족 흐름의 요청 결과를 받는 콜백 묶음. 만들 때의 세션에서만 실행한다.
/// 로그아웃하거나 탈퇴한 뒤에 늦게 온 결과는 화면을 열지 않는다(spec #34 AC-15).
@MainActor
struct FamilyResults {
    let enter: @MainActor (Family) -> Void
    let created: @MainActor (Family) -> Void
    let joined: @MainActor (Family) -> Void
    let rejected: @MainActor (JoinRejection) -> Void
    let found: @MainActor (InviteCheck, String) -> Void
    /// 가족을 불러왔다. 없으면 가족 시작이다. `opensSwitch`면 가족 고르기를 연다
    let loaded: @MainActor (Family?) -> Void
}

extension AppFlow {
    func familyResults(opensSwitchOnLoad: Bool = false) -> FamilyResults {
        FamilyResults(
            enter: scoped { [weak self] in self?.enterFamily($0) },
            created: scoped { [weak self] in self?.familyCreated($0) },
            joined: scoped { [weak self] in self?.joined($0) },
            rejected: scoped { [weak self] in self?.rejectJoin($0) },
            found: scoped { [weak self] in self?.showJoinConfirm($0, code: $1) },
            loaded: scoped { [weak self] (family: Family?) in
                guard let self else { return }
                if let family {
                    enterFamily(family)
                    showsFamilySwitch = opensSwitchOnLoad
                } else {
                    go(to: .familyStart)
                }
            }
        )
    }
}
