import Foundation

/// 탈퇴를 요청한 결과.
public enum WithdrawOutcome: Sendable, Equatable {
    case withdrawn
    /// 그사이 구성원이 바뀌어 다음 가족장을 다시 골라야 한다(409, 백엔드 spec 65 AC-5)
    case needsNextLeader
    /// 회원이 이미 없다(404, 백엔드 spec 20 AC-5). 이 기기의 값은 지웠다
    case alreadyWithdrawn
}

/// 내 정보, 로그아웃, 탈퇴(MEM-5, MEM-10, MEM-11, MEM-14, FAM-22). 던지는 오류는 모두 `AppError`다.
/// 로그아웃하거나 탈퇴하면 이 기기의 토큰, 마지막으로 본 가족, 로그인 수단을 지운다.
public struct AccountRepository: Sendable {
    private let api: any ApiClient
    private let tokenStore: any TokenStore
    private let lastFamilyStore: any LastFamilyStore
    private let providerStore: any LoginProviderStore

    private let push: any PushTokens

    public init(
        api: any ApiClient,
        tokenStore: any TokenStore,
        lastFamilyStore: any LastFamilyStore,
        providerStore: any LoginProviderStore,
        push: any PushTokens = NoPushTokens()
    ) {
        self.api = api
        self.tokenStore = tokenStore
        self.lastFamilyStore = lastFamilyStore
        self.providerStore = providerStore
        self.push = push
    }

    public func me() async throws(AppError) -> Member {
        try await call { try await api.me() }
    }

    /// 이 기기에서 로그인한 수단. 모르면 nil이다(spec #34 AC-3).
    public func loginProvider() async -> SocialProvider? {
        await providerStore.load()
    }

    /// 정리한 닉네임(MEM-7)과 아이콘을 보낸다.
    public func updateProfile(nickname: String, icon: String) async throws(AppError) -> Member {
        try await call { try await api.updateProfile(nickname: NicknameRules.normalize(nickname), icon: icon) }
    }

    public func withdrawalPlan() async throws(AppError) -> WithdrawalPlan {
        let me = try await me()
        let families = try await call { try await api.families() }
        return WithdrawalPlan(me: me, families: families)
    }

    /// 서버의 결과와 상관없이 이 기기는 로그아웃된다(spec #34 "AI가 정한 것").
    /// 기기의 값을 먼저 지우고 서버에 알린다. 서버를 기다리는 동안 토큰이 남지 않는다.
    public func signOut() async {
        let refreshToken = await (try? tokenStore.load())?.refreshToken
        await clearDevice()
        if let refreshToken {
            try? await api.logout(refreshToken: refreshToken)
        }
        // 로그아웃 요청이 서버에 닿지 않아도 이 기기로 푸시가 오지 않게 한다(NOTI-8)
        await push.deleteToken()
    }

    /// 탈퇴했거나 이미 탈퇴했으면 `onEnded`로 세션을 먼저 끝내게 한 뒤 이 기기의 값을 지운다.
    /// 지운 뒤에 늦게 온 요청이 마지막 가족을 다시 쓰지 않게 한다(spec #34 AC-15).
    public func withdraw(
        nextLeaders: [NextLeader],
        apple: AppleCredential? = nil,
        onEnded: @MainActor @Sendable (WithdrawOutcome) -> Void = { _ in }
    ) async throws(AppError) -> WithdrawOutcome {
        let outcome: WithdrawOutcome
        do {
            try await api.withdraw(nextLeaders: nextLeaders, apple: apple)
            outcome = .withdrawn
        } catch ApiError.nextLeaderRequired {
            return .needsNextLeader
        } catch ApiError.notFound {
            outcome = .alreadyWithdrawn
        } catch {
            throw AppError(error)
        }
        await onEnded(outcome)
        await clearDevice()
        await push.deleteToken()
        return outcome
    }

    private func clearDevice() async {
        try? await tokenStore.clear()
        await lastFamilyStore.clear()
        await providerStore.clear()
    }

    private func call<T>(_ body: () async throws -> T) async throws(AppError) -> T {
        do {
            return try await body()
        } catch {
            throw AppError(error)
        }
    }
}
