import XCTest

/// 빈 상태의 버튼이 여는 화면과 오프라인 상황의 흐름(#37)
final class AlertsUITests: XCTestCase {
    @MainActor
    private func launch(_ arguments: [String]) -> XCUIApplication {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member"] + arguments
        app.launch()
        return app
    }

    @MainActor
    func testEmptyTodayOpensPetRegisterThenAddMedication() {
        // [#37 AC-9, AC-10] 반려동물이 없는 콩이네의 오늘에서 등록하고, 이어서 약 등록을 연다.
        let app = launch(["-YakScreen", "familyNew"])
        XCTAssertTrue(app.buttons["오늘"].waitForExistence(timeout: 10))
        app.buttons["오늘"].tap()

        let register = app.buttons["반려동물 등록하기"]
        XCTAssertTrue(register.waitForExistence(timeout: 5))
        register.tap()
        let submit = app.buttons["PetRegisterSubmit"]
        XCTAssertTrue(submit.waitForExistence(timeout: 5), "가족 탭의 반려동물 등록이 열린다")

        app.textFields.firstMatch.tap()
        app.textFields.firstMatch.typeText("Kong")
        app.buttons["PetIcon-dog1"].tap()
        submit.tap()
        XCTAssertTrue(app.buttons["오늘"].waitForExistence(timeout: 5))
        app.buttons["오늘"].tap()

        let add = app.buttons["약 등록하기"]
        XCTAssertTrue(add.waitForExistence(timeout: 5), "돌아오면 다시 불러와 약 등록을 안내한다")
        add.tap()
        XCTAssertTrue(
            app.descendants(matching: .any)["AddMedicationScreen"].waitForExistence(timeout: 5),
            "약 탭의 약 등록이 열린다"
        )
    }

    @MainActor
    func testOfflineShowsBannerAndDisablesGive() {
        // [#37 AC-1, AC-12]
        let app = launch(["-YakScenario", "design", "-YakSituation", "offline"])

        XCTAssertTrue(app.descendants(matching: .any)["OfflineBanner"].waitForExistence(timeout: 10))
        let give = app.buttons.matching(NSPredicate(format: "label == %@", "먹였어요")).firstMatch
        XCTAssertTrue(give.waitForExistence(timeout: 5))
        XCTAssertFalse(give.isEnabled)

        // 복용 시트의 버튼도 꺼진다
        app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "심장약")).firstMatch.tap()
        let sheetGive = app.buttons["DoseSheetGive"]
        XCTAssertTrue(sheetGive.waitForExistence(timeout: 5))
        XCTAssertFalse(sheetGive.isEnabled)
    }
}
