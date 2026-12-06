import Observation
import YakCore

/// B3-PetRegister. 종류, 아이콘, 이름을 정해 반려동물을 등록한다(PET-3, PET-4, PET-8, PET-11).
@Observable
@MainActor
final class PetRegisterViewModel {
    /// 첫 종류는 강아지다. 종류를 바꾸면 고른 아이콘이 풀린다(AC-12)
    var species: PetSpecies = .dog {
        didSet {
            if species != oldValue {
                selectedIcon = nil
            }
        }
    }

    /// 처음에는 고르지 않는다(spec #18 "AI가 정한 것")
    var selectedIcon: String?
    let name: NameField
    /// 서버가 같은 이름이라고 거절한 이름(409). 칸의 이름이 이것과 다르면 오류가 사라진다
    private(set) var rejectedName: String?
    private(set) var isSubmitting = false
    private(set) var showsSaveFailure = false

    @ObservationIgnored let family: Family
    @ObservationIgnored private let pets: PetRepository
    @ObservationIgnored private let onFinished: @MainActor () -> Void
    @ObservationIgnored private(set) var submitTask: Task<Void, Never>?

    init(
        family: Family,
        pets: PetRepository,
        errorDelay: @escaping @Sendable () async throws -> Void,
        onFinished: @escaping @MainActor () -> Void
    ) {
        self.family = family
        self.pets = pets
        self.onFinished = onFinished
        name = NameField(errorDelay: errorDelay)
    }

    var icons: [String] {
        PetIcons.icons(for: species)
    }

    /// 지금 칸의 이름이 거절된 이름이다
    var isDuplicate: Bool {
        rejectedName == name.normalized
    }

    /// 종류, 아이콘, 규칙에 맞는 이름이 모두 있어야 켠다(PET-4)
    var canSubmit: Bool {
        selectedIcon != nil && name.isValid && !isDuplicate && !isSubmitting
    }

    /// 칸 아래의 빨간 문구. 같은 이름이 형식 오류보다 먼저다(10-exceptions 3절)
    var errorMessage: String? {
        if isDuplicate, let rejectedName {
            return String(localized: "pet_error_duplicate \(family.name) \(Josa.attach(rejectedName, .iGa))")
        }
        return name.errorMessage
    }

    func submit() {
        guard canSubmit, let icon = selectedIcon else { return }
        isSubmitting = true
        let text = name.normalized
        let species = species
        submitTask = Task { [weak self] in
            await self?.performSubmit(species: species, name: text, icon: icon)
        }
    }

    /// 나중에 할게요(PET-11)
    /// 등록하는 중에는 건너뛰지 않는다. 등록이 끝나면 오늘 화면으로 간다.
    func skip() {
        guard !isSubmitting else { return }
        onFinished()
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        submit()
    }

    /// 화면이 사라지면 오류 지연을 멈춘다. 등록 요청은 멈추지 않는다. 서버에 생긴 반려동물을 앱이 놓치지 않게 한다.
    func cancel() {
        name.cancel()
    }

    private func performSubmit(species: PetSpecies, name text: String, icon: String) async {
        defer { isSubmitting = false }
        do {
            switch try await pets.register(familyId: family.id, species: species, name: text, icon: icon) {
            case .registered:
                onFinished()
            case .duplicateName:
                rejectedName = text
            }
        } catch {
            showsSaveFailure = true
        }
    }
}
