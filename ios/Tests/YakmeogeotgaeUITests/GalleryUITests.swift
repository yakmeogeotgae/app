import XCTest

/// 부품 갤러리와 부품의 동작 [#12]
final class GalleryUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() async throws {
        continueAfterFailure = false
        app = await XCUIApplication()
    }

    @MainActor
    private func launch(page: String? = nil) {
        // 로그인한 회원으로 탭 화면부터 연다 [#17]
        app.launchArguments = ["-YakSession", "member"]
        if let page {
            app.launchArguments += ["-gallery", page]
        }
        app.launch()
    }

    /// 갤러리 안의 요소. 갤러리 뒤의 오늘 화면에도 같은 이름의 버튼이 있다 [#21]
    @MainActor
    private var gallery: XCUIElement {
        app.otherElements["ComponentGallery"]
    }

    @MainActor
    private var lastEvent: String {
        app.staticTexts["GalleryLastEvent"].label
    }

    @MainActor
    func testLongPressingFamilyTopTrailingOpensGalleryAndCloseReturns() {
        // [#12 AC-1]
        launch()
        app.buttons["가족"].tap()
        let entry = app.otherElements["FamilySettings"].exists ? app.otherElements["FamilySettings"] : app
            .buttons["FamilySettings"]
        XCTAssertTrue(entry.waitForExistence(timeout: 5))

        entry.press(forDuration: 1)

        XCTAssertTrue(app.staticTexts["부품 갤러리"].waitForExistence(timeout: 5))
        app.buttons["닫기"].tap()
        XCTAssertTrue(app.otherElements["FamilyScreen"].waitForExistence(timeout: 5))
        XCTAssertFalse(app.staticTexts["부품 갤러리"].exists)
    }

    @MainActor
    func testDoseRowCallsOnlyTheTappedActionAndHidesActionsForClosedStates() {
        // [#12 AC-6]
        launch(page: "DoseRow")
        let give = gallery.buttons.matching(identifier: "먹였어요")
        XCTAssertTrue(give.firstMatch.waitForExistence(timeout: 5))
        XCTAssertEqual(give.count, 3, "먹였어요는 ready, due, miss에만 있다")
        XCTAssertEqual(gallery.buttons.matching(identifier: "잔소리").count, 2, "잔소리는 due, miss에만 있다")

        give.element(boundBy: 0).tap()
        XCTAssertEqual(lastEvent, "ready give")

        gallery.buttons.matching(identifier: "잔소리").element(boundBy: 0).tap()
        XCTAssertEqual(lastEvent, "due nudge")

        // miss와 closed가 같은 문장(놓침)이고 miss가 먼저다.
        gallery.buttons.matching(identifier: "심장약 0.5정, 콩이, 오후 8:00, 놓침").element(boundBy: 0).tap()
        XCTAssertEqual(lastEvent, "miss tap")
    }

    @MainActor
    func testDoseRowReadsOneSentenceWithStatus() {
        // [#12 AC-8]
        launch(page: "DoseRow")
        XCTAssertTrue(app.buttons["심장약 0.5정, 콩이, 오후 8:00, 오후 9:00부터 기록할 수 있어요"].waitForExistence(timeout: 5))
        XCTAssertTrue(app.buttons["심장약 0.5정, 콩이, 오후 8:00, 먹임, 누나, 오후 8:09"].exists)
        XCTAssertTrue(app.buttons["심장약 0.5정, 콩이, 오후 8:00, 건너뜀, 누나, 오후 8:09, 병원에서 쉬래요"].exists)
        for button in gallery.buttons.matching(identifier: "먹였어요").allElementsBoundByIndex {
            XCTAssertGreaterThanOrEqual(button.frame.height.rounded(), 44)
        }
        let nudge = gallery.buttons.matching(identifier: "잔소리").firstMatch
        XCTAssertGreaterThanOrEqual(nudge.frame.width.rounded(), 44)
        XCTAssertGreaterThanOrEqual(nudge.frame.height.rounded(), 44)
    }

    @MainActor
    func testDoneFoldExpandsAndCollapses() {
        // [#12 AC-9]
        launch(page: "Today")
        let fold = gallery.buttons.containing(NSPredicate(format: "label CONTAINS '3개 모두 챙겼어요'")).firstMatch
        XCTAssertTrue(fold.waitForExistence(timeout: 5))
        XCTAssertEqual(fold.value as? String, "펼치기")
        let doneRow = gallery.buttons["심장약 0.5정, 콩이, 오후 8:00, 먹임, 누나, 오전 8:02"]
        XCTAssertFalse(doneRow.exists)

        fold.tap()

        XCTAssertTrue(doneRow.waitForExistence(timeout: 2))
        XCTAssertEqual(fold.value as? String, "접기")
        fold.tap()
        XCTAssertTrue(doneRow.waitForNonExistence(timeout: 2))
    }

    @MainActor
    func testChoiceChipBecomesSelected() {
        // [#12 AC-11]
        launch(page: "Status")
        let chip = app.buttons["GalleryChip0"]
        XCTAssertTrue(chip.waitForExistence(timeout: 5))
        XCTAssertFalse(chip.isSelected)
        XCTAssertTrue(app.buttons["GalleryChip1"].isSelected)

        chip.tap()

        XCTAssertTrue(chip.isSelected)
        XCTAssertFalse(app.buttons["GalleryChip1"].isSelected)
    }

    @MainActor
    func testSegmentedMovesSelection() {
        // [#12 AC-11]
        launch(page: "Status")
        let daily = app.buttons["Segmented-매일"]
        let weekdays = app.buttons["Segmented-요일마다"]
        XCTAssertTrue(weekdays.waitForExistence(timeout: 5))
        XCTAssertTrue(daily.isSelected)
        XCTAssertFalse(weekdays.isSelected)

        weekdays.tap()

        XCTAssertTrue(weekdays.isSelected)
        XCTAssertFalse(daily.isSelected)
    }

    @MainActor
    func testSheetOpens() {
        // [#12 AC-16]
        launch(page: "Frames")
        app.buttons["시트 열기"].tap()
        XCTAssertTrue(app.staticTexts["이번 약을 건너뛸까요?"].waitForExistence(timeout: 5))
        app.buttons["건너뛰기"].tap()
        XCTAssertTrue(app.staticTexts["이번 약을 건너뛸까요?"].waitForNonExistence(timeout: 5))
    }

    @MainActor
    func testSheetClosesByDraggingDown() {
        // [#12 AC-16] 아래로 끌면 닫힌다
        launch(page: "Frames")
        app.buttons["시트 열기"].tap()
        let title = app.staticTexts["이번 약을 건너뛸까요?"]
        XCTAssertTrue(title.waitForExistence(timeout: 5))

        let start = title.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.5))
        start.press(forDuration: 0.1, thenDragTo: start.withOffset(CGVector(dx: 0, dy: 400)))

        XCTAssertTrue(title.waitForNonExistence(timeout: 5))
    }

    @MainActor
    func testDialogStaysWhenTappingOutsideAndClosesWithButton() {
        // [#12 AC-17]
        launch(page: "Dialogs")
        app.buttons["다이얼로그 열기"].tap()
        let dialog = app.descendants(matching: .any).matching(identifier: "AppDialog").firstMatch
        XCTAssertTrue(dialog.waitForExistence(timeout: 5))

        // 카드 아래의 빈 곳(어둡게 가린 면)을 누른다. 상태 막대는 앱에 닿지 않을 수 있어 피한다.
        app.coordinate(withNormalizedOffset: CGVector(dx: 0.5, dy: 0.85)).tap()

        XCTAssertTrue(dialog.exists, "바깥을 눌러도 닫히지 않는다")
        dialog.buttons["기록 취소"].tap()
        XCTAssertTrue(dialog.waitForNonExistence(timeout: 5))
        XCTAssertEqual(lastEvent, "confirm")
    }

    @MainActor
    func testToastActionRunsAndDismisses() {
        // [#12 AC-19]
        launch(page: "Toasts")
        app.buttons["되돌리기 토스트"].tap()
        let toast = app.otherElements["AppToast"]
        XCTAssertTrue(toast.waitForExistence(timeout: 5))

        toast.buttons["되돌리기"].tap()

        XCTAssertTrue(toast.waitForNonExistence(timeout: 5))
        XCTAssertEqual(app.staticTexts["GalleryUndoCount"].label, "undo 1")
    }
}
