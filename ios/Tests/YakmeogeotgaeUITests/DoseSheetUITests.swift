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
        tapWhenSettled(app.buttons["DoseSheetSkip"])
        XCTAssertTrue(app.buttons["병원에서 쉬래요"].waitForExistence(timeout: 3))
        app.buttons["병원에서 쉬래요"].tap()
        app.buttons["SkipConfirm"].tap()

        XCTAssertTrue(app.staticTexts["건너뛰었어요"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.staticTexts["오늘 4/6"].exists)
        // 토스트가 누를 줄을 가리지 않게 사라진 뒤에 누른다.
        XCTAssertTrue(app.staticTexts["건너뛰었어요"].waitForNonExistence(timeout: 5))
        // 다 챙긴 묶음이라 접힌 줄을 펼쳐서 누른다.
        app.buttons.containing(NSPredicate(format: "label CONTAINS %@", "모두 챙겼어요")).firstMatch.tap()
        let skipped = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "건너뜀")).firstMatch
        XCTAssertTrue(skipped.waitForExistence(timeout: 3))
        skipped.tap()
        XCTAssertTrue(app.buttons["RecordSheetCancel"].waitForExistence(timeout: 3))
        app.buttons["RecordSheetCancel"].tap()
        XCTAssertTrue(app.staticTexts["건너뛰기를 취소할까요?"].waitForExistence(timeout: 3))
        app.buttons["건너뛰기 취소"].tap()

        XCTAssertTrue(app.staticTexts["기록을 취소했어요"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 3))
    }

    /// 시트가 올라오는 동안 누르면 빗나가서, 위치가 더 바뀌지 않을 때 누른다.
    @MainActor
    private func tapWhenSettled(_ element: XCUIElement) {
        XCTAssertTrue(element.waitForExistence(timeout: 3))
        var last = CGRect.null
        for _ in 0 ..< 20 where element.frame != last || !element.isHittable {
            last = element.frame
            RunLoop.current.run(until: Date().addingTimeInterval(0.2))
        }
        element.tap()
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

    @MainActor
    func testSheetRowsChipsAndKeyboard() {
        // [#22 AC-2, AC-5, AC-6, AC-25]
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "design"]
        app.launch()
        let row = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", "귀약 3방울")).firstMatch
        XCTAssertTrue(row.waitForExistence(timeout: 10))
        row.tap()

        let rows = ["DoseSheetGive", "DoseSheetSkip", "DoseSheetNudge"].map { app.buttons[$0] }
        XCTAssertTrue(rows[2].waitForExistence(timeout: 3))
        XCTAssertLessThan(rows[0].frame.minY, rows[1].frame.minY)
        XCTAssertLessThan(rows[1].frame.minY, rows[2].frame.minY)
        XCTAssertTrue(rows[0].label.contains("누른 시각으로 기록해요"))
        rows[1].tap()

        for text in ["이번 약을 건너뛸까요?", "건너뛰면 놓침으로 보지 않아요.", "0/200"] {
            XCTAssertTrue(app.staticTexts[text].waitForExistence(timeout: 3), text)
        }
        let chip = app.buttons["병원에서 쉬래요"]
        XCTAssertTrue(app.buttons["토해서 못 먹였어요"].exists)
        XCTAssertTrue(app.buttons["약이 떨어졌어요"].exists)
        chip.tap()
        let field = app.descendants(matching: .any).matching(NSPredicate(format: "value == %@", "병원에서 쉬래요")).firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 2), "칩의 글자가 입력이 된다")
        XCTAssertTrue(chip.isSelected)

        field.tap()
        field.typeText("!")
        XCTAssertFalse(chip.isSelected, "입력이 달라지면 선택이 풀린다")
        XCTAssertTrue(app.keyboards.firstMatch.waitForExistence(timeout: 3), "소프트 키보드")
        let confirm = app.buttons["SkipConfirm"]
        XCTAssertTrue(confirm.isHittable)
        XCTAssertLessThanOrEqual(confirm.frame.maxY, app.keyboards.firstMatch.frame.minY, "버튼이 키보드 위에 있다")
    }

    @MainActor
    func testNudgeSheetSends() {
        // [#29 AC-1, AC-4, AC-9, AC-15]
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "nudgeWaiting"]
        app.launch()
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))

        app.buttons.matching(NSPredicate(format: "label == %@", "잔소리")).element(boundBy: 1).tap()

        XCTAssertTrue(app.staticTexts["누구에게 보낼까요?"].waitForExistence(timeout: 3))
        XCTAssertTrue(app.buttons["2명에게 보내기"].waitForExistence(timeout: 3))
        let shot = XCTAttachment(screenshot: XCUIScreen.main.screenshot())
        shot.name = "C2-NudgeSheet"
        shot.lifetime = .keepAlways
        add(shot)
        app.buttons["NudgeSend"].tap()
        XCTAssertTrue(app.staticTexts["누나, 엄마에게 잔소리를 보냈어요"].waitForExistence(timeout: 3))
    }
}
