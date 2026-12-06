import Observation
import YakCore

/// 탭 화면에 들어왔는데 지금 가족이 없을 때 마지막으로 본 가족을 불러온다(#18 AC-36).
@Observable
@MainActor
final class FamilyLoadViewModel {
    /// 불러오지 못한 이유. 전체 화면 오류는 #37에서 보여 준다
    private(set) var error: AppError?

    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let onLoaded: @MainActor (Family?) -> Void

    /// - Parameter onLoaded: 지금 가족. 속한 가족이 없으면 nil이다(FAM-19)
    init(family: FamilyRepository, onLoaded: @escaping @MainActor (Family?) -> Void) {
        self.family = family
        self.onLoaded = onLoaded
    }

    func load() async {
        do {
            let current = try await family.currentFamily()
            guard !Task.isCancelled else { return }
            onLoaded(current)
        } catch {
            self.error = error
        }
    }
}
