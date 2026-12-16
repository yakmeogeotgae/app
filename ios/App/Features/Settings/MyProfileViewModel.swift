import Observation
import YakCore

/// G4-MyProfile. 아이콘과 닉네임을 바꾼다(MEM-7, MEM-8, MEM-10, MEM-11).
@Observable
@MainActor
final class MyProfileViewModel {
    var selectedIcon: String
    var nickname: String {
        didSet { nicknameChanged() }
    }

    /// 칸 아래에 보이는 오류. 입력을 멈추고 0.4초 뒤에 바뀐다(10-exceptions 0절)
    private(set) var visibleError: NicknameError?
    private(set) var isSaving = false
    /// `저장하지 못했어요` 다이얼로그(10-exceptions 7절)
    private(set) var showsSaveFailure = false

    let icons: [String] = ProfileIcons.all
    @ObservationIgnored private let member: Member
    @ObservationIgnored private let account: AccountRepository
    @ObservationIgnored private let errorDelay: @Sendable () async throws -> Void
    @ObservationIgnored private let onSaved: @MainActor (Member) -> Void
    @ObservationIgnored private(set) var validationTask: Task<Void, Never>?
    @ObservationIgnored private(set) var saveTask: Task<Void, Never>?
    /// `다시 시도`가 그대로 다시 보낼 값
    @ObservationIgnored private var lastRequest: (nickname: String, icon: String)?

    /// - Parameter errorDelay: 오류를 보여 주기 전에 기다리는 일. 앱은 0.4초, 테스트는 바로 끝난다.
    init(
        member: Member,
        account: AccountRepository,
        errorDelay: @escaping @Sendable () async throws -> Void,
        onSaved: @escaping @MainActor (Member) -> Void
    ) {
        self.member = member
        self.account = account
        self.errorDelay = errorDelay
        self.onSaved = onSaved
        selectedIcon = member.icon ?? ProfileIcons.all[0]
        nickname = member.nickname ?? ""
    }

    /// 줄인 닉네임의 글자 수(MEM-7)
    var count: Int {
        NicknameRules.count(nickname)
    }

    var maxLength: Int {
        NicknameRules.maxLength
    }

    /// 규칙에 맞고 지금 값과 다를 때만 켠다(AC-9, AC-10).
    var canSave: Bool {
        guard !isSaving, NicknameRules.validate(nickname) == nil else { return false }
        return selectedIcon != member.icon || NicknameRules.normalize(nickname) != member.nickname
    }

    var errorMessage: String? {
        switch visibleError {
        case .empty: String(localized: "signup_error_empty")
        case .tooLong: String(localized: "signup_error_too_long")
        case .invalidCharacters: String(localized: "signup_error_invalid")
        case nil: nil
        }
    }

    func save() {
        guard canSave else { return }
        send(nickname: nickname, icon: selectedIcon)
    }

    private func send(nickname: String, icon: String) {
        lastRequest = (nickname, icon)
        isSaving = true
        saveTask = Task { [weak self] in
            await self?.performSave(nickname: nickname, icon: icon)
        }
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        guard !isSaving, let lastRequest else { return }
        send(nickname: lastRequest.nickname, icon: lastRequest.icon)
    }

    func cancel() {
        validationTask?.cancel()
    }

    private func performSave(nickname: String, icon: String) async {
        defer { isSaving = false }
        do {
            let saved = try await account.updateProfile(nickname: nickname, icon: icon)
            // 저장이 끝났으면 화면을 떠났어도 설정으로 돌아간다.
            onSaved(saved)
        } catch {
            // 오프라인, 5xx, 그 밖(전역 처리 #37 전). 적은 내용은 그대로 두고 다시 시도하게 한다(AC-12).
            showsSaveFailure = true
        }
    }

    private func nicknameChanged() {
        validationTask?.cancel()
        guard let error = NicknameRules.validate(nickname) else {
            visibleError = nil
            return
        }
        validationTask = Task { [weak self, errorDelay] in
            do {
                try await errorDelay()
            } catch {
                return // 다음 입력이 와서 취소됨
            }
            guard !Task.isCancelled else { return }
            self?.visibleError = error
        }
    }
}
