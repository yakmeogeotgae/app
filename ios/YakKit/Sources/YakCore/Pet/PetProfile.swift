/// G3의 `먹는 약` 한 줄: 진행 중인 처방과 그 약.
public struct PetMedication: Sendable, Equatable, Identifiable {
    public let medication: Medication
    public let prescription: Prescription

    public var id: String {
        prescription.id
    }

    public init(medication: Medication, prescription: Prescription) {
        self.medication = medication
        self.prescription = prescription
    }
}

/// G3-PetProfile 한 장.
public struct PetProfile: Sendable, Equatable {
    public let pet: Pet
    public let isLeader: Bool
    public let medications: [PetMedication]
    /// 먹임이나 건너뛰기 기록이 있는 처방이 없다(PET-9). 서버가 주지 않으면(nil) 켜고 서버의 거절을 따른다
    public let canDelete: Bool
    /// 별로 보낸 반려동물의 이름. 같은 이름 오류의 문구를 가른다(PET-8)
    public let starredNames: [String]

    public init(pet: Pet, isLeader: Bool, medications: [PetMedication], canDelete: Bool, starredNames: [String]) {
        self.pet = pet
        self.isLeader = isLeader
        self.medications = medications
        self.canDelete = canDelete
        self.starredNames = starredNames
    }
}

/// G7-StarPets 한 장.
public struct StarredPets: Sendable, Equatable {
    public let pets: [Pet]
    public let isLeader: Bool

    public init(pets: [Pet], isLeader: Bool) {
        self.pets = pets
        self.isLeader = isLeader
    }
}

public enum PetUpdateOutcome: Sendable, Equatable {
    case saved(Pet)
    /// 같은 가족에 같은 이름이 있다(409)
    case duplicateName
}

public enum PetDeleteOutcome: Sendable, Equatable {
    case deleted
    /// 먹임이나 건너뛰기 기록이 있다(409, PET-9)
    case hasRecords
}
