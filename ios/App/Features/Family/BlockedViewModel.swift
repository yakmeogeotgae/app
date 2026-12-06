import Foundation
import Observation
import YakCore

/// 내보낸 사람 한 줄(G8-Blocked).
struct BlockedItem: Identifiable, Equatable {
    let member: BannedMember
    let name: String
    /// `12월 1일에 내보냈어요`. 내보낸 시각이 없으면 nil이다
    let subtitle: String?

    var id: String {
        member.id
    }
}

/// G8-Blocked. 가족장이 내보낸 사람의 차단을 푼다(FAM-15, FAM-20).
@Observable
@MainActor
final class BlockedViewModel {
    let familyId: String
    private(set) var loadState: LoadState = .loading
    private(set) var items: [BlockedItem] = []
    /// 차단 풀기 다이얼로그(Z3)
    var unbanTarget: BannedMember?
    private(set) var toast: FamilyToast?

    @ObservationIgnored private let family: FamilyRepository
    /// 가족장이 아니게 됐을 때(403). 가족 탭으로 돌아가 토스트를 띄운다(AC-22)
    @ObservationIgnored private let onForbidden: @MainActor () -> Void
    /// 차단 풀기 요청 중. 이동안 `차단 풀기`를 끈다
    private(set) var isUnbanning = false
    /// 디버그 시작 화면(`-YakDialog unban`)이면 불러온 뒤 첫 줄의 다이얼로그를 연다
    @ObservationIgnored var opensUnbanOnLoad = false
    @ObservationIgnored private var lastTarget: BannedMember?
    @ObservationIgnored private(set) var actionTask: Task<Void, Never>?

    init(familyId: String, family: FamilyRepository, onForbidden: @escaping @MainActor () -> Void = {}) {
        self.familyId = familyId
        self.family = family
        self.onForbidden = onForbidden
    }

    func load() async {
        if items.isEmpty {
            loadState = .loading
        }
        do {
            let loaded = try await family.bans(familyId: familyId).map(Self.item)
            guard !Task.isCancelled else { return }
            items = loaded
            loadState = .loaded
            if opensUnbanOnLoad {
                opensUnbanOnLoad = false
                unbanTarget = items.first?.member
            }
        } catch {
            guard !Task.isCancelled else { return }
            if items.isEmpty {
                loadState = .failed
            }
        }
    }

    func requestUnban(_ member: BannedMember) {
        unbanTarget = member
    }

    func dismissDialog() {
        unbanTarget = nil
    }

    /// 줄을 바로 지우고, 실패하면 되돌린다(AC-22, architecture.md).
    func confirmUnban() {
        guard let member = unbanTarget else { return }
        unbanTarget = nil
        unban(member)
    }

    /// 관리 실패 토스트의 `다시 시도`(AC-16).
    func retryLastAction() {
        guard let lastTarget else { return }
        unban(lastTarget)
    }

    func consumeToast() -> FamilyToast? {
        defer { toast = nil }
        return toast
    }

    func cancel() {
        actionTask?.cancel()
    }

    /// 앞 차단 풀기가 끝나기 전에는 새 요청을 받지 않는다. 되돌림이 서로 덮지 않게 한다.
    private func unban(_ member: BannedMember) {
        guard !isUnbanning else { return }
        isUnbanning = true
        let before = items
        lastTarget = member
        items.removeAll { $0.id == member.id }
        actionTask = Task { [weak self] in
            await self?.performUnban(member, restoring: before)
        }
    }

    private func performUnban(_ member: BannedMember, restoring before: [BlockedItem]) async {
        do {
            try await family.unban(familyId: familyId, memberId: member.id)
            isUnbanning = false
            await load()
        } catch {
            isUnbanning = false
            items = before
            switch error {
            case .offline, .server:
                toast = FamilyToast(message: String(localized: "error_offline_toast"), retry: true)
            case .forbidden:
                onForbidden()
            case .notFound, .conflict, .cooldown, .unauthorized:
                await load()
            }
        }
    }

    private static func item(_ member: BannedMember) -> BlockedItem {
        BlockedItem(
            member: member,
            name: member.nickname ?? "",
            subtitle: member.bannedAt.map {
                let date = LocalDate($0)
                return String(localized: "blocked_date \(date.month) \(date.day)")
            }
        )
    }
}
