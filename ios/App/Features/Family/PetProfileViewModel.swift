import Foundation
import Observation
import YakCore

/// G3의 `먹는 약` 한 줄. `medicationId`가 nil이면 나머지를 펼치는 `{약} 외 {n}개` 줄이다(#64 AC-5·AC-6).
struct PetMedicationRow: Identifiable, Equatable {
    let id: String
    let medicationId: String?
    let title: String
    let subtitle: String?
}

/// G3의 다이얼로그(Z2).
enum PetProfileDialog: Equatable {
    case confirmStar
    case confirmDelete
    case cannotDelete
    case saveFailure
}

/// G3-PetProfile. 모든 구성원이 정보를 고치고, 가족장만 별로 보내고 삭제한다(PET-5, PET-6, PET-9).
@Observable
@MainActor
final class PetProfileViewModel {
    let family: Family
    let petId: String
    /// 별이 된 아이의 프로필은 읽기만 한다(AC-14). 그새 별로 보낸 반려동물도 읽기만 한다
    private(set) var isReadOnly: Bool

    private(set) var loadState: LoadState = .loading
    private(set) var profile: PetProfile?
    /// 종류를 바꾸면 고른 아이콘이 풀린다(AC-2)
    var species: PetSpecies = .dog {
        didSet {
            if species != oldValue {
                selectedIcon = nil
            }
        }
    }

    var selectedIcon: String?
    let name: NameField
    private(set) var rejectedName: String?
    private(set) var medicationRows: [PetMedicationRow] = []
    private(set) var isBusy = false
    var dialog: PetProfileDialog?
    private(set) var toast: PetToast?

    @ObservationIgnored private let pets: PetRepository
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private let onExit: @MainActor (String?) -> Void
    @ObservationIgnored private var isExpanded = false
    @ObservationIgnored private var lastAction: Action?
    /// 마지막으로 불러온 날. 다시 읽기가 실패하면 이날의 값으로 다음 0시를 건다
    @ObservationIgnored private var loadedDay: LocalDate?
    @ObservationIgnored private(set) var actionTask: Task<Void, Never>?
    @ObservationIgnored private(set) var midnightTask: Task<Void, Never>?
    @ObservationIgnored private let sleep: @Sendable (TimeInterval) async throws -> Void

    private enum Action {
        case star
        case delete
    }

    init(
        family: Family,
        petId: String,
        readOnly: Bool,
        pets: PetRepository,
        clock: AppClock,
        errorDelay: @escaping @Sendable () async throws -> Void,
        sleep: @escaping @Sendable (TimeInterval) async throws -> Void = { try await Task.sleep(for: .seconds($0)) },
        onExit: @escaping @MainActor (String?) -> Void
    ) {
        self.family = family
        self.petId = petId
        isReadOnly = readOnly
        self.pets = pets
        self.clock = clock
        self.onExit = onExit
        self.sleep = sleep
        name = NameField(errorDelay: errorDelay)
    }

    var pet: Pet? {
        profile?.pet
    }

    var title: String {
        pet?.name ?? ""
    }

    var icons: [String] {
        PetIcons.icons(for: species)
    }

    var isDuplicate: Bool {
        rejectedName == name.normalized
    }

    var errorMessage: String? {
        if isDuplicate, let rejectedName {
            if profile?.starredNames.contains(where: { $0.lowercased() == rejectedName.lowercased() }) == true {
                return String(localized: "pet_error_star_duplicate \(rejectedName)")
            }
            return String(localized: "pet_error_duplicate \(family.name) \(Josa.attach(rejectedName, .iGa))")
        }
        return name.errorMessage
    }

    private var isChanged: Bool {
        guard let pet else { return false }
        return species != pet.species || selectedIcon != pet.icon || name.normalized != pet.name
    }

    var canSave: Bool {
        !isReadOnly && isChanged && selectedIcon != nil && name.isValid && !isDuplicate && !isBusy
    }

    var showsMedications: Bool {
        !isReadOnly && !medicationRows.isEmpty
    }

    var medicationsTitle: String {
        String(localized: "pet_profile_meds_title \(Josa.attach(title, .iGa))")
    }

    var showsLeaderSection: Bool {
        !isReadOnly && profile?.isLeader == true
    }

    var canDelete: Bool {
        profile?.canDelete == true
    }

    var starTitle: String {
        String(localized: "pet_star_action \(pet?.species.displayName ?? "")")
    }

    var starDialogTitle: String {
        String(localized: "pet_star_title \(Josa.attach(title, .eulReul)) \(speciesName)")
    }

    var starDialogMessage: String {
        String(localized: "pet_star_message \(title)")
    }

    var deleteDialogTitle: String {
        String(localized: "pet_delete_title \(Josa.attach(title, .eulReul))")
    }

    var cannotDeleteMessage: String {
        String(localized: "pet_cannot_delete_message \(title) \(speciesName)")
    }

    private var speciesName: String {
        pet?.species.displayName ?? ""
    }

    /// 처음 불러오면 칸을 채운다. 다시 불러올 때 고치던 값은 그대로 둔다.
    func load() async {
        await reload(watchesMidnight: true)
    }

    private func reload(watchesMidnight: Bool) async {
        do {
            let today = LocalDate(clock.now)
            let loaded = try await pets.profile(familyId: family.id, petId: petId, today: today)
            guard !Task.isCancelled else { return }
            let keepsEdits = isChanged
            profile = loaded
            loadedDay = today
            if loaded.pet.starredAt != nil {
                isReadOnly = true
            }
            if !keepsEdits {
                species = loaded.pet.species
                selectedIcon = loaded.pet.icon
                name.text = loaded.pet.name
            }
            makeRows()
            loadState = .loaded
            if watchesMidnight {
                watchMidnight(loaded, since: today)
            }
        } catch {
            guard !Task.isCancelled else { return }
            if error == .notFound {
                exitGone()
            } else if let profile, let loadedDay {
                if watchesMidnight {
                    watchMidnight(profile, since: loadedDay)
                }
            } else {
                loadState = .failed
            }
        }
    }

    func expandMedications() {
        isExpanded = true
        makeRows()
    }

    func consumeToast() -> PetToast? {
        defer { toast = nil }
        return toast
    }

    func cancel() {
        name.cancel()
        midnightTask?.cancel()
    }

    /// 종료일이 남은 처방이 있으면 다음 0시(가족 시간대)에 다시 읽는다. 그래야 끝난 처방이 `먹는 약`에서 빠진다.
    private func watchMidnight(_ loaded: PetProfile, since day: LocalDate) {
        midnightTask?.cancel()
        let now = clock.now
        let today = LocalDate(now)
        guard loaded.medications.contains(where: { $0.prescription.endDate.map { $0 >= day } ?? false })
        else { return }
        let seconds = today.adding(days: 1).startOfDay.timeIntervalSince(now)
        midnightTask = Task { [weak self, sleep] in
            do {
                try await sleep(seconds)
            } catch {
                return // 화면을 떠났거나 다시 불러와 취소됨
            }
            guard !Task.isCancelled else { return }
            await self?.reloadAfterMidnight(watched: today)
        }
    }

    private func reloadAfterMidnight(watched: LocalDate) async {
        // 날짜가 넘어갔을 때만 다음 0시를 다시 기다린다. 일찍 깨면 되풀이하지 않는다
        await reload(watchesMidnight: LocalDate(clock.now) > watched)
    }

    // MARK: - 저장

    func save() {
        guard canSave, let icon = selectedIcon else { return }
        isBusy = true
        let species = species
        let text = name.normalized
        actionTask = Task { [weak self] in
            await self?.performSave(species: species, name: text, icon: icon)
        }
    }

    private func performSave(species: PetSpecies, name text: String, icon: String) async {
        defer { isBusy = false }
        do {
            switch try await pets.update(
                familyId: family.id, petId: petId, species: species, name: text, icon: icon
            ) {
            case .saved: onExit(nil)
            case .duplicateName: rejectedName = text
            }
        } catch {
            switch error {
            case .notFound: exitGone()
            case .forbidden:
                toast = .forbidden()
                await load()
            default: dialog = .saveFailure
            }
        }
    }

    // MARK: - 별로 보내기, 삭제

    func starTapped() {
        guard showsLeaderSection, !isBusy else { return }
        dialog = .confirmStar
    }

    func deleteTapped() {
        guard showsLeaderSection, !isBusy else { return }
        dialog = canDelete ? .confirmDelete : .cannotDelete
    }

    func confirmStar() {
        perform(.star)
    }

    func confirmDelete() {
        perform(.delete)
    }

    func retryLastAction() {
        guard let lastAction else { return }
        perform(lastAction)
    }

    private func perform(_ action: Action) {
        dialog = nil
        guard !isBusy, let pet else { return }
        isBusy = true
        lastAction = action
        actionTask = Task { [weak self] in
            await self?.run(action, pet: pet)
        }
    }

    private func run(_ action: Action, pet: Pet) async {
        defer { isBusy = false }
        do {
            switch action {
            case .star:
                try await pets.star(familyId: family.id, petId: petId)
                let subject = Josa.attach(pet.name, .eulReul)
                onExit(String(localized: "pet_star_toast \(subject) \(pet.species.displayName)"))
            case .delete:
                switch try await pets.delete(familyId: family.id, petId: petId) {
                case .deleted: onExit(nil)
                case .hasRecords:
                    await load()
                    dialog = .cannotDelete
                }
            }
        } catch {
            switch error {
            case .offline, .server: toast = .offline()
            case .forbidden:
                toast = .forbidden()
                await load()
            case .notFound: exitGone()
            case .conflict, .cooldown, .unauthorized: await load()
            }
        }
    }

    // MARK: - 내부

    private func exitGone() {
        onExit(String(localized: "rx_pet_deleted_toast"))
    }

    /// 셋 이상이면 첫 줄만 보이고 나머지는 `{약} 외 {n}개`로 접는다(AC-5).
    private func makeRows() {
        let medications = profile?.medications ?? []
        let folds = medications.count >= 3 && !isExpanded
        var rows = medications.prefix(folds ? 1 : medications.count).map { item in
            PetMedicationRow(
                id: item.id,
                medicationId: item.medication.id,
                title: item.medication.name,
                subtitle: Self.schedule(item)
            )
        }
        if folds {
            rows.append(PetMedicationRow(
                id: "more",
                medicationId: nil,
                title: String(
                    localized: "pet_profile_meds_more \(medications[1].medication.name) \(medications.count - 2)"
                ),
                subtitle: nil
            ))
        }
        medicationRows = rows
    }

    /// `매일 오전 8:00 1정 · 오후 8:00 0.5정`(G3)
    private static func schedule(_ item: PetMedication) -> String {
        let prescription = item.prescription
        let unit = MedicationText.unit(item.medication.unit)
        let times = prescription.times.map {
            "\(MedicationText.time($0.time, on: prescription.startDate)) \(DoseAmount.text($0.amount))\(unit)"
        }
        return "\(MedicationText.rule(prescription.repeat)) \(times.joined(separator: " · "))"
    }
}
