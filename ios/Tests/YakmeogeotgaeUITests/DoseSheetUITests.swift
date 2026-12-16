import XCTest

/// 복용 시트, 건너뛰기, 취소, 동시 기록 [#22 AC-1, AC-5, AC-6, AC-10, AC-15, AC-17]
final class DoseSheetUITests: XCTestCase {
    @MainActor
    func testSkipThenCancel() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "design"]
        app.launch()
        let row = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "심장약 0.5정, 콩이")).firstMatch
        XCTAssertTrue(row.waitForExistence(timeout: 10))

        row.tap()
        app.buttons["DoseSheetSkip"].tap()
        app.buttons["병원에서 쉬래요"].tap()
        app.buttons["SkipConfirm"].tap()

        XCTAssertTrue(app.staticTexts["건너뛰었어요"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.staticTexts["오늘 4/6"].exists)
        // 다 챙긴 묶음이라 접힌 줄을 펼쳐서 누른다.
        app.buttons.containing(NSPredicate(format: "label CONTAINS %@", "모두 챙겼어요")).firstMatch.tap()
        let skipped = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "건너뜀")).firstMatch
        XCTAssertTrue(skipped.waitForExistence(timeout: 3))
        skipped.tap()
        app.buttons["RecordSheetCancel"].tap()
        XCTAssertTrue(app.staticTexts["건너뛰기를 취소할까요?"].waitForExistence(timeout: 3))
        app.buttons["건너뛰기 취소"].tap()

        XCTAssertTrue(app.staticTexts["기록을 취소했어요"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 3))
    }

    @MainActor
    func testConflictDialog() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "conflictGiven"]
        app.launch()
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))

        app.buttons.matching(NSPredicate(format: "label == %@", "먹였어요")).element(boundBy: 1).tap()

        XCTAssertTrue(app.staticTexts["이미 누나가 기록했어요"].waitForExistence(timeout: 3))
        app.buttons["확인"].tap()
        XCTAssertTrue(app.staticTexts["오늘 4/6"].waitForExistence(timeout: 3))
    }
}
