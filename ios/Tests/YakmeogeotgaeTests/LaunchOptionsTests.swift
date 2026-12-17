import Foundation
import Testing
import YakCore
@testable import Yakmeogeotgae

struct LaunchOptionsTests {
    @Test("인자가 없으면 시작 상태를 바꾸지 않고, 소셜 계정은 가입하지 않은 것이다 [#17]")
    func defaults() {
        let options = LaunchOptions(arguments: ["app"])

        #expect(options == LaunchOptions(session: nil, socialAccountSignedUp: false, screen: nil))
    }

    @Test("-YakHoldToast YES를 주면 토스트를 붙들고, 없으면 붙들지 않는다 [#146]")
    func holdToast() {
        #expect(LaunchOptions(arguments: ["app", "-YakHoldToast", "YES"]).holdsToast)
        #expect(!LaunchOptions(arguments: ["app"]).holdsToast)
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

struct TodayLaunchOptionsTests {
    private let base = FixedClock(LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(hour: 13, minute: 0)))

    @Test("시나리오를 고르면 오늘 그 시나리오의 시각에서 시작한다 [#21 spec 디버그 시작]")
    func scenario() {
        let options = LaunchOptions(arguments: ["app", "-YakScenario", "lateNight"])

        #expect(options.scenario == .lateNight)
        #expect(options.clock(base: base).now == LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(
            hour: 23,
            minute: 40
        )))
    }

    @Test("-YakNow가 시나리오의 시각보다 먼저다 [#21 spec 디버그 시작]")
    func startTime() {
        let options = LaunchOptions(arguments: ["app", "-YakScenario", "design", "-YakNow", "20:59"])

        #expect(options.clock(base: base).now == LocalDate(year: 2026, month: 12, day: 4).at(LocalTime(
            hour: 20,
            minute: 59
        )))
    }

    @Test("시나리오로 열면 기기에 남은 마지막 가족과 상관없이 콩이네에서 시작한다 [#21 spec 디버그 시작]")
    func scenarioFamily() async {
        let store = LaunchOptions(arguments: ["app", "-YakScenario", "design"]).lastFamilyStore(appGroup: nil)

        #expect(await store.load() == MockData.ID.family)
    }

    @Test("시나리오와 시각이 없거나 틀리면 기기 시계다 [#21 spec 디버그 시작]")
    func noScenario() {
        #expect(LaunchOptions(arguments: ["app"]).clock(base: base).now == base.now)
        #expect(LaunchOptions(arguments: ["app", "-YakNow", "25:00"]).clock(base: base).now == base.now)
        #expect(LaunchOptions(arguments: ["app", "-YakScenario", "nope"]).scenario == nil)
    }
}
