import Foundation

/// 초대 코드를 확인한 결과(FAM-13, FAM-14, FAM-21).
public enum InviteCheckOutcome: Sendable, Equatable {
    /// 참여하지 않은 가족. 참여 확인 화면으로 간다
    case found(InviteCheck)
    /// 이미 참여한 가족. 그 가족으로 바꾼다
    case alreadyJoined(Family)
    /// 없거나 만료되거나 다시 발급 전의 코드(404)
    case invalidCode
    /// 그 가족에서 차단됨(403)
    case banned
    /// 여러 번 틀려 `until`까지 막힘(429)
    case limited(until: Date)
}

/// 초대 코드로 참여한 결과.
public enum JoinOutcome: Sendable, Equatable {
    case joined(Family)
    case invalidCode
    case banned
    case limited(until: Date)
}

/// 가족 목록, 지금 가족, 만들기, 참여, 내보내짐 안내. 던지는 오류는 모두 `AppError`다.
/// 지금 가족이 바뀌면 마지막으로 본 가족으로 저장한다(05-prompts 3-iOS).
public struct FamilyRepository: Sendable {
    private let api: any ApiClient
    private let lastFamilyStore: any LastFamilyStore

    public init(api: any ApiClient, lastFamilyStore: any LastFamilyStore) {
        self.api = api
        self.lastFamilyStore = lastFamilyStore
    }

    public func families() async throws(AppError) -> [Family] {
        try await call { try await api.families() }
    }

    /// 가족 바꾸기 시트의 줄. 반려동물 수에 별로 보낸 반려동물은 없다(B7, PET-10).
    public func summaries() async throws(AppError) -> [FamilySummary] {
        let me = try await call { try await api.me() }
        var summaries: [FamilySummary] = []
        for family in try await families() {
            let pets = try await call { try await api.pets(familyId: family.id) }
            summaries.append(FamilySummary(
                family: family,
                memberCount: family.members.count,
                petCount: pets.filter { $0.starredAt == nil }.count,
                isLeader: family.leaderId == me.id
            ))
        }
        return summaries
    }

    /// 마지막으로 본 가족에 아직 속해 있으면 그 가족, 아니면 첫 가족이다. 고른 가족을 저장한다. 가족이 없으면 nil이다.
    public func currentFamily() async throws(AppError) -> Family? {
        let families = try await families()
        let lastId = await lastFamilyStore.load()
        guard let family = families.first(where: { $0.id == lastId }) ?? families.first else { return nil }
        await select(family)
        return family
    }

    /// 지금 가족을 바꾼다(FAM-3).
    public func select(_ family: Family) async {
        await lastFamilyStore.save(family.id)
    }

    /// 가족을 만들고 지금 가족으로 한다(FAM-8, FAM-10).
    public func create(name: String) async throws(AppError) -> Family {
        let family = try await call { try await api.createFamily(name: NicknameRules.normalize(name)) }
        await select(family)
        return family
    }

    public func checkInvite(code: String) async throws(AppError) -> InviteCheckOutcome {
        do {
            let check = try await api.checkInvite(code: code)
            guard check.joined else { return .found(check) }
            guard let family = try await api.families().first(where: { $0.id == check.familyId }) else {
                throw AppError.notFound
            }
            return .alreadyJoined(family)
        } catch ApiError.notFound {
            return .invalidCode
        } catch ApiError.familyBanned {
            return .banned
        } catch let ApiError.inviteLimited(until) {
            return .limited(until: until)
        } catch {
            throw AppError(error)
        }
    }

    /// 참여하면 그 가족이 지금 가족이다(FAM-13).
    public func join(_ check: InviteCheck, code: String) async throws(AppError) -> JoinOutcome {
        do {
            let family = try await api.joinFamily(familyId: check.familyId, code: code)
            await select(family)
            return .joined(family)
        } catch ApiError.notFound {
            return .invalidCode
        } catch ApiError.familyBanned {
            return .banned
        } catch let ApiError.inviteLimited(until) {
            return .limited(until: until)
        } catch {
            throw AppError(error)
        }
    }

    public func removalNotices() async throws(AppError) -> [RemovalNotice] {
        try await call { try await api.removalNotices() }
    }

    /// 이미 확인한 안내(404)는 확인한 것으로 본다.
    public func confirmRemoval(_ notice: RemovalNotice) async throws(AppError) {
        do {
            try await api.confirmRemovalNotice(familyId: notice.familyId)
        } catch ApiError.notFound {
            return
        } catch {
            throw AppError(error)
        }
    }

    private func call<T>(_ body: () async throws -> T) async throws(AppError) -> T {
        do {
            return try await body()
        } catch {
            throw AppError(error)
        }
    }
}
