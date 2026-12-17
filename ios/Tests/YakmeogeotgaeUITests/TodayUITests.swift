import XCTest

/// 오늘 화면의 먹였어요와 되돌리기 [#21 AC-11, AC-12, AC-14]
final class TodayUITests: XCTestCase {
    /// 되돌리기 토스트는 5초다. 느린 CI에서는 그 안에 누르지 못해 `-YakHoldToast`로 붙든다(#146).
    @MainActor
    func testGiveThenUndo() {
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "design", "-YakHoldToast", "YES"]
        app.launch()

        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        // 오후 7:00(놓침)과 오후 8:00(지금)에 먹였어요가 있다. 첫 번째는 놓친 약이다.
        let give = app.buttons.matching(NSPredicate(format: "label == %@", "먹였어요")).firstMatch
        XCTAssertTrue(give.waitForExistence(timeout: 10))
        give.tap()

        XCTAssertTrue(app.staticTexts["오후 7:00 약을 늦게 기록했어요"].waitForExistence(timeout: 10), "늦은 기록 토스트")
        XCTAssertTrue(app.staticTexts["오늘 4/6"].exists, "누른 즉시 수가 바뀐다")

        app.buttons["되돌리기"].tap()

        XCTAssertTrue(app.staticTexts["기록을 취소했어요"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10), "수가 되돌아간다")
    }

    @MainActor
    func testSwitchingFamilyDropsPreviousToast() {
        // [#21 AC-28] 먹였어요 뒤 다른 가족으로 바꾸면 앞 가족의 되돌리기 토스트가 남지 않는다.
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "design", "-YakHoldToast", "YES"]
        app.launch()
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        app.buttons.matching(NSPredicate(format: "label == %@", "먹였어요")).element(boundBy: 1).tap()
        XCTAssertTrue(app.buttons["되돌리기"].waitForExistence(timeout: 10))

        app.buttons["TodayFamilyName"].tap()
        app.buttons["FamilySwitchRow-family-studio"].tap()

        XCTAssertTrue(app.staticTexts["오늘은 먹일 약이 없어요"].waitForExistence(timeout: 10), "새 가족의 화면")
        XCTAssertFalse(app.buttons["되돌리기"].exists, "앞 가족의 토스트가 없다")
    }

    @MainActor
    func testToastResultArrivesOnOtherTab() {
        // [#21 AC-14] 먹였어요 뒤 다른 탭에서 되돌리기를 눌러도 취소 토스트가 나온다.
        continueAfterFailure = false
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "design", "-YakHoldToast", "YES"]
        app.launch()
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        app.buttons.matching(NSPredicate(format: "label == %@", "먹였어요")).element(boundBy: 1).tap()
        XCTAssertTrue(app.buttons["되돌리기"].waitForExistence(timeout: 10))

        app.buttons["가족"].tap()
        app.buttons["되돌리기"].tap()

        XCTAssertTrue(app.staticTexts["기록을 취소했어요"].waitForExistence(timeout: 10))
    }
}

/// 오늘 화면의 상태를 찍는다(디자인 리뷰용). `YAK_SHOT_DIR`, `YAK_SHOT_MODE`(light, dark, large)를 주고 돌릴 때만 찍는다.
/// 모드의 모양과 글자 크기는 돌리기 전에 시뮬레이터에 맞춘다. 동작 확인은 TodayUITests와 뷰모델 테스트가 한다.
final class TodayShotsUITests: XCTestCase {
    private var app: XCUIApplication!
    private var directory: URL!
    private var mode: String!

    override func setUp() async throws {
        let environment = ProcessInfo.processInfo.environment
        guard let path = environment["YAK_SHOT_DIR"], let mode = environment["YAK_SHOT_MODE"] else {
            throw XCTSkip("YAK_SHOT_DIR, YAK_SHOT_MODE가 없으면 찍지 않는다")
        }
        continueAfterFailure = false
        directory = URL(fileURLWithPath: path)
        self.mode = mode
        app = await XCUIApplication()
    }

    /// 모드를 테스트 안에서 정한다. 시뮬레이터 설정은 xcodebuild 테스트에 닿지 않는다(디자인 리뷰 #21).
    @MainActor
    private func launch(_ arguments: [String]) {
        XCUIDevice.shared.appearance = mode == "dark" ? .dark : .light
        let category = ["large": "UICTContentSizeCategoryXXL", "ax": "UICTContentSizeCategoryAccessibilityXXXL"][mode]
        let size = category.map { ["-UIPreferredContentSizeCategoryName", $0] } ?? []
        app.launchArguments = ["-YakSession", "member"] + arguments + size
        app.launch()
    }

    /// 화면이 멈추면 찍는다. 고정 시간으로 기다리지 않고, 연달아 찍은 두 장이 같아질 때까지 찍는다(최대 20장).
    @MainActor
    private func shoot(_ name: String) throws {
        var previous = XCUIScreen.main.screenshot().pngRepresentation
        for _ in 0 ..< 20 {
            let current = XCUIScreen.main.screenshot().pngRepresentation
            if current == previous {
                break
            }
            previous = current
        }
        try previous.write(to: directory.appendingPathComponent("ios-\(name)-\(mode!).png"))
    }

    @MainActor
    private var giveButtons: XCUIElementQuery {
        app.buttons.matching(NSPredicate(format: "label == %@", "먹였어요"))
    }

    /// 먹였어요 직후(H2-DoseDone): 오후 8:00 심장약
    @MainActor
    func testDoseDone() throws {
        launch(["-YakScenario", "design"])
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        giveButtons.element(boundBy: 1).tap()
        XCTAssertTrue(app.staticTexts["콩이 심장약을 먹였어요. 가족에게 알렸어요"].waitForExistence(timeout: 3))
        try shoot("H2-DoseDone")
    }

    /// 놓친 약의 늦은 기록 토스트(AC-12)
    @MainActor
    func testLateRecord() throws {
        launch(["-YakScenario", "design"])
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        giveButtons.element(boundBy: 0).tap()
        XCTAssertTrue(app.staticTexts["오후 7:00 약을 늦게 기록했어요"].waitForExistence(timeout: 3))
        try shoot("Today-late")
    }

    /// 펼친 접힌 줄(AC-7)
    @MainActor
    func testFoldExpanded() throws {
        launch(["-YakScenario", "design"])
        let fold = app.buttons.containing(NSPredicate(format: "label CONTAINS '3개 모두 챙겼어요'")).firstMatch
        XCTAssertTrue(fold.waitForExistence(timeout: 10))
        fold.tap()
        XCTAssertTrue(app.staticTexts["접기"].waitForExistence(timeout: 3))
        try shoot("Today-foldOpen")
    }

    /// 약이 없는 가족의 빈 상태(AC-26): 자취방으로 바꾼다
    @MainActor
    func testEmpty() throws {
        launch(["-YakScenario", "design"])
        let name = app.buttons["TodayFamilyName"]
        XCTAssertTrue(name.waitForExistence(timeout: 10))
        name.tap()
        app.buttons["FamilySwitchRow-family-studio"].tap()
        XCTAssertTrue(app.staticTexts["오늘은 먹일 약이 없어요"].waitForExistence(timeout: 5))
        try shoot("Today-empty")
    }

    @MainActor
    private func row(_ prefix: String) -> XCUIElement {
        app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@", prefix)).firstMatch
    }

    /// 복용 시트(R0)와 건너뛰기 시트(R2)
    @MainActor
    func testDoseSheets() throws {
        launch(["-YakScenario", "design"])
        XCTAssertTrue(row("귀약 3방울").waitForExistence(timeout: 10))
        row("귀약 3방울").tap()
        XCTAssertTrue(app.buttons["DoseSheetSkip"].waitForExistence(timeout: 3))
        try shoot("R0-DoseActions")

        app.buttons["DoseSheetSkip"].tap()
        app.buttons["병원에서 쉬래요"].tap()
        try shoot("R2-Skip")

        app.buttons["SkipConfirm"].tap()
        XCTAssertTrue(app.staticTexts["건너뛰었어요"].waitForExistence(timeout: 3))
        try shoot("Today-skipped")
    }

    /// 아직 기록할 수 없는 시트, 200자를 넘긴 사유(키보드), 건너뜀 줄과 그 기록 시트, 취소 확인
    @MainActor
    func testSkipStates() throws {
        launch(["-YakScenario", "design"])
        XCTAssertTrue(row("신장 영양제").waitForExistence(timeout: 10))
        row("신장 영양제").tap()
        XCTAssertTrue(app.buttons["DoseSheetSkip"].waitForExistence(timeout: 3))
        try shoot("Sheet-wait")

        app.buttons["DoseSheetSkip"].tap()
        let chip = app.buttons["병원에서 쉬래요"]
        XCTAssertTrue(chip.waitForExistence(timeout: 3))
        chip.tap()
        let field = app.descendants(matching: .any).matching(NSPredicate(format: "value == %@", "병원에서 쉬래요")).firstMatch
        field.tap()
        field.typeText(String(repeating: " 오늘은 쉬어요", count: 30))
        try shoot("R2-tooLong")
        app.buttons["SkipCancel"].tap()

        row("심장약 0.5정, 콩이").tap()
        XCTAssertTrue(app.buttons["DoseSheetSkip"].waitForExistence(timeout: 3))
        app.buttons["DoseSheetSkip"].tap()
        XCTAssertTrue(chip.waitForExistence(timeout: 3))
        chip.tap()
        app.buttons["SkipConfirm"].tap()
        let fold = app.buttons.containing(NSPredicate(format: "label CONTAINS %@", "모두 챙겼어요")).firstMatch
        XCTAssertTrue(fold.waitForExistence(timeout: 3))
        fold.tap()
        let skipped = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "건너뜀")).firstMatch
        XCTAssertTrue(skipped.waitForExistence(timeout: 3))
        // 토스트가 사라지고 건너뜀 줄이 보이게 올린 뒤 찍는다.
        XCTAssertTrue(app.staticTexts["건너뛰었어요"].waitForNonExistence(timeout: 5))
        app.swipeUp()
        try shoot("Today-skippedRow")

        skipped.tap()
        XCTAssertTrue(app.buttons["RecordSheetCancel"].waitForExistence(timeout: 3))
        try shoot("Record-skipped")
        app.buttons["RecordSheetCancel"].tap()
        XCTAssertTrue(app.staticTexts["건너뛰기를 취소할까요?"].waitForExistence(timeout: 3))
        try shoot("Record-cancelSkipDialog")
    }

    /// 놓침 시각이 지난 먹임의 취소 확인
    @MainActor
    func testCancelMissed() throws {
        launch(["-YakScenario", "design"])
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        giveButtons.element(boundBy: 0).tap()
        XCTAssertTrue(app.staticTexts["오후 7:00 약을 늦게 기록했어요"].waitForExistence(timeout: 3))
        let fold = app.buttons.containing(NSPredicate(format: "label CONTAINS %@", "모두 챙겼어요")).firstMatch
        if !row("귀약 3방울").exists {
            fold.tap()
        }
        row("귀약 3방울").tap()
        app.buttons["RecordSheetCancel"].tap()
        XCTAssertTrue(app.staticTexts["취소하면 놓침이 돼요"].waitForExistence(timeout: 3))
        try shoot("Record-cancelMissedDialog")
    }

    /// 내 기록 시트와 취소 다이얼로그, 남의 기록 시트
    @MainActor
    func testRecordSheets() throws {
        launch(["-YakScenario", "design"])
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        giveButtons.element(boundBy: 1).tap()
        XCTAssertTrue(app.buttons["되돌리기"].waitForExistence(timeout: 3))
        row("심장약 0.5정, 콩이").tap()
        XCTAssertTrue(app.buttons["RecordSheetCancel"].waitForExistence(timeout: 3))
        try shoot("Record-mine")

        app.buttons["RecordSheetCancel"].tap()
        XCTAssertTrue(app.staticTexts["기록을 취소할까요?"].waitForExistence(timeout: 3))
        try shoot("Record-cancelDialog")
        app.buttons["그만두기"].tap()

        app.buttons.containing(NSPredicate(format: "label CONTAINS '모두 챙겼어요'")).firstMatch.tap()
        row("관절").tap()
        XCTAssertTrue(app.staticTexts["RecordSheetOthers"].waitForExistence(timeout: 3))
        try shoot("Record-others")
    }

    /// 동시 기록(App-6)
    @MainActor
    func testConflictGiven() throws {
        try conflict("conflictGiven", title: "이미 누나가 기록했어요", name: "App-6-AlreadyGiven")
    }

    @MainActor
    func testConflictSkipped() throws {
        try conflict("conflictSkipped", title: "이미 누나가 건너뛰었어요", name: "App-6-AlreadySkipped")
    }

    @MainActor
    private func conflict(_ scenario: String, title: String, name: String) throws {
        launch(["-YakScenario", scenario])
        XCTAssertTrue(app.staticTexts["오늘 3/6"].waitForExistence(timeout: 10))
        giveButtons.element(boundBy: 1).tap()
        XCTAssertTrue(app.staticTexts[title].waitForExistence(timeout: 3))
        try shoot(name)
    }
}
