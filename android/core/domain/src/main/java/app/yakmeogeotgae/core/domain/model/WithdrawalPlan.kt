package app.yakmeogeotgae.core.domain.model

/**
 * 탈퇴하기 전에 다음 가족장을 골라야 하는 가족들(FAM-22).
 * 가족장이고 다른 구성원이 있는 가족만 담는다. 혼자인 가족은 탈퇴할 때 함께 삭제된다. iOS `WithdrawalPlan`과 같다.
 */
data class WithdrawalPlan(
    val choices: List<LeaderChoice>,
) {
    override fun toString(): String = "WithdrawalPlan(${choices.size})"

    companion object {
        /** 가족 목록의 순서를 따른다(spec #34 AC-16). */
        fun of(
            me: Member,
            families: List<Family>,
        ): WithdrawalPlan =
            WithdrawalPlan(
                families
                    .filter { family -> family.leaderId == me.id && family.members.any { it.id != me.id } }
                    .map { family -> LeaderChoice(family, family.members.filter { it.id != me.id }) },
            )
    }
}

/** 한 가족과 다음 가족장 후보(나를 뺀 구성원, 서버 순서). */
data class LeaderChoice(
    val family: Family,
    val candidates: List<Member>,
) {
    /** 가족 이름과 닉네임을 로그에 남기지 않는다. */
    override fun toString(): String = "LeaderChoice(<redacted>)"
}

/**
 * 탈퇴 흐름의 값: 다음 가족장을 골라야 하는 가족들과 지금까지 고른 다음 가족장(FAM-22).
 * 뒤로 가면 앞 화면의 값이 그대로다(spec #34 AC-21). iOS `WithdrawDraft`와 같다.
 */
data class WithdrawDraft(
    val plan: WithdrawalPlan,
    val nextLeaders: List<NextLeader> = emptyList(),
) {
    /** 아직 고르지 않은 첫 가족. null이면 탈퇴 확인(G6)으로 간다 */
    val pendingChoice: LeaderChoice? get() = plan.choices.getOrNull(nextLeaders.size)

    /** 지금 가족의 다음 가족장으로 그 회원을 고른다. */
    fun choosing(memberId: String): WithdrawDraft {
        val family = pendingChoice?.family ?: return this
        return copy(nextLeaders = nextLeaders + NextLeader(family.id, memberId))
    }

    override fun toString(): String = "WithdrawDraft(${nextLeaders.size}/${plan.choices.size})"
}
