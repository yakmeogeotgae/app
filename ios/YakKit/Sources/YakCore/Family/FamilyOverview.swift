import Foundation

/// 가족 탭의 반려동물 한 줄(App-5-Family).
public struct PetOverview: Sendable, Equatable, Identifiable {
    public let pet: Pet
    /// 끝나지 않은 처방 수(spec #33 "AI가 정한 것")
    public let medicationCount: Int

    public var id: String {
        pet.id
    }

    public init(pet: Pet, medicationCount: Int) {
        self.pet = pet
        self.medicationCount = medicationCount
    }
}

/// 가족 탭 한 장(App-5-Family). 초대 코드와 내보낸 사람은 가족장만 받는다(FAM-9, FAM-20).
public struct FamilyOverview: Sendable, Equatable {
    public let meId: String
    public let isLeader: Bool
    public let leaderNickname: String?
    /// 가족장이 첫 줄이고 나머지는 서버 순서다
    public let members: [FamilyMember]
    /// 쓸 수 있는 코드. 가족장이 아니면 nil이다
    public let invite: Invite?
    /// 내보낸 사람 수. 가족장이 아니면 0이다
    public let bannedCount: Int
    /// 별로 보내지 않은 반려동물(PET-10)
    public let pets: [PetOverview]
    public let starredCount: Int

    public init(
        meId: String,
        members: [FamilyMember],
        invite: Invite?,
        bannedCount: Int,
        pets: [PetOverview],
        starredCount: Int
    ) {
        self.meId = meId
        let leaders = members.filter(\.leader)
        self.members = leaders + members.filter { !$0.leader }
        isLeader = leaders.contains { $0.id == meId }
        leaderNickname = leaders.first?.nickname
        self.invite = invite
        self.bannedCount = bannedCount
        self.pets = pets
        self.starredCount = starredCount
    }

    /// 그 반려동물의 처방 중 `endedAt`이 없고, 끝나는 날이 없거나 오늘(가족 시간대)이나 그 뒤인 것의 수.
    public static func medicationCount(of petId: String, in prescriptions: [Prescription], today: LocalDate) -> Int {
        prescriptions.count { rx in
            rx.petId == petId && rx.endedAt == nil && (rx.endDate.map { $0 >= today } ?? true)
        }
    }
}
