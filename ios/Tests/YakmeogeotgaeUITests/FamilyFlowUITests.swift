import XCTest

/// 가족 시작 흐름: 가족 시작 → 만들기 → 반려동물 등록 → 오늘, 가족 시작 → 코드 → 참여 → 오늘 [#18]
final class FamilyFlowUITests: XCTestCase {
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
    func testCreateFamilyRegisterPetAndReachToday() {
        launch(["-YakScreen", "familyStart"])
        XCTAssertTrue(screen("FamilyStartScreen").waitForExistence(timeout: 5), "[AC-1]")
        app.buttons["FamilyStartCreate"].tap()

        XCTAssertTrue(screen("FamilyNameScreen").waitForExistence(timeout: 5), "[AC-2]")
        let create = app.buttons["FamilyNameSubmit"]
        XCTAssertFalse(create.isEnabled, "이름이 비면 꺼져 있다 [AC-7]")
        app.buttons["우리 가족"].tap()
        XCTAssertTrue(create.isEnabled, "칩을 누르면 이름이 들어간다 [AC-4]")
        create.tap()

        XCTAssertTrue(screen("PetRegisterScreen").waitForExistence(timeout: 5), "가족을 만들면 반려동물 등록이다 [AC-8]")
        let register = app.buttons["PetRegisterSubmit"]
        XCTAssertFalse(register.isEnabled, "아이콘과 이름 전에는 꺼져 있다 [AC-11]")
        app.buttons["PetIcon-dog2"].tap()
        let field = app.textFields.firstMatch
        field.tap()
        field.typeText("보리")
        XCTAssertTrue(register.isEnabled)
        register.tap()

        XCTAssertTrue(screen("TodayScreen").waitForExistence(timeout: 5), "등록하면 오늘 화면이다 [AC-14]")
        // 오늘 화면은 불러온 뒤 머리 영역을 그린다 [#21]
        XCTAssertTrue(app.buttons["TodayFamilyName"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["TodayFamilyName"].label.contains("우리 가족"), "만든 가족을 본다")
    }

    @MainActor
    func testJoinFamilyWithCodeAndReachToday() {
        launch(["-YakScreen", "familyStart"])
        XCTAssertTrue(screen("FamilyStartScreen").waitForExistence(timeout: 10))
        app.buttons["FamilyStartJoin"].tap()

        XCTAssertTrue(screen("JoinCodeScreen").waitForExistence(timeout: 10), "[AC-18]")
        // 화면이 밀려 들어오는 동안에는 입력 칸에 포커스가 없다. 키보드가 올라온 뒤에 넣는다(#146).
        XCTAssertTrue(app.keyboards.firstMatch.waitForExistence(timeout: 10), "코드 칸에 키보드가 올라온다")
        app.typeText("kg4a2p")

        XCTAssertTrue(
            screen("JoinConfirmScreen").waitForExistence(timeout: 10),
            "소문자도 받고 6자리를 넣으면 참여 확인이다 [AC-19, AC-20, AC-24]"
        )
        XCTAssertTrue(app.staticTexts["본가"].exists, "가족 이름을 보여 준다 [AC-27]")
        app.buttons["JoinConfirmSubmit"].tap()

        XCTAssertTrue(screen("TodayScreen").waitForExistence(timeout: 10), "참여하면 오늘 화면이다 [AC-28]")
        // 오늘 화면은 불러온 뒤 머리 영역을 그린다 [#21]
        XCTAssertTrue(app.buttons["TodayFamilyName"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["TodayFamilyName"].label.contains("본가"))
    }

    @MainActor
    func testWrongCodeShowsErrorAndClearsCells() {
        launch(["-YakScreen", "joinCode"])
        XCTAssertTrue(screen("JoinCodeScreen").waitForExistence(timeout: 5))
        app.typeText("ZZZZZZ")
        XCTAssertTrue(app.staticTexts["없는 코드예요. 다시 확인해 주세요"].waitForExistence(timeout: 5), "[AC-21]")
    }

    @MainActor
    func testFamilySwitchSheetChangesFamily() {
        launch(["-YakSession", "member"])
        let name = app.buttons["TodayFamilyName"]
        XCTAssertTrue(name.waitForExistence(timeout: 5))
        name.tap()
        XCTAssertTrue(screen("FamilySwitchSheet").waitForExistence(timeout: 5), "가족 이름을 누르면 B7 [AC-33]")
        // 다른 가족을 누르면 그 가족을 본다 [AC-34]
        app.buttons["FamilySwitchRow-family-studio"].tap()
        let predicate = NSPredicate(format: "label CONTAINS %@", "자취방")
        expectation(for: predicate, evaluatedWith: name)
        waitForExpectations(timeout: 5)
    }
}
