/// 탈퇴하기 전에 다음 가족장을 골라야 하는 가족들(FAM-22).
/// 가족장이고 다른 구성원이 있는 가족만 담는다. 혼자인 가족은 탈퇴할 때 함께 삭제된다.
public struct WithdrawalPlan: Sendable, Equatable, Hashable {
    public let choices: [LeaderChoice]

    public init(choices: [LeaderChoice]) {
        self.choices = choices
    }

    /// 가족 목록의 순서를 따른다(spec #34 AC-16).
    public init(me: Member, families: [Family]) {
        choices = families
            .filter { $0.leaderId == me.id && $0.members.contains { $0.id != me.id } }
            .map { family in LeaderChoice(family: family, candidates: family.members.filter { $0.id != me.id }) }
    }
}

/// 한 가족과 다음 가족장 후보(나를 뺀 구성원, 서버 순서).
public struct LeaderChoice: Sendable, Equatable, Hashable {
    public let family: Family
    public let candidates: [Member]

    public init(family: Family, candidates: [Member]) {
        self.family = family
        self.candidates = candidates
    }
}
