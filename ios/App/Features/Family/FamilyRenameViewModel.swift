import Observation
import YakCore

/// 가족 이름 바꾸기. 가족장만 연다(FAM-9, FAM-10). B4-FamilyName의 배치를 쓴다(spec #65 "AI가 정한 것").
@Observable
@MainActor
final class FamilyRenameViewModel {
    let name: NameField
    private(set) var isSubmitting = false
    /// `저장하지 못했어요` 다이얼로그(10-exceptions 7절)
    private(set) var showsSaveFailure = false

    @ObservationIgnored private let familyId: String
    @ObservationIgnored private let currentName: String
    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let onRenamed: @MainActor (Family) -> Void
    @ObservationIgnored private let onForbidden: @MainActor () -> Void
    @ObservationIgnored private let onNotFound: @MainActor () -> Void
    @ObservationIgnored private(set) var submitTask: Task<Void, Never>?

    init(
        familyId: String,
        familyName: String,
        family: FamilyRepository,
        errorDelay: @escaping @Sendable () async throws -> Void,
        onRenamed: @escaping @MainActor (Family) -> Void,
        onForbidden: @escaping @MainActor () -> Void,
        onNotFound: @escaping @MainActor () -> Void
    ) {
        self.familyId = familyId
        currentName = familyName
        self.family = family
        self.onRenamed = onRenamed
        self.onForbidden = onForbidden
        self.onNotFound = onNotFound
        name = NameField(errorDelay: errorDelay)
        name.text = familyName
    }

    /// 규칙에 맞고 지금 이름과 다를 때만 켠다(AC-2).
    var canSubmit: Bool {
        !isSubmitting && name.isValid && name.normalized != currentName
    }

    func submit() {
        guard canSubmit else { return }
        isSubmitting = true
        let text = name.normalized
        submitTask = Task { [weak self] in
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

    /// 화면이 사라지면 오류 지연을 멈춘다. 저장 요청은 멈추지 않는다.
    func cancel() {
        name.cancel()
    }

    private func performSubmit(_ text: String) async {
        defer { isSubmitting = false }
        do {
            let renamed = try await family.rename(familyId: familyId, name: text)
            onRenamed(renamed)
        } catch {
            switch error {
            case .forbidden: onForbidden()
            case .notFound: onNotFound()
            case .offline, .server, .conflict, .cooldown, .unauthorized: showsSaveFailure = true
            }
        }
    }
}
