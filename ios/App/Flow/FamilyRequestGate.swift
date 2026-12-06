import Observation

/// 가족 만들기와 참여의 요청이 진행 중인지. 화면보다 오래 산다(`AppFlow`가 든다).
/// 요청 중에 밀어서 돌아가 새 화면에서 다시 눌러도 요청을 한 번만 보낸다(spec #18 AC-9).
@Observable
@MainActor
final class FamilyRequestGate {
    private(set) var isBusy = false

    /// 요청을 시작한다. 이미 진행 중이면 false다.
    func begin() -> Bool {
        guard !isBusy else { return false }
        isBusy = true
        return true
    }

    func end() {
        isBusy = false
    }
}
