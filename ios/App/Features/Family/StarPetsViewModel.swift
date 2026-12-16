import Foundation
import Observation
import YakCore

/// G7의 아이 한 장.
struct StarPetItem: Identifiable, Equatable {
    let pet: Pet
    /// `10월 20일에 강아지별로 갔어요`
    let subtitle: String

    var id: String {
        pet.id
    }
}

/// G7-StarPets. 되돌리기는 가족장만 한다(PET-7, PET-10).
@Observable
@MainActor
final class StarPetsViewModel {
    let familyId: String
    private(set) var loadState: LoadState = .loading
    private(set) var items: [StarPetItem] = []
    private(set) var isLeader = false
    private(set) var isBusy = false
    /// 되돌리기 다이얼로그의 대상
    var restoreTarget: Pet?
    private(set) var toast: PetToast?

    @ObservationIgnored private let pets: PetRepository
    @ObservationIgnored private var lastRestore: Pet?
    @ObservationIgnored private(set) var actionTask: Task<Void, Never>?

    init(familyId: String, pets: PetRepository) {
        self.familyId = familyId
        self.pets = pets
    }

    func load() async {
        do {
            let loaded = try await pets.starred(familyId: familyId)
            guard !Task.isCancelled else { return }
            isLeader = loaded.isLeader
            items = loaded.pets.map(Self.item)
            loadState = .loaded
        } catch {
            guard !Task.isCancelled else { return }
            if loadState != .loaded {
                loadState = .failed
            }
        }
    }

    func consumeToast() -> PetToast? {
        defer { toast = nil }
        return toast
    }

    func restoreTitle(_ pet: Pet) -> String {
        String(localized: "star_pets_restore_title \(Josa.attach(pet.name, .eulReul))")
    }

    func restoreMessage(_ pet: Pet) -> String {
        String(localized: "star_pets_restore_message \(Josa.attach(pet.name, .iGa))")
    }

    func requestRestore(_ pet: Pet) {
        guard isLeader, !isBusy else { return }
        restoreTarget = pet
    }

    func confirmRestore() {
        guard let pet = restoreTarget else { return }
        restoreTarget = nil
        restore(pet)
    }

    func retryLastAction() {
        guard let lastRestore else { return }
        restore(lastRestore)
    }

    private func restore(_ pet: Pet) {
        guard !isBusy else { return }
        isBusy = true
        lastRestore = pet
        actionTask = Task { [weak self] in
            await self?.performRestore(pet)
        }
    }

    private func performRestore(_ pet: Pet) async {
        defer { isBusy = false }
        do {
            try await pets.unstar(familyId: familyId, petId: pet.id)
            items.removeAll { $0.id == pet.id }
            await load()
        } catch {
            switch error {
            case .offline, .server: toast = .offline()
            case .forbidden:
                toast = .forbidden()
                await load()
            default: await load()
            }
        }
    }

    private static func item(_ pet: Pet) -> StarPetItem {
        let species = pet.species.displayName
        let subtitle = pet.starredAt.map { starredAt in
            let day = LocalDate(starredAt)
            return String(localized: "star_pets_date \(day.month) \(day.day) \(species)")
        } ?? String(localized: "star_pets_gone \(species)")
        return StarPetItem(pet: pet, subtitle: subtitle)
    }
}
