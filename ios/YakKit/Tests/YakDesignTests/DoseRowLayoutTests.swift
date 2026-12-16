import Testing
@testable import YakDesign

/// 복용 줄 오른쪽 영역과 접근성 문장 [#12 AC-5, AC-6, AC-8]
@Suite("복용 줄")
struct DoseRowLayoutTests {
    private func item(_ state: DoseRowState) -> DoseRowItem {
        DoseRowItem(
            id: "d1",
            petIcon: .dog1,
            petName: "콩이",
            medicineName: "심장약 0.5정",
            timeText: "오후 8:00",
            state: state
        )
    }

    @Test("기록 가능 시각 전이면 버튼 대신 언제부터 기록할 수 있는지 두 줄로 보인다")
    func waitShowsNote() {
        let layout = DoseRowLayout(item: item(.wait(availableFromText: "오후 9:00")))
        #expect(layout.trailing == .waitNote(first: "오후 9:00부터", second: "기록할 수 있어요"))
        #expect(layout.showsMissedPrefix == false)
    }

    @Test("기록 가능이면 먹였어요만 있고 잔소리는 없다")
    func readyShowsGiveOnly() {
        let layout = DoseRowLayout(item: item(.ready))
        #expect(layout.trailing == .actions(showsNudge: false, giveKind: .primary))
    }

    @Test("예정 시각이 지났으면 잔소리와 주색 먹였어요가 있다")
    func dueShowsNudgeAndGive() {
        let layout = DoseRowLayout(item: item(.due))
        #expect(layout.trailing == .actions(showsNudge: true, giveKind: .primary))
    }

    @Test("놓침이면 잔소리와 옅은 주색 먹였어요가 있고 보조 줄 앞에 놓침이 붙는다")
    func missShowsTintGiveAndPrefix() {
        let layout = DoseRowLayout(item: item(.miss))
        #expect(layout.trailing == .actions(showsNudge: true, giveKind: .tint))
        #expect(layout.showsMissedPrefix)
    }

    @Test("먹였으면 먹임 배지와 기록한 회원, 시각이 보이고 버튼이 없다")
    func doneShowsBadgeAndMember() {
        let layout = DoseRowLayout(item: item(.done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09")))
        #expect(layout.trailing == .badge(
            kind: .done,
            text: "먹임",
            icon: .check,
            detail: .member(icon: .sun, name: "누나", timeText: "오후 8:09")
        ))
    }

    @Test("건너뛰었으면 건너뜀 배지와 사유가 보인다")
    func skipShowsBadgeAndReason() {
        let layout = DoseRowLayout(item: item(.skip(
            memberIcon: .sun,
            memberName: "누나",
            timeText: "오후 8:09",
            reason: "병원에서 쉬래요"
        )))
        #expect(layout.trailing == .badge(
            kind: .skip,
            text: "건너뜀",
            icon: .skip,
            detail: .member(icon: .sun, name: "누나", timeText: "오후 8:09")
        ))
        #expect(layout.detailText == "누나 · 오후 8:09")
        #expect(layout.reasonText == "병원에서 쉬래요")
    }

    @Test("자정이 지나 닫혔으면 놓침 배지만 있고 버튼이 없다")
    func closedShowsMissBadgeOnly() {
        let layout = DoseRowLayout(item: item(.closed))
        #expect(layout.trailing == .badge(kind: .miss, text: "놓침", icon: nil, detail: nil))
        #expect(layout.showsMissedPrefix == false)
    }

    @Test("버튼이 있는 상태는 ready, due, miss뿐이다", arguments: [
        (DoseRowState.wait(availableFromText: "오후 9:00"), false),
        (.ready, true),
        (.due, true),
        (.miss, true),
        (.done(memberIcon: nil, memberName: "탈퇴한 회원", timeText: "오후 8:09"), false),
        (.skip(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09", reason: nil), false),
        (.closed, false),
    ])
    func onlyActionableStatesHaveGive(state: DoseRowState, hasGive: Bool) {
        let layout = DoseRowLayout(item: item(state))
        #expect(layout.hasActions == hasGive)
    }

    @Test("접근성 문장은 약, 반려동물, 예정 시각, 상태를 차례로 읽는다", arguments: [
        (DoseRowState.wait(availableFromText: "오후 9:00"), "심장약 0.5정, 콩이, 오후 8:00, 오후 9:00부터 기록할 수 있어요"),
        (.ready, "심장약 0.5정, 콩이, 오후 8:00"),
        (.miss, "심장약 0.5정, 콩이, 오후 8:00, 놓침"),
        (.done(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09"), "심장약 0.5정, 콩이, 오후 8:00, 먹임, 누나, 오후 8:09"),
        (
            .skip(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09", reason: "약이 떨어졌어요"),
            "심장약 0.5정, 콩이, 오후 8:00, 건너뜀, 누나, 오후 8:09, 약이 떨어졌어요"
        ),
        (
            .skip(memberIcon: .sun, memberName: "누나", timeText: "오후 8:09", reason: nil),
            "심장약 0.5정, 콩이, 오후 8:00, 건너뜀, 누나, 오후 8:09"
        ),
        (.closed, "심장약 0.5정, 콩이, 오후 8:00, 놓침"),
    ])
    func accessibilityText(state: DoseRowState, expected: String) {
        #expect(DoseRowLayout(item: item(state)).accessibilityText == expected)
    }

    @Test("기록 탭의 놓침 전 줄은 오른쪽이 비어 있고 버튼이 없다 [#31 AC-12]")
    func upcomingHasNoTrailing() {
        let layout = DoseRowLayout(item: item(.upcoming))
        #expect(layout.trailing == .empty)
        #expect(!layout.hasActions)
    }
}
