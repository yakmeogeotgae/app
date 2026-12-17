import XCTest

/// 설정: 내 프로필 저장, 로그아웃, 탈퇴 [#34]
final class SettingsUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() async throws {
        continueAfterFailure = false
        app = await XCUIApplication()
    }

    @MainActor
    private func openSettingsFromFamilyTab(_ extra: [String] = []) {
        app.launchArguments = ["-YakSession", "member", "-YakScreen", "family"] + extra
        app.launch()
        XCTAssertTrue(screen("FamilyScreen").waitForExistence(timeout: 5))
        let gear = screen("FamilySettings")
        XCTAssertTrue(gear.waitForExistence(timeout: 5))
        gear.tap()
        XCTAssertTrue(screen("SettingsScreen").waitForExistence(timeout: 5), "톱니바퀴를 누르면 설정이 열린다 [AC-1]")
    }

    @MainActor
    private func screen(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }

    @MainActor
    func testSaveProfileReturnsToSettingsWithNewNickname() {
        openSettingsFromFamilyTab()
        XCTAssertFalse(app.buttons["가족"].isHittable, "설정에는 탭 바가 없다 [AC-1]")
        let card = app.buttons["SettingsProfileCard"]
        XCTAssertTrue(card.label.contains("태풍"), "[AC-2]")
        card.tap()

        XCTAssertTrue(screen("MyProfileScreen").waitForExistence(timeout: 5), "[AC-7]")
        XCTAssertFalse(app.buttons["저장"].isEnabled, "바꾼 값이 없으면 꺼져 있다 [AC-10]")
        app.buttons["ProfileIcon-star"].tap()
        let field = app.textFields["MyProfileNickname"]
        field.tap()
        field.typeText("형")
        app.buttons["저장"].tap()

        XCTAssertTrue(screen("SettingsScreen").waitForExistence(timeout: 5), "저장하면 설정으로 돌아간다 [AC-11]")
        let renamed = NSPredicate(format: "label CONTAINS %@", "태풍형")
        expectation(for: renamed, evaluatedWith: app.buttons["SettingsProfileCard"])
        waitForExpectations(timeout: 5)
    }

    @MainActor
    func testLogoutAsksThenGoesToLogin() {
        openSettingsFromFamilyTab()
        app.buttons["SettingsLogoutRow"].tap()
        XCTAssertTrue(app.staticTexts["로그아웃할까요?"].waitForExistence(timeout: 5), "[AC-13]")
        let dialog = app.descendants(matching: .any).matching(identifier: "AppDialog").firstMatch
        dialog.buttons["그만두기"].tap()
        XCTAssertTrue(screen("SettingsScreen").exists, "그만두기는 그대로 둔다 [AC-13]")

        app.buttons["SettingsLogoutRow"].tap()
        XCTAssertTrue(app.staticTexts["로그아웃할까요?"].waitForExistence(timeout: 5))
        dialog.buttons["로그아웃"].tap()
        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5), "로그아웃하면 로그인 화면이다 [AC-14]")
    }

    @MainActor
    func testLeaderWithdrawsAfterChoosingNextLeader() {
        openSettingsFromFamilyTab()
        app.buttons["SettingsWithdrawRow"].tap()

        XCTAssertTrue(screen("NextLeaderScreen").waitForExistence(timeout: 5), "가족장은 다음 가족장부터 고른다 [AC-16]")
        app.buttons["NextLeaderRow-member-mom"].tap()
        let next = app.buttons["NextLeaderContinue"]
        XCTAssertTrue(next.label.contains("엄마에게 맡기고 계속하기"), "[AC-20]")
        next.tap()

        XCTAssertTrue(screen("WithdrawScreen").waitForExistence(timeout: 5), "[AC-21]")
        app.buttons["뒤로"].tap()
        let mom = app.buttons["NextLeaderRow-member-mom"]
        XCTAssertTrue(mom.waitForExistence(timeout: 5))
        XCTAssertTrue(mom.isSelected, "뒤로 가면 앞에서 고른 구성원이 그대로다 [AC-21]")
        next.tap()

        XCTAssertTrue(screen("WithdrawScreen").waitForExistence(timeout: 5), "[AC-21]")
        let withdraw = app.buttons["WithdrawButton"]
        XCTAssertFalse(withdraw.isEnabled, "체크하기 전에는 꺼져 있다 [AC-23]")
        app.buttons["WithdrawConfirm"].tap()
        XCTAssertTrue(withdraw.isEnabled)
        withdraw.tap()

        XCTAssertTrue(screen("LoginScreen").waitForExistence(timeout: 5), "[AC-25]")
        XCTAssertTrue(app.staticTexts["탈퇴했어요. 그동안 함께해 줘서 고마워요"].waitForExistence(timeout: 5), "[AC-25]")
    }

    @MainActor
    func testCancelWithdrawReturnsToSettings() {
        openSettingsFromFamilyTab(["-YakMember", "sister"])
        app.buttons["SettingsWithdrawRow"].tap()
        XCTAssertTrue(screen("WithdrawScreen").waitForExistence(timeout: 5), "가족장이 아니면 바로 탈퇴 확인이다 [AC-17]")
        app.buttons["WithdrawCancel"].tap()
        XCTAssertTrue(screen("SettingsScreen").waitForExistence(timeout: 5), "[AC-24]")
    }

    @MainActor
    func testFamilyStartGearOpensSettingsAndBack() {
        app.launchArguments = ["-YakSession", "member", "-YakScreen", "familyStart"]
        app.launch()
        let gear = app.buttons["설정"]
        XCTAssertTrue(gear.waitForExistence(timeout: 5))
        gear.tap()
        XCTAssertTrue(screen("SettingsScreen").waitForExistence(timeout: 5), "가족 시작의 톱니바퀴도 설정을 연다 [AC-1]")
        app.buttons["뒤로"].tap()
        XCTAssertTrue(gear.waitForExistence(timeout: 5))
    }
}
