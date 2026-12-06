import Foundation
import YakCore

/// 화면이 쓰는 의존성을 한곳에서 만든다(ADR-0009 생성자 주입).
struct AppDependencies {
    let api: any ApiClient
    let tokenStore: any TokenStore
    let socialLogin: any SocialLoginClient
    let launch: LaunchOptions

    var auth: AuthRepository {
        AuthRepository(api: api, tokenStore: tokenStore)
    }

    /// 앱이 쓰는 의존성. 백엔드가 준비되기 전에는 목 API와 목 소셜 로그인이다.
    static func live(
        arguments: [String] = ProcessInfo.processInfo.arguments,
        infoDictionary: [String: Any] = Bundle.main.infoDictionary ?? [:]
    ) -> AppDependencies {
        let launch = LaunchOptions(arguments: arguments)
        let container = SharedContainer(infoDictionary: infoDictionary)
        return AppDependencies(
            api: MockApiClient(socialAccountSignedUp: launch.socialAccountSignedUp),
            tokenStore: KeychainStore(accessGroup: container?.keychainAccessGroup),
            socialLogin: MockSocialLoginClient(),
            launch: launch
        )
    }
}

/// 디버그 빌드의 시작 상태(spec #17 "AI가 정한 것"). 릴리스 빌드는 인자를 읽지 않고 기본값을 쓴다.
struct LaunchOptions: Equatable {
    enum Session: String {
        /// 저장된 토큰을 지운다
        case none
        /// 목 토큰을 저장한다
        case member
    }

    enum Screen: String {
        /// 넘어가지 않는 스플래시
        case splash
        case login
        case terms
        case signupProfile
    }

    var session: Session?
    var socialAccountSignedUp = false
    var screen: Screen?

    init(session: Session? = nil, socialAccountSignedUp: Bool = false, screen: Screen? = nil) {
        self.session = session
        self.socialAccountSignedUp = socialAccountSignedUp
        self.screen = screen
    }

    init(arguments: [String]) {
        #if DEBUG
            session = Self.value(after: "-YakSession", in: arguments).flatMap(Session.init(rawValue:))
            socialAccountSignedUp = Self.value(after: "-YakSocialSignedUp", in: arguments) == "YES"
            screen = Self.value(after: "-YakScreen", in: arguments).flatMap(Screen.init(rawValue:))
        #else
            self.init()
        #endif
    }

    private static func value(after flag: String, in arguments: [String]) -> String? {
        guard let index = arguments.firstIndex(of: flag), arguments.indices.contains(index + 1) else { return nil }
        return arguments[index + 1]
    }
}
