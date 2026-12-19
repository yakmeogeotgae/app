import Foundation
import Observation
import YakCore

/// 가족 탭 위의 초대 칸(App-5-Family, App-5-FamilyNew, App-5-FamilyMember).
enum InviteCardState: Equatable {
    /// 가족장이 아님. 배너 `초대 코드는 가족장 {닉네임}이 만들고 보내 줘요.`(FAM-9)
    case memberNote(String)
    /// 쓸 수 있는 코드가 없음. 연 채 만료됐으면 `expired`다(FAM-5, FAM-12)
    case empty(expired: Bool)
    /// 코드와 남은 시간. 1시간 아래면 `urgent`(warn 색)다(AC-3)
    case code(String, remaining: String, urgent: Bool)
}

/// 구성원 한 줄(App-5-Family).
struct FamilyMemberItem: Identifiable, Equatable {
    let member: FamilyMember
    /// 닉네임. 나면 ` (나)`가 붙는다
    let title: String
    /// 가족장에게만, 자기 줄이 아닌 줄에 `⋯`가 있다(FAM-9)
    let showsMenu: Bool
    /// `⋯`의 접근성 레이블 `{닉네임} 메뉴`
    let menuLabel: String

    var id: String {
        member.id
    }
}

/// 반려동물 한 줄(App-5-Family).
struct FamilyPetItem: Identifiable, Equatable {
    let id: String
    let name: String
    let icon: String
    /// `강아지 · 약 3개`
    let subtitle: String
}

/// 구성원 메뉴 시트(G9)의 글자.
struct MemberMenuItem: Equatable {
    let member: FamilyMember
    let name: String
    /// `11월 20일에 참여했어요`. 참여 시각이 없으면 nil이다
    let joined: String?
    /// `콩이네에서 내보내기`
    let kickTitle: String
}

/// 가족 탭의 다이얼로그(Z3).
enum FamilyDialog: Equatable, Identifiable {
    case kick(FamilyMember)
    case newCode(String)
    /// 혼자일 때의 삭제 확인(FAM-16)
    case delete
    /// 구성원이 있어 삭제할 수 없음(FAM-16)
    case hasMembers

    var id: String {
        switch self {
        case let .kick(member): "kick-\(member.id)"
        case let .newCode(code): "newCode-\(code)"
        case .delete: "delete"
        case .hasMembers: "hasMembers"
        }
    }

    /// `지금 코드 {코드}는 바로 쓸 수 없게 돼요.` 조사는 코드의 끝 소리를 따른다
    static func newCodeMessage(_ code: String) -> String {
        String(localized: "family_tab_new_code_message \(Josa.attachToCode(code, .eunNeun))")
    }
}

/// 디버그 시작 화면이 가족 탭을 불러온 뒤 여는 것. 대상은 마지막 구성원이다(시안의 아빠).
enum FamilyLaunchAction {
    case memberMenu
    case kickDialog
    case newCodeDialog
    case deleteDialog
}

/// 화면이 `ToastCenter`로 띄울 토스트. `retry`면 `다시 시도`가 `retryLastAction()`을 부른다.
struct FamilyToast: Equatable, Identifiable {
    let id = UUID()
    let message: String
    let retry: Bool
    /// 서버가 거절했다(403)
    var isRejected = false
}

/// App-5-Family. 가족장만 초대 코드, 내보내기, 내보낸 사람을 본다(FAM-9, FAM-12, FAM-14, FAM-20).
@Observable
@MainActor
final class FamilyViewModel {
    let familyId: String
    /// 이름을 바꾸면 `MainView`가 새 이름을 넣는다
    var familyName: String
    private(set) var loadState: LoadState = .loading
    private(set) var overview: FamilyOverview? {
        didSet { makeItems() }
    }

    private(set) var invite: InviteCardState = .empty(expired: false)
    private(set) var memberItems: [FamilyMemberItem] = []
    private(set) var petItems: [FamilyPetItem] = []
    private(set) var isCreatingInvite = false
    /// 내보내기 요청 중
    private(set) var isRemoving = false
    /// 가족 삭제 요청 중
    private(set) var isDeleting = false
    /// 구성원 메뉴 시트(G9)
    var menuMember: FamilyMember?
    var dialog: FamilyDialog?
    private(set) var toast: FamilyToast?

    @ObservationIgnored private let family: FamilyRepository
    @ObservationIgnored private let clock: AppClock
    @ObservationIgnored private let waitUntil: @Sendable (Date) async throws -> Void
    /// 칸에 보이는 코드. 복사한 값의 만료 시각을 여기서 읽는다
    @ObservationIgnored private var shownInvite: Invite?
    @ObservationIgnored private let copy: @MainActor (String, Date) -> Void
    @ObservationIgnored private let share: @MainActor (String) -> Void
    @ObservationIgnored private let onDeleted: @MainActor () -> Void
    /// 디버그 시작 화면(`-YakScreen memberMenu`, `-YakDialog`)이 첫 불러오기 뒤에 열 것
    @ObservationIgnored var launchAction: FamilyLaunchAction?
    @ObservationIgnored private var lastAction: Action?
    /// 늦게 온 옛 응답을 버린다
    @ObservationIgnored private let loads = LatestLoad()
    @ObservationIgnored private(set) var actionTask: Task<Void, Never>?
    @ObservationIgnored private(set) var countdownTask: Task<Void, Never>?
    /// 화면이 사라져도 멈추지 않는다. 서버에서 지워진 가족을 앱이 계속 보여 주지 않게 한다
    @ObservationIgnored private(set) var deleteTask: Task<Void, Never>?

    private enum Action {
        case kick(FamilyMember)
        case createInvite
        case delete
    }

    /// - Parameters:
    ///   - waitUntil: 초대 코드의 남은 시간 글자가 바뀌는 시각까지 기다린다. 테스트는 시계를 옮긴다.
    ///   - copy: 클립보드에 넣는다. `share`: 카카오톡 공유나 시스템 공유 시트를 연다(`InviteShare`).
    init(
        familyId: String,
        familyName: String,
        family: FamilyRepository,
        clock: AppClock,
        waitUntil: @escaping @Sendable (Date) async throws -> Void,
        copy: @escaping @MainActor (String, Date) -> Void,
        share: @escaping @MainActor (String) -> Void,
        onDeleted: @escaping @MainActor () -> Void = {}
    ) {
        self.familyId = familyId
        self.familyName = familyName
        self.family = family
        self.clock = clock
        self.waitUntil = waitUntil
        self.copy = copy
        self.share = share
        self.onDeleted = onDeleted
    }

    var isLeader: Bool {
        overview?.isLeader ?? false
    }

    var membersTitle: String {
        String(localized: "family_tab_members_title \(memberItems.count)")
    }

    /// 열린 구성원 메뉴의 글자(G9, AC-13).
    var menuItem: MemberMenuItem? {
        menuMember.map { member in
            MemberMenuItem(
                member: member,
                name: member.nickname ?? "",
                joined: member.joinedAt.map {
                    let date = LocalDate($0)
                    return String(localized: "member_menu_joined \(date.month) \(date.day)")
                },
                kickTitle: String(localized: "member_menu_kick \(familyName)")
            )
        }
    }

    /// 초대 코드 6칸의 글자. 코드가 없으면 빈 배열이다
    var codeCharacters: [String] {
        guard case let .code(code, _, _) = invite else { return [] }
        return code.map(String.init)
    }

    /// 코드 6칸을 한 글자씩 읽게 띄운 접근성 레이블
    var codeAccessibilityLabel: String {
        codeCharacters.joined(separator: " ")
    }

    var starredCountText: String {
        String(localized: "family_tab_star_count \(overview?.starredCount ?? 0)")
    }

    var bannedCountText: String {
        String(localized: "family_tab_blocked_count \(overview?.bannedCount ?? 0)")
    }

    /// 가족 탭을 불러온다. 이미 보이는 내용이 있으면 불러오는 동안 그대로 둔다(AC-24).
    @discardableResult
    func load() async -> Bool {
        await loads.run { await self.load(isLatest: $0) }
    }

    private func load(isLatest: @MainActor () -> Bool) async -> Bool {
        if overview == nil {
            loadState = .loading
        }
        do {
            let loaded = try await family.overview(familyId: familyId, today: LocalDate(clock.now))
            // 화면이 사라진 뒤 끝난 불러오기는 버린다. 카운트다운을 다시 켜지 않는다.
            // 뒤에 시작한 불러오기가 있으면 그 결과를 쓴다.
            guard !Task.isCancelled, isLatest() else { return false }
            overview = loaded
            loadState = .loaded
            showInvite(loaded.invite)
            performLaunchAction()
            return true
        } catch {
            guard !Task.isCancelled, isLatest() else { return false }
            if overview == nil {
                loadState = .failed
            }
            return false
        }
    }

    func consumeToast() -> FamilyToast? {
        defer { toast = nil }
        return toast
    }

    // MARK: - 초대 코드

    /// `초대 코드 만들기`(AC-6). 요청 중에 다시 눌러도 요청은 하나다.
    func createInvite() {
        guard !isCreatingInvite else { return }
        isCreatingInvite = true
        lastAction = .createInvite
        actionTask = Task { [weak self] in
            await self?.performCreateInvite()
        }
    }

    /// `새 코드 만들기`. 먼저 다이얼로그로 확인한다(AC-9).
    func requestNewCode() {
        guard case let .code(code, _, _) = invite else { return }
        dialog = .newCode(code)
    }

    func copyCode() {
        guard case let .code(code, _, _) = invite, let expiresAt = shownInvite?.expiresAt else { return }
        copy(code, expiresAt)
        toast = FamilyToast(message: String(localized: "family_tab_invite_copied"), retry: false)
    }

    /// 카카오톡 공유나 시스템 공유 시트로 보낸다(#41 AC-8, AC-9).
    func shareCode() {
        guard case let .code(code, _, _) = invite,
              let me = overview?.members.first(where: { $0.id == overview?.meId })?.nickname
        else { return }
        share(String(localized: "family_tab_invite_share \(Josa.attach(me, .iGa)) \(familyName) \(code)"))
    }

    // MARK: - 내보내기

    func openMenu(_ member: FamilyMember) {
        guard isLeader, member.id != overview?.meId else { return }
        menuMember = member
    }

    /// 시트를 닫고 다이얼로그로 확인한다(AC-14).
    func requestKick() {
        guard let member = menuMember else { return }
        menuMember = nil
        dialog = .kick(member)
    }

    // MARK: - 가족 삭제

    /// 다른 구성원이 있으면 할 수 없다고 알리고, 혼자면 한 번 더 확인받는다(FAM-16, AC-5, AC-6).
    func requestDelete() {
        guard isLeader, !isDeleting, let overview else { return }
        dialog = overview.members.count > 1 ? .hasMembers : .delete
    }

    /// 되돌릴 수 없어 응답을 받은 뒤에 화면을 옮긴다(spec #65 "AI가 정한 것").
    func delete() {
        guard isLeader, !isDeleting else { return }
        isDeleting = true
        lastAction = .delete
        deleteTask = Task { [weak self] in
            await self?.performDelete()
        }
    }

    func dismissDialog() {
        dialog = nil
    }

    /// 다이얼로그의 행동 버튼.
    func confirmDialog() {
        guard let dialog else { return }
        self.dialog = nil
        switch dialog {
        case let .kick(member): kick(member)
        case .newCode: createInvite()
        case .delete: delete()
        case .hasMembers: return
        }
    }

    /// 관리 실패 토스트의 `다시 시도`(AC-16).
    func retryLastAction() {
        switch lastAction {
        case let .kick(member): kick(member)
        case .createInvite: createInvite()
        case .delete: delete()
        case nil: return
        }
    }

    func cancel() {
        actionTask?.cancel()
        countdownTask?.cancel()
    }

    /// 내보낸 사람 화면이 403을 받으면 가족 탭으로 돌아오며 띄운다(AC-22, spec #33 "AI가 정한 것").
    func notifyForbidden() {
        toast = FamilyToast(message: String(localized: "error_forbidden_toast"), retry: false, isRejected: true)
    }

    // MARK: - 내부

    private func performLaunchAction() {
        guard let action = launchAction, let overview else { return }
        launchAction = nil
        let target = overview.members.last { $0.id != overview.meId }
        switch action {
        case .memberMenu: menuMember = target
        case .kickDialog: dialog = target.map(FamilyDialog.kick)
        case .newCodeDialog: dialog = overview.invite.map { .newCode($0.code) }
        case .deleteDialog: requestDelete()
        }
    }

    /// 줄을 바로 지우고, 실패하면 되돌린다(AC-15, AC-16, architecture.md).
    /// 앞 내보내기가 끝나기 전에는 새 내보내기를 받지 않는다. 되돌림이 서로 덮지 않게 한다.
    private func kick(_ member: FamilyMember) {
        guard !isRemoving, let before = overview else { return }
        isRemoving = true
        lastAction = .kick(member)
        overview = FamilyOverview(
            meId: before.meId,
            members: before.members.filter { $0.id != member.id },
            invite: before.invite,
            bannedCount: before.bannedCount + 1,
            pets: before.pets,
            starredCount: before.starredCount
        )
        actionTask = Task { [weak self] in
            await self?.performKick(member, restoring: before)
        }
    }

    private func performKick(_ member: FamilyMember, restoring before: FamilyOverview) async {
        do {
            try await family.remove(familyId: familyId, memberId: member.id)
            isRemoving = false
            let name = Josa.attach(member.nickname ?? "", .eulReul)
            toast = FamilyToast(message: String(localized: "kick_done_toast \(name)"), retry: false)
            // 그사이 끝난 불러오기가 줄을 되살렸을 수 있어 서버 값으로 맞춘다.
            await load()
        } catch {
            isRemoving = false
            overview = before
            await handle(error)
        }
    }

    private func performDelete() async {
        defer { isDeleting = false }
        do {
            try await family.delete(familyId: familyId)
            onDeleted()
        } catch {
            // 그사이 구성원이 생겼다(409).
            if case .conflict = error {
                dialog = .hasMembers
            }
            await handle(error)
        }
    }

    private func performCreateInvite() async {
        defer { isCreatingInvite = false }
        do {
            let created = try await family.createInvite(familyId: familyId)
            showInvite(created)
        } catch {
            await handle(error)
        }
    }

    /// 오프라인·5xx는 다시 시도 토스트, 403은 토스트 뒤 다시 불러오기, 그 밖은 다시 불러오기다(AC-16, spec #33 "AI가 정한 것").
    private func handle(_ error: AppError) async {
        switch error {
        case .offline, .server:
            toast = FamilyToast(message: String(localized: "error_offline_toast"), retry: true)
        case .forbidden:
            toast = FamilyToast(message: String(localized: "error_forbidden_toast"), retry: false, isRejected: true)
            await load()
        case .notFound, .conflict, .cooldown, .unauthorized:
            await load()
        }
    }

    private func showInvite(_ code: Invite?) {
        countdownTask?.cancel()
        guard isLeader else {
            invite = .memberNote(String(localized: "family_tab_invite_member_note \(leaderNameWithParticle)"))
            return
        }
        guard let code else {
            invite = .empty(expired: false)
            return
        }
        countdownTask = Task { [weak self] in
            await self?.countDown(code)
        }
    }

    /// 남은 시간 글자를 바뀔 때마다 바꾸고, 만료되면 코드 만들기 전 모양이다(AC-3, AC-4).
    private func countDown(_ code: Invite) async {
        shownInvite = code
        while true {
            let now = clock.now
            switch InviteCountdown.remaining(expiresAt: code.expiresAt, now: now) {
            case let .hoursAndMinutes(hours, minutes):
                invite = .code(
                    code.code,
                    remaining: String(localized: "family_tab_invite_hours \(hours) \(minutes)"),
                    urgent: false
                )
            case let .minutes(minutes):
                invite = .code(
                    code.code,
                    remaining: String(localized: "family_tab_invite_minutes \(minutes)"),
                    urgent: true
                )
            case .expired:
                invite = .empty(expired: true)
                return
            }
            guard let next = InviteCountdown.nextChange(expiresAt: code.expiresAt, now: now) else { return }
            do {
                try await waitUntil(next)
            } catch {
                return // 화면이 사라짐
            }
        }
    }

    private var leaderNameWithParticle: String {
        Josa.attach(overview?.leaderNickname ?? "", .iGa)
    }

    private func makeItems() {
        guard let overview else {
            memberItems = []
            petItems = []
            return
        }
        memberItems = overview.members.map { member in
            let name = member.nickname ?? ""
            let isMe = member.id == overview.meId
            return FamilyMemberItem(
                member: member,
                title: isMe ? String(localized: "family_tab_me_suffix \(name)") : name,
                showsMenu: overview.isLeader && !isMe,
                menuLabel: String(localized: "family_tab_member_menu \(name)")
            )
        }
        petItems = overview.pets.map { row in
            let species = row.pet.species == .dog
                ? String(localized: "pet_species_dog")
                : String(localized: "pet_species_cat")
            return FamilyPetItem(
                id: row.pet.id,
                name: row.pet.name,
                icon: row.pet.icon,
                subtitle: String(localized: "family_tab_pet_subtitle \(species) \(row.medicationCount)")
            )
        }
    }
}
