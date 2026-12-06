import Observation
import YakCore

/// G6-Withdraw. 확인을 체크하고 탈퇴한다(MEM-14, MEM-15, FAM-22).
@Observable
@MainActor
final class WithdrawViewModel {
    /// `위 내용을 확인했어요`
    var confirmed = false
    private(set) var isWithdrawing = false
    private(set) var toast: FamilyToast?

    @ObservationIgnored private let draft: WithdrawDraft
    @ObservationIgnored private let account: AccountRepository
    /// 탈퇴했다. 값은 `탈퇴했어요` 토스트를 보일지다(이미 탈퇴한 회원이면 false, AC-26)
    @ObservationIgnored private let onWithdrawn: @MainActor (Bool) -> Void
    /// 그사이 구성원이 바뀌었다(409). 새 계획으로 G5부터 다시 연다(AC-26)
    @ObservationIgnored private let onRestart: @MainActor (WithdrawalPlan) -> Void
    @ObservationIgnored private(set) var actionTask: Task<Void, Never>?

    init(
        draft: WithdrawDraft,
        account: AccountRepository,
        onWithdrawn: @escaping @MainActor (Bool) -> Void,
        onRestart: @escaping @MainActor (WithdrawalPlan) -> Void
    ) {
        self.draft = draft
        self.account = account
        self.onWithdrawn = onWithdrawn
        self.onRestart = onRestart
    }

    /// 체크했을 때만 켠다(AC-23).
    var canWithdraw: Bool {
        confirmed && !isWithdrawing
    }

    func withdraw() {
        guard canWithdraw else { return }
        isWithdrawing = true
        actionTask = Task { [weak self] in
            await self?.performWithdraw()
        }
    }

    /// 관리 실패 토스트의 `다시 시도`. 같은 요청을 다시 보낸다(AC-26).
    func retryLastAction() {
        withdraw()
    }

    func consumeToast() -> FamilyToast? {
        defer { toast = nil }
        return toast
    }

    private func performWithdraw() async {
        defer { isWithdrawing = false }
        do {
            let outcome = try await account.withdraw(nextLeaders: draft.nextLeaders) { [onWithdrawn] outcome in
                onWithdrawn(outcome == .withdrawn)
            }
            if outcome == .needsNextLeader {
                try await onRestart(account.withdrawalPlan())
            }
        } catch {
            toast = FamilyToast(message: String(localized: "error_offline_toast"), retry: true)
        }
    }
}
