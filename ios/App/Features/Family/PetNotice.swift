import Foundation
import YakCore

/// 반려동물 화면의 다시 시도 토스트와 안내 토스트.
struct PetToast: Equatable, Identifiable {
    let id = UUID()
    let message: String
    let retry: Bool
    /// 서버가 거절했다(403)
    var isRejected = false

    static func offline() -> PetToast {
        PetToast(message: String(localized: "error_offline_toast"), retry: true)
    }

    static func forbidden() -> PetToast {
        PetToast(message: String(localized: "error_forbidden_toast"), retry: false, isRejected: true)
    }
}

extension PetSpecies {
    var displayName: String {
        self == .dog ? String(localized: "pet_species_dog") : String(localized: "pet_species_cat")
    }
}
