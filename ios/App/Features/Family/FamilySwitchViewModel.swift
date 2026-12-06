import Observation
import YakCore

/// B7-FamilySwitch. 볼 가족을 고른다(FAM-3). 모든 가족의 알림은 계속 받는다(NOTI-7).
@Observable
@MainActor
final class FamilySwitchViewModel {
    private(set) var summaries: [FamilySummary] = []
    /// 불러오지 못한 이유. 시트는 빈 목록으로 남는다(#37)
    private(set) var error: AppError?
    let currentFamilyId: String?

    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let onSelect: @MainActor (Family) -> Void
    @ObservationIgnored private(set) var selectTask: Task<Void, Never>?

    init(family: FamilyRepository, currentFamilyId: String?, onSelect: @escaping @MainActor (Family) -> Void) {
        self.family = family
        self.currentFamilyId = currentFamilyId
        self.onSelect = onSelect
    }

    /// 화면의 `.task`가 부른다.
    func load() async {
        do {
            summaries = try await family.summaries()
            error = nil
        } catch {
            self.error = error
        }
    }

    /// 줄의 보조 문구: `구성원 {n}명 · 반려동물 {m}마리`, 가족장이면 ` · 가족장`(B7)
    func subtitle(for summary: FamilySummary) -> String {
        let counts = String(localized: "family_switch_counts \(summary.memberCount) \(summary.petCount)")
        return summary.isLeader ? counts + String(localized: "family_switch_leader_suffix") : counts
    }

    /// 고르는 중에 다시 누르면 무시한다.
    func select(_ summary: FamilySummary) {
        guard selectTask == nil else { return }
        let chosen = summary.family
        selectTask = Task { [weak self] in
            // 사용자가 고른 가족이라 저장한 뒤에는 시트가 닫혔어도 그 가족으로 간다. 저장과 화면이 어긋나지 않게 한다.
            await self?.family.select(chosen)
            self?.onSelect(chosen)
        }
    }
}
