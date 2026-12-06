import XCTest

/// 가족 탭: 내보낸 사람의 차단 풀기, 가족 탭에서 반려동물 등록 [#33]
final class FamilyTabUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() async throws {
        continueAfterFailure = false
        app = await XCUIApplication()
    }

    @MainActor
    private func openFamilyTab(_ extra: [String] = []) {
        app.launchArguments = ["-YakSession", "member", "-YakScreen", "family"] + extra
        app.launch()
        XCTAssertTrue(screen("FamilyScreen").waitForExistence(timeout: 5))
    }

    @MainActor
    private func screen(_ identifier: String) -> XCUIElement {
        app.descendants(matching: .any)[identifier].firstMatch
    }

    @MainActor
    func testUnbanFromBlockedListAndReturnToFamilyTab() {
        openFamilyTab()
        let blockedRow = app.buttons["FamilyBlockedRow"]
        XCTAssertTrue(blockedRow.waitForExistence(timeout: 5))
        XCTAssertTrue(blockedRow.label.contains("1명"), "민수 한 명이 차단돼 있다 [AC-20]")
        blockedRow.tap()

        XCTAssertTrue(screen("BlockedScreen").waitForExistence(timeout: 5), "[AC-21]")
        app.buttons["BlockedUnban-member-minsu"].tap()
        XCTAssertTrue(app.staticTexts["민수의 차단을 풀까요?"].waitForExistence(timeout: 5), "[AC-22]")
        let dialog = app.descendants(matching: .any).matching(identifier: "AppDialog").firstMatch
        dialog.buttons["차단 풀기"].tap()
        XCTAssertTrue(
            app.buttons["BlockedUnban-member-minsu"].waitForNonExistence(timeout: 5),
            "풀면 목록에서 바로 빠진다 [AC-22]"
        )

        app.buttons["뒤로"].tap()
        XCTAssertTrue(blockedRow.waitForExistence(timeout: 5))
        let reloaded = NSPredicate(format: "label CONTAINS %@", "0명")
        expectation(for: reloaded, evaluatedWith: blockedRow)
        waitForExpectations(timeout: 5)
    }

    @MainActor
    func testRegisterPetFromFamilyTabAndReturn() {
        openFamilyTab()
        // 글자 아래 바깥(넓힌 누를 곳)을 눌러도 열린다. 44pt 누를 곳 [ios.md 접근성]
        let add = app.buttons["FamilyPetAdd"]
        XCTAssertTrue(add.waitForExistence(timeout: 5))
        XCTAssertGreaterThanOrEqual(add.frame.height, 44, "누를 곳이 44pt 이상이다")
        add.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.95)).tap()

        XCTAssertTrue(screen("PetRegisterScreen").waitForExistence(timeout: 5), "[AC-19]")
        XCTAssertFalse(app.buttons["PetRegisterSkip"].exists, "가족 탭에서 열면 나중에 할게요가 없다 [AC-19]")
        app.buttons["PetIcon-dog2"].tap()
        let field = app.textFields.firstMatch
        field.tap()
        field.typeText("나비")
        app.buttons["PetRegisterSubmit"].tap()

        XCTAssertTrue(screen("FamilyScreen").waitForExistence(timeout: 5), "등록하면 가족 탭으로 돌아온다 [AC-19]")
        XCTAssertTrue(app.staticTexts["나비"].waitForExistence(timeout: 5), "새 반려동물이 목록에 있다 [AC-24]")
    }

    @MainActor
    func testFamilyNameOpensSwitchSheetAndOtherFamilyReloadsTab() {
        openFamilyTab()
        XCTAssertTrue(app.staticTexts["구성원 4명"].waitForExistence(timeout: 5))

        app.buttons["FamilyTabName"].tap()
        let studio = app.buttons["FamilySwitchRow-family-studio"]
        XCTAssertTrue(studio.waitForExistence(timeout: 5), "가족 이름을 누르면 가족 바꾸기 시트다 [AC-1]")
        studio.tap()

        XCTAssertTrue(
            app.buttons["FamilyTabName"].staticTexts["자취방"].waitForExistence(timeout: 5)
                || app.buttons["FamilyTabName"].label.contains("자취방"),
            "지금 가족이 바뀐다"
        )
        XCTAssertTrue(app.staticTexts["구성원 2명"].waitForExistence(timeout: 5), "바뀐 가족(엄마, 태풍)을 다시 불러온다 [AC-24]")
    }

    @MainActor
    func testReturningToForegroundReloadsFamilyTab() {
        openFamilyTab(["-YakFillSample", "YES", "-YakCodeOnBackground", "YES"])
        let code = app.descendants(matching: .any)["InviteCode"]
        XCTAssertTrue(code.waitForExistence(timeout: 5))
        XCTAssertEqual(code.label, "K G 4 A 2 P")

        XCUIDevice.shared.press(.home)
        app.activate()

        let reloaded = NSPredicate(format: "label == %@", "N 3 W C 0 D")
        expectation(for: reloaded, evaluatedWith: code)
        waitForExpectations(timeout: 5)
    }
}
