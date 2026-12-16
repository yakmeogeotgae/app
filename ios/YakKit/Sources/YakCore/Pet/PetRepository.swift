/// 반려동물을 등록한 결과(PET-8).
public enum PetRegisterOutcome: Sendable, Equatable {
    case registered(Pet)
    /// 같은 가족에 같은 이름(영문 대소문자만 다른 이름 포함)이 있다(409)
    case duplicateName
}

/// 반려동물 등록, 프로필, 별로 보내기. 던지는 오류는 모두 `AppError`다.
public struct PetRepository: Sendable {
    private let api: any ApiClient

    public init(api: any ApiClient) {
        self.api = api
    }

    public func register(
        familyId: String,
        species: PetSpecies,
        name: String,
        icon: String
    ) async throws(AppError) -> PetRegisterOutcome {
        do {
            return try await .registered(api.registerPet(
                familyId: familyId,
                species: species,
                name: NicknameRules.normalize(name),
                icon: icon
            ))
        } catch ApiError.petNameDuplicated {
            return .duplicateName
        } catch {
            throw AppError(error)
        }
    }

    /// G3. 반려동물이 없으면 `notFound`다
    public func profile(familyId: String, petId: String, today: LocalDate) async throws(AppError) -> PetProfile {
        try await call {
            async let me = api.me()
            async let members = api.members(familyId: familyId)
            async let pets = api.pets(familyId: familyId)
            async let medications = api.medications(familyId: familyId)
            async let prescriptions = api.prescriptions(familyId: familyId)
            let (meValue, memberList, petList, medicationList, prescriptionList) =
                try await (me, members, pets, medications, prescriptions)
            guard let pet = petList.first(where: { $0.id == petId }) else { throw ApiError.notFound }
            let own = prescriptionList.filter { $0.petId == petId }
            let ongoing = own.filter { $0.isOngoing(on: today) }.compactMap { prescription in
                medicationList.first { $0.id == prescription.medicationId }.map {
                    PetMedication(medication: $0, prescription: prescription)
                }
            }
            return PetProfile(
                pet: pet,
                isLeader: memberList.contains { $0.id == meValue.id && $0.leader },
                medications: ongoing,
                canDelete: !own.contains { $0.hasRecords == true },
                starredNames: petList.filter { $0.starredAt != nil && $0.id != petId }.map(\.name)
            )
        }
    }

    /// G7. 별로 보낸 반려동물(PET-10)
    public func starred(familyId: String) async throws(AppError) -> StarredPets {
        try await call {
            async let me = api.me()
            async let members = api.members(familyId: familyId)
            async let pets = api.pets(familyId: familyId)
            let (meValue, memberList, petList) = try await (me, members, pets)
            return StarredPets(
                pets: petList.filter { $0.starredAt != nil },
                isLeader: memberList.contains { $0.id == meValue.id && $0.leader }
            )
        }
    }

    public func update(
        familyId: String,
        petId: String,
        species: PetSpecies,
        name: String,
        icon: String
    ) async throws(AppError) -> PetUpdateOutcome {
        do {
            return try await .saved(api.updatePet(
                familyId: familyId,
                petId: petId,
                species: species,
                name: NicknameRules.normalize(name),
                icon: icon
            ))
        } catch ApiError.petNameDuplicated {
            return .duplicateName
        } catch {
            throw AppError(error)
        }
    }

    public func delete(familyId: String, petId: String) async throws(AppError) -> PetDeleteOutcome {
        do {
            try await api.deletePet(familyId: familyId, petId: petId)
            return .deleted
        } catch ApiError.petHasRecords {
            return .hasRecords
        } catch {
            throw AppError(error)
        }
    }

    public func star(familyId: String, petId: String) async throws(AppError) {
        try await call { try await api.starPet(familyId: familyId, petId: petId) }
    }

    public func unstar(familyId: String, petId: String) async throws(AppError) {
        try await call { try await api.unstarPet(familyId: familyId, petId: petId) }
    }

    private func call<T>(_ body: () async throws -> T) async throws(AppError) -> T {
        do {
            return try await body()
        } catch {
            throw AppError(error)
        }
    }
}
