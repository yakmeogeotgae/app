/// 반려동물을 등록한 결과(PET-8).
public enum PetRegisterOutcome: Sendable, Equatable {
    case registered(Pet)
    /// 같은 가족에 같은 이름(영문 대소문자만 다른 이름 포함)이 있다(409)
    case duplicateName
}

/// 반려동물 등록. 던지는 오류는 모두 `AppError`다.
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
}
