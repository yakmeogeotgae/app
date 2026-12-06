import XCTest

/// 시작 흐름: 스플래시 → 로그인 → 약관 → 가입 프로필 → 가족 시작 [#17]
final class StartFlowUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() async throws {
        continueAfterFailure = false
        app = await XCUIApplication()
    }

    @MainActor
    private func launch(_ arguments: [String]) {
        app.launchArguments = arguments
        app.launch()
    }

    @MainActor
    private func screen(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }

    @MainActor
    func testNewMemberSignsUpAndReachesFamilyStart() {
        launch(["-YakSession", "none", "-YakSocialSignedUp", "NO"])

        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5), "토큰이 없으면 로그인 화면이다 [AC-1]")
        app.buttons["LoginKakao"].tap()

        XCTAssertTrue(screen("TermsScreen").waitForExistence(timeout: 5), "회원이 아니면 약관 화면이다 [AC-7]")
        let next = app.buttons["TermsContinue"]
        XCTAssertFalse(next.isEnabled, "필수 3개 전에는 꺼져 있다 [AC-11]")
        XCTAssertTrue(
            app.staticTexts["만 14세 미만은 가입할 수 없어요. 생년월일은 받지 않아요."].exists,
            "14세 미만 안내가 있다 [AC-14]"
        )
        XCTAssertEqual(app.textFields.count, 0, "생년월일을 받지 않는다 [AC-14]")
        app.buttons["TermsAll"].tap()
        XCTAssertTrue(next.isEnabled)
        next.tap()

        XCTAssertTrue(screen("SignupProfileScreen").waitForExistence(timeout: 5), "[AC-13]")
        let start = app.buttons["SignupStart"]
        XCTAssertFalse(start.isEnabled, "아이콘을 고르기 전에는 꺼져 있다 [AC-15]")
        app.buttons["ProfileIcon-cloud"].tap()
        let field = app.textFields.firstMatch
        field.tap()
        field.typeText("태풍")
        XCTAssertTrue(start.isEnabled, "[AC-20]")
        start.tap()

        XCTAssertTrue(screen("FamilyStartScreen").waitForExistence(timeout: 5), "가입을 마치면 가족 시작이다 [AC-21]")
    }

    @MainActor
    func testBackFromSignupProfileKeepsTermsChecked() {
        launch(["-YakSession", "none", "-YakSocialSignedUp", "NO"])
        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5))
        app.buttons["LoginApple"].tap()
        XCTAssertTrue(screen("TermsScreen").waitForExistence(timeout: 5))
        app.buttons["TermsAll"].tap()
        app.buttons["TermsContinue"].tap()
        XCTAssertTrue(screen("SignupProfileScreen").waitForExistence(timeout: 5))

        app.buttons["뒤로"].firstMatch.tap()

        XCTAssertTrue(screen("TermsScreen").waitForExistence(timeout: 5), "[AC-25]")
        XCTAssertTrue(app.buttons["TermsContinue"].isEnabled, "돌아와도 체크가 그대로다 [AC-25]")
        app.buttons["뒤로"].firstMatch.tap()
        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5), "[AC-25]")
    }

    @MainActor
    func testMemberGoesToTabs() {
        launch(["-YakSession", "none", "-YakSocialSignedUp", "YES"])
        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5))

        app.buttons["LoginKakao"].tap()

        XCTAssertTrue(screen("TodayScreen").waitForExistence(timeout: 5), "회원이면 탭 화면이다 [AC-6]")
    }

    @MainActor
    func testSavedSessionSkipsLogin() {
        launch(["-YakSession", "member"])

        XCTAssertTrue(screen("TodayScreen").waitForExistence(timeout: 5), "토큰이 있고 가족이 있으면 탭 화면이다 [AC-3]")
    }

    @MainActor
    func testClosingBeforeSignupStartsFromLoginAgain() {
        launch(["-YakSession", "none", "-YakSocialSignedUp", "NO"])
        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5))
        app.buttons["LoginKakao"].tap()
        XCTAssertTrue(screen("TermsScreen").waitForExistence(timeout: 5))

        app.terminate()
        launch(["-YakSocialSignedUp", "NO"])

        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5), "가입 전에 닫으면 로그인부터 다시 한다 [AC-24]")
    }
}
