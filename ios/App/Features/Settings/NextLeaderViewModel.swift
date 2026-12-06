import Observation
import YakCore

/// G5-NextLeader. 가족장이 탈퇴하기 전에 한 가족의 다음 가족장을 고른다(FAM-22).
@Observable
@MainActor
final class NextLeaderViewModel {
    /// 고른 구성원. 처음에는 첫 구성원이다(G5 시안, spec #34 "AI가 정한 것")
    var selectedId: String?
    let familyName: String
    let candidates: [Member]

    @ObservationIgnored private let draft: WithdrawDraft
    @ObservationIgnored private let onContinue: @MainActor (WithdrawDraft) -> Void

    init(draft: WithdrawDraft, onContinue: @escaping @MainActor (WithdrawDraft) -> Void) {
        self.draft = draft
        self.onContinue = onContinue
        let choice = draft.pendingChoice
        familyName = choice?.family.name ?? ""
        candidates = choice?.candidates ?? []
        selectedId = candidates.first?.id
    }

    /// `콩이네의 가족장이 없으면 초대와 관리를 할 수 없어요.`(G5)
    var message: String {
        String(localized: "next_leader_message \(familyName)")
    }

    /// `누나에게 맡기고 계속하기`(G5)
    var buttonTitle: String {
        let nickname = candidates.first { $0.id == selectedId }?.nickname ?? ""
        return String(localized: "next_leader_continue \(nickname)")
    }

    var canContinue: Bool {
        selectedId != nil
    }

    func continueTapped() {
        guard let selectedId else { return }
        onContinue(draft.choosing(selectedId))
    }
}
