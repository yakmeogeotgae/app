import YakCore

/// 탈퇴 흐름의 값: 다음 가족장을 골라야 하는 가족들과 지금까지 고른 다음 가족장(FAM-22).
/// 경로 값에 담아 G5 화면마다 넘긴다. 뒤로 가면 앞 화면의 값이 그대로다(spec #34 AC-21).
struct WithdrawDraft: Hashable {
    let plan: WithdrawalPlan
    private(set) var nextLeaders: [NextLeader] = []

    /// 아직 고르지 않은 첫 가족. nil이면 탈퇴 확인(G6)으로 간다
    var pendingChoice: LeaderChoice? {
        plan.choices.indices.contains(nextLeaders.count) ? plan.choices[nextLeaders.count] : nil
    }

    /// 지금 가족의 다음 가족장으로 그 회원을 고른다.
    func choosing(_ memberId: String) -> WithdrawDraft {
        guard let family = pendingChoice?.family else { return self }
        var draft = self
        draft.nextLeaders.append(NextLeader(familyId: family.id, memberId: memberId))
        return draft
    }
}
