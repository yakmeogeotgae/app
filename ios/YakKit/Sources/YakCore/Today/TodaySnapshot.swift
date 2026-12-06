import Foundation

/// 오늘 화면을 그릴 서버 값 한 벌(#21). 화면의 글자와 판정은 앱이 이 값과 지금 시각으로 만든다.
public struct TodaySnapshot: Sendable, Equatable {
    /// 가족 시간대의 오늘
    public let day: LocalDate
    /// 오늘 예정된 복용, 예정 시각 순서
    public let doses: [Dose]
    /// 내일 예정된 복용, 예정 시각 순서. 내일 새벽 구역과 내일 첫 약에 쓴다
    public let tomorrowDoses: [Dose]
    /// 별로 보낸 반려동물도 있다
    public let pets: [Pet]
    public let medications: [Medication]
    /// 가족 구성원. 없는 회원의 기록은 탈퇴한 회원이다(MEM-15)
    public let members: [Member]
    /// 로그인한 회원
    public let meId: String

    public init(
        day: LocalDate,
        doses: [Dose],
        tomorrowDoses: [Dose],
        pets: [Pet],
        medications: [Medication],
        members: [Member],
        meId: String
    ) {
        self.day = day
        self.doses = doses
        self.tomorrowDoses = tomorrowDoses
        self.pets = pets
        self.medications = medications
        self.members = members
        self.meId = meId
    }

    /// 한 복용을 서버의 새 값으로 바꾼 스냅숏
    public func replacing(_ dose: Dose) -> TodaySnapshot {
        TodaySnapshot(
            day: day,
            doses: doses.map { $0.id == dose.id ? dose : $0 },
            tomorrowDoses: tomorrowDoses.map { $0.id == dose.id ? dose : $0 },
            pets: pets,
            medications: medications,
            members: members,
            meId: meId
        )
    }
}
