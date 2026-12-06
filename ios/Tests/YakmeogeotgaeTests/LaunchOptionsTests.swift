import Testing
@testable import Yakmeogeotgae

struct LaunchOptionsTests {
    @Test("인자가 없으면 시작 상태를 바꾸지 않고, 소셜 계정은 가입하지 않은 것이다 [#17]")
    func defaults() {
        let options = LaunchOptions(arguments: ["app"])

        #expect(options == LaunchOptions(session: nil, socialAccountSignedUp: false, screen: nil))
    }

    @Test("디버그 인자로 세션, 소셜 계정, 바로 열 화면을 정한다 [#17]")
    func parse() {
        let options = LaunchOptions(arguments: [
            "app", "-YakSession", "member", "-YakSocialSignedUp", "YES", "-YakScreen", "signupProfile",
        ])

        #expect(options == LaunchOptions(session: .member, socialAccountSignedUp: true, screen: .signupProfile))
    }

    @Test("모르는 값은 무시한다 [#17]")
    func unknown() {
        let options = LaunchOptions(arguments: ["app", "-YakSession", "admin", "-YakScreen"])

        #expect(options == LaunchOptions())
    }
}
