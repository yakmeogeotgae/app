import Observation
import YakCore

/// B4-FamilyName. 가족 이름을 정해 가족을 만든다(FAM-8, FAM-10).
@Observable
@MainActor
final class FamilyNameViewModel {
    let name: NameField
    private(set) var isSubmitting = false
    /// `저장하지 못했어요` 다이얼로그(10-exceptions 7절)
    private(set) var showsSaveFailure = false

    /// B4 시안의 추천 칩
    let suggestions = ["콩이네", "우리 가족", "본가"]

    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let onCreated: @MainActor (Family) -> Void
    @ObservationIgnored private let requests: FamilyRequestGate
    @ObservationIgnored private(set) var submitTask: Task<Void, Never>?

    init(
        family: FamilyRepository,
        errorDelay: @escaping @Sendable () async throws -> Void,
        requests: FamilyRequestGate = FamilyRequestGate(),
        onCreated: @escaping @MainActor (Family) -> Void
    ) {
        self.family = family
        self.requests = requests
        self.onCreated = onCreated
        name = NameField(errorDelay: errorDelay)
    }

    /// 이름이 규칙에 맞을 때만 켠다(10-exceptions 0절). 이 화면이나 앞 화면의 요청 중에는 끈다(AC-9).
    var canSubmit: Bool {
        name.isValid && !isSubmitting && !requests.isBusy
    }

    func choose(_ suggestion: String) {
        name.text = suggestion
    }

    func submit() {
        guard canSubmit, requests.begin() else { return }
        isSubmitting = true
        let text = name.normalized
        // 화면이 먼저 사라져도 잠금이 남지 않게, 푸는 일은 Task가 맡는다
        let requests = requests
        submitTask = Task { [weak self] in
            defer { requests.end() }
            await self?.performSubmit(text)
        }
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        submit()
    }

    /// 화면이 사라지면 오류 지연을 멈춘다. 가족을 만드는 요청은 멈추지 않는다.
    /// 서버에 가족이 생긴 뒤 앱이 모르면 다시 만들어 가족이 둘 된다(AC-9). 끝나면 반려동물 등록으로 간다.
    func cancel() {
        name.cancel()
    }

    private func performSubmit(_ text: String) async {
        defer { isSubmitting = false }
        do {
            let created = try await family.create(name: text)
            onCreated(created)
        } catch {
            // 오프라인, 5xx. 적은 이름은 그대로 두고 다시 시도하게 한다(10-exceptions 7절).
            showsSaveFailure = true
        }
    }
}
