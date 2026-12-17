import XCTest

/// 누른 푸시가 여는 화면 [#43 AC-4, AC-5, AC-6, AC-10]
final class PushUITests: XCTestCase {
    @MainActor
    private func launch(push: String, extra: [String] = []) -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member", "-YakScenario", "design", "-YakPush", push] + extra
        app.launch()
        return app
    }

    @MainActor
    func testNudgeOpensDoseMenu() {
        let app = launch(push: "type=NUDGE&familyId=family-kongine&doseId=dose-heart-2000")

        XCTAssertTrue(app.staticTexts["누른 시각으로 기록해요"].waitForExistence(timeout: 10))
    }

    @MainActor
    func testOtherFamilyPushSwitchesFamily() {
        let app = launch(push: "type=DOSE_GIVEN&familyId=family-studio")

        XCTAssertTrue(app.staticTexts["자취방"].waitForExistence(timeout: 10) || app.buttons["자취방"].exists)
    }

    @MainActor
    func testMissedPushScrollsToItsTime() {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone(identifier: "Asia/Seoul")
        formatter.dateFormat = "yyyy-MM-dd"
        let today = formatter.string(from: Date())
        let app = launch(
            push: "type=DOSE_MISSED&familyId=family-kongine&scheduledAt=\(today)T20:00:00",
            // 기본 글자 크기에서는 목록이 화면에 다 들어가 스크롤할 것이 없다
            extra: ["-UIPreferredContentSizeCategoryName", "UICTContentSizeCategoryAccessibilityXL"]
        )

        XCTAssertTrue(app.staticTexts["오후 8:00 · 지금"].waitForExistence(timeout: 10))
        let banner = app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "놓쳤어요")).firstMatch
        XCTAssertTrue(!banner.exists || !banner.isHittable)
    }
}
