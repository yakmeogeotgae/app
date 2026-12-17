/// 앱을 열거나 로그인한 뒤 갈 곳(04 6절).
public enum LaunchDestination: Sendable, Equatable {
    /// 토큰이 없거나 만료됨
    case login
    /// 속한 가족이 없음(FAM-19)
    case familyStart
    /// 탭 화면
    case main
}

/// 로그인의 결과.
public enum LoginOutcome: Sendable, Equatable {
    case signedIn(LaunchDestination)
    /// 그 소셜 계정으로 가입한 회원이 없다. 약관부터 가입한다(MEM-3)
    case needsSignup
}

/// 로그인 상태와 가입. 토큰은 `TokenStore`에만 둔다. 던지는 오류는 모두 `AppError`다.
public struct AuthRepository: Sendable {
    private let api: any ApiClient
    private let tokenStore: any TokenStore
    /// 설정(G1)이 보이는 로그인 수단. nil이면 저장하지 않는다
    private let providerStore: (any LoginProviderStore)?

    public init(api: any ApiClient, tokenStore: any TokenStore, providerStore: (any LoginProviderStore)? = nil) {
        self.api = api
        self.tokenStore = tokenStore
        self.providerStore = providerStore
    }

    /// 저장된 토큰으로 갈 곳을 정한다. 401이면 토큰을 지우고 로그인으로 간다(04 9절).
    /// Keychain을 읽지 못하면 토큰이 없는 것으로 본다.
    /// 앱을 다시 설치하면 Keychain의 토큰만 남고 로그인 수단(UserDefaults)은 지워진다. 그때는 토큰을 지우고
    /// 다시 로그인하게 한다. 수단을 모르면 Apple 회원의 탈퇴가 Apple 로그인을 건너뛴다(spec #42 AC-11).
    public func restore() async throws(AppError) -> LaunchDestination {
        guard await (try? tokenStore.load()) != nil else { return .login }
        if let providerStore, await providerStore.load() == nil {
            try? await tokenStore.clear()
            return .login
        }
        do {
            return try await destinationAfterSignIn()
        } catch .unauthorized {
            try? await tokenStore.clear()
            return .login
        }
    }

    /// 최소 버전과 약관 변경
    public func appNotice() async throws(AppError) -> AppNotice {
        do {
            return try await api.appNotice()
        } catch {
            throw AppError(error)
        }
    }

    /// 로그인이 만료될 때마다 하나를 준다(NOTI-8)
    public func sessionExpirations() async -> AsyncStream<Void> {
        await api.sessionExpiry.events()
    }

    /// 로그인한 기기의 FCM 토큰을 등록한다(NOTI-15). 화면이 알릴 것이 없어 실패는 넘기고, 다음에 앱을 열 때 다시 한다.
    public func registerDevice(deviceToken: String) async {
        guard let refreshToken = await (try? tokenStore.load())?.refreshToken else { return }
        try? await api.registerDeviceToken(refreshToken: refreshToken, deviceToken: deviceToken)
    }

    /// 회원이면 토큰을 저장한다. 회원이 아니면 아무것도 저장하지 않는다(MEM-3).
    public func login(provider: SocialProvider, providerToken: String) async throws(AppError) -> LoginOutcome {
        let result: LoginResult
        do {
            result = try await api.login(provider: provider, providerToken: providerToken)
        } catch {
            throw AppError(error)
        }
        switch result {
        case .needsSignup:
            return .needsSignup
        case let .signedIn(tokens):
            try await save(tokens)
            await providerStore?.save(provider)
            return try await .signedIn(destinationOrSignOut())
        }
    }

    /// 가입하고 토큰을 저장한다. 그사이 같은 계정으로 가입이 끝났으면(409) 로그인한다(백엔드 spec 15 AC-14).
    public func signup(_ request: SignupRequest) async throws(AppError) -> LaunchDestination {
        do {
            let result = try await api.signup(request)
            try await save(result.tokens)
            await providerStore?.save(request.provider)
            return try await destinationOrSignOut()
        } catch let error as ApiError where error == .alreadySignedUp {
            guard case let .signedIn(destination) = try await login(
                provider: request.provider,
                providerToken: request.providerToken
            ) else { throw AppError.server }
            return destination
        } catch {
            throw AppError(error)
        }
    }

    private func save(_ tokens: AuthTokens) async throws(AppError) {
        do {
            try await tokenStore.save(tokens)
        } catch {
            throw AppError(error)
        }
    }

    /// 갈 곳을 정하지 못하면 저장한 토큰을 지운다. 실패 안내를 본 사람이 다음 실행에 로그인된 채로 들어가지 않는다.
    private func destinationOrSignOut() async throws(AppError) -> LaunchDestination {
        do {
            return try await destinationAfterSignIn()
        } catch {
            try? await tokenStore.clear()
            throw error
        }
    }

    private func destinationAfterSignIn() async throws(AppError) -> LaunchDestination {
        do {
            return try await api.families().isEmpty ? .familyStart : .main
        } catch {
            throw AppError(error)
        }
    }
}
