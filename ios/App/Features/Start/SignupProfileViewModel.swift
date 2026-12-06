import Observation
import YakCore

/// A2-SignupProfile. 아이콘과 닉네임을 정해 가입한다(MEM-3, MEM-7, MEM-8, MEM-11).
@Observable
@MainActor
final class SignupProfileViewModel {
    /// 고른 아이콘. 처음에는 아무것도 골라 두지 않는다(10-exceptions 1절)
    var selectedIcon: String?
    var nickname: String = "" {
        didSet { nicknameChanged() }
    }

    /// 칸 아래에 보이는 오류. 입력을 멈추고 0.4초 뒤에 바뀐다(10-exceptions 0절)
    private(set) var visibleError: NicknameError?
    private(set) var isSubmitting = false
    /// `저장하지 못했어요` 다이얼로그(10-exceptions 7절)
    private(set) var showsSaveFailure = false

    @ObservationIgnored private let draft: SignupDraft
    @ObservationIgnored private let auth: AuthRepository
    @ObservationIgnored private let errorDelay: @Sendable () async throws -> Void
    @ObservationIgnored private let onSignedUp: @MainActor (LaunchDestination) -> Void
    @ObservationIgnored private var validationTask: Task<Void, Never>?
    @ObservationIgnored private(set) var submitTask: Task<Void, Never>?

    /// - Parameter errorDelay: 오류를 보여 주기 전에 기다리는 일. 앱은 0.4초, 테스트는 직접 푸는 문이다.
    init(
        draft: SignupDraft,
        auth: AuthRepository,
        errorDelay: @escaping @Sendable () async throws -> Void,
        onSignedUp: @escaping @MainActor (LaunchDestination) -> Void
    ) {
        self.draft = draft
        self.auth = auth
        self.errorDelay = errorDelay
        self.onSignedUp = onSignedUp
    }

    let icons: [String] = ProfileIcons.all

    /// 줄인 닉네임의 글자 수(MEM-7)
    var count: Int {
        NicknameRules.count(nickname)
    }

    var maxLength: Int {
        NicknameRules.maxLength
    }

    /// 아이콘을 골랐고 닉네임이 규칙에 맞을 때만 켠다(10-exceptions 0절)
    var canSubmit: Bool {
        selectedIcon != nil && NicknameRules.validate(nickname) == nil && !isSubmitting
    }

    func submit() {
        guard canSubmit, let icon = selectedIcon else { return }
        isSubmitting = true
        let request = SignupRequest(
            provider: draft.provider,
            providerToken: draft.providerToken,
            nickname: NicknameRules.normalize(nickname),
            profileIcon: icon,
            termsAgreed: true,
            privacyAgreed: true,
            ageConfirmed: true
        )
        submitTask = Task { [weak self] in
            await self?.performSubmit(request)
        }
    }

    func dismissSaveFailure() {
        showsSaveFailure = false
    }

    func retry() {
        showsSaveFailure = false
        submit()
    }

    func cancel() {
        validationTask?.cancel()
        submitTask?.cancel()
    }

    private func performSubmit(_ request: SignupRequest) async {
        defer { isSubmitting = false }
        do {
            let destination = try await auth.signup(request)
            // 가입과 토큰 저장이 끝났으면 화면을 떠났어도 다음 화면으로 간다.
            // 요청 중에 취소되면(실제 API, #44) 오류로 끝나고, 다시 가입하면 409 뒤 로그인으로 복구된다(AC-23).
            onSignedUp(destination)
        } catch {
            // 오프라인, 5xx. 적은 내용은 그대로 두고 다시 시도하게 한다(10-exceptions 7절).
            showsSaveFailure = true
        }
    }

    private func nicknameChanged() {
        validationTask?.cancel()
        let error = NicknameRules.validate(nickname)
        guard let error else {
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

extension SignupProfileViewModel {
    /// 칸 아래의 빨간 오류 문구(10-exceptions 1절)
    var errorMessage: String? {
        switch visibleError {
        case .empty: String(localized: "signup_error_empty")
        case .tooLong: String(localized: "signup_error_too_long")
        case .invalidCharacters: String(localized: "signup_error_invalid")
        case nil: nil
        }
    }
}
