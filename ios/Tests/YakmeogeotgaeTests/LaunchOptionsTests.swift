import Foundation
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
            "-YakFillSample",
            "YES", "-YakNickname", "누나!",
        ])

        #expect(options == LaunchOptions(
            session: .member,
            socialAccountSignedUp: true,
            screen: .signupProfile,
            fillsDesignSample: true,
            sampleNickname: "누나!"
        ))
    }

    @Test("디버그 인자로 목의 지금 회원과 요청 실패를 정한다 [#18]")
    func parseFamily() {
        let options = LaunchOptions(arguments: ["app", "-YakMember", "sister", "-YakFail", "YES"])

        #expect(options.member == "sister")
        #expect(options.failsRequests)
    }

    @Test("모르는 값은 무시한다 [#17]")
    func unknown() {
        let options = LaunchOptions(arguments: ["app", "-YakSession", "admin", "-YakScreen"])

        #expect(options == LaunchOptions())
    }
}

struct LegalLinksTests {
    @Test("임시 값이거나 https가 아니면 약관 주소가 없다 [#17, docs/credentials.md]")
    func placeholder() {
        let links = LegalLinks(infoDictionary: [
            "YakTermsURL": "PLACEHOLDER_TERMS_URL",
            "YakPrivacyURL": "http://example.com/privacy",
        ])

        #expect(links == LegalLinks(terms: nil, privacy: nil))
    }

    @Test("xcconfig가 `//` 뒤를 잘라 호스트가 없는 주소는 없는 것으로 본다 [#17]")
    func cutByComment() {
        let links = LegalLinks(infoDictionary: ["YakTermsURL": "https:", "YakPrivacyURL": "https:"])

        #expect(links == LegalLinks(terms: nil, privacy: nil))
    }

    @Test("https 주소면 그 주소를 연다 [#17]")
    func real() {
        let links = LegalLinks(infoDictionary: [
            "YakTermsURL": "https://example.com/terms",
            "YakPrivacyURL": "https://example.com/privacy",
        ])

        #expect(links.terms?.absoluteString == "https://example.com/terms")
        #expect(links.privacy?.absoluteString == "https://example.com/privacy")
    }
}
