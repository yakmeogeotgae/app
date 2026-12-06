import XCTest

/// 가족 화면의 오류, 잠금, 다이얼로그 상태를 찍는다(디자인 리뷰용) [#18 AC-3, AC-5, AC-6, AC-11, AC-15, AC-21, AC-23, AC-25, AC-26]
/// `TEST_RUNNER_YAK_SHOT_DIR`을 주고 돌릴 때만 찍는다. 없으면 건너뛴다. 동작 확인은 FamilyFlowUITests와 뷰모델 테스트가 한다.
final class FamilyStateShotsUITests: XCTestCase {
    private var app: XCUIApplication!
    private var directory: URL!

    override func setUp() async throws {
        continueAfterFailure = false
        guard let path = ProcessInfo.processInfo.environment["YAK_SHOT_DIR"] else {
            throw XCTSkip("YAK_SHOT_DIR이 없으면 찍지 않는다")
        }
        directory = URL(fileURLWithPath: path)
        app = await XCUIApplication()
    }

    @MainActor
    private func launch(_ arguments: [String]) {
        app.launchArguments = arguments
        app.launch()
    }

    /// `text`가 화면에 나온 뒤, 흔들림(M12)과 전환이 끝나 화면이 멈추면 찍는다.
    /// 고정 시간으로 기다리지 않고, 연달아 찍은 두 장이 같아질 때까지 찍는다(최대 20장).
    @MainActor
    private func shoot(_ name: String, after text: String? = nil) throws {
        if let text {
            XCTAssertTrue(app.staticTexts[text].waitForExistence(timeout: 5), text)
        }
        var previous = XCUIScreen.main.screenshot().pngRepresentation
        for _ in 0 ..< 20 {
            let current = XCUIScreen.main.screenshot().pngRepresentation
            if current == previous {
                break
            }
            previous = current
        }
        try previous.write(to: directory.appendingPathComponent("ios-\(name)-light.png"))
    }

    @MainActor
    func testFamilyNameStates() throws {
        launch(["-YakScreen", "familyName"])
        XCTAssertTrue(app.textFields.firstMatch.waitForExistence(timeout: 5))
        try shoot("B4-FamilyName-empty")

        let field = app.textFields.firstMatch
        field.tap()
        field.typeText("콩이네!")
        try shoot("B4-FamilyName-invalid")

        field.typeText(XCUIKeyboardKey.delete.rawValue + String(repeating: "가", count: 28))
        try shoot("B4-FamilyName-toolong", after: "30자까지 쓸 수 있어요")
    }

    @MainActor
    func testSaveFailureDialog() throws {
        launch(["-YakScreen", "familyName", "-YakFillSample", "YES", "-YakFail", "YES"])
        let submit = app.buttons["FamilyNameSubmit"]
        XCTAssertTrue(submit.waitForExistence(timeout: 5))
        submit.tap()
        try shoot("B4-FamilyName-savefailed", after: "저장하지 못했어요")
    }

    @MainActor
    func testPetRegisterStates() throws {
        launch(["-YakScreen", "petRegister"])
        XCTAssertTrue(app.buttons["PetRegisterSubmit"].waitForExistence(timeout: 5))
        try shoot("B3-PetRegister-empty")

        app.buttons["PetIcon-dog1"].tap()
        let field = app.textFields.firstMatch
        field.tap()
        field.typeText("콩이")
        app.buttons["PetRegisterSubmit"].tap()
        try shoot("B3-PetRegister-duplicate", after: "콩이네에 이미 콩이가 있어요")
    }

    @MainActor
    func testJoinCodeStates() throws {
        launch(["-YakScreen", "joinCode"])
        XCTAssertTrue(app.descendants(matching: .any)["JoinCodeScreen"].waitForExistence(timeout: 5))
        app.typeText("ZZZZZZ")
        try shoot("B2-JoinCode-invalid", after: "없는 코드예요. 다시 확인해 주세요")

        for _ in 0 ..< 4 {
            app.typeText("ZZZZZZ")
        }
        try shoot("B2-JoinCode-locked", after: "코드를 5번 틀려서 10분 동안 입력을 막았어요")
    }

    @MainActor
    func testAlreadyJoinedDialog() throws {
        launch(["-YakScreen", "joinCode"])
        XCTAssertTrue(app.descendants(matching: .any)["JoinCodeScreen"].waitForExistence(timeout: 5))
        app.typeText("K7Q2MX")
        try shoot("B2-JoinCode-alreadyjoined", after: "이미 참여한 가족이에요")
    }
}
