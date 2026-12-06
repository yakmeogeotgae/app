import XCTest

/// 하단 탭 바의 동작과 접근성 [#11 AC-2~5]
final class TabBarUITests: XCTestCase {
    private var app: XCUIApplication!

    override func setUp() async throws {
        continueAfterFailure = false
        app = await Self.launchSignedIn()
    }

    /// 로그인한 회원(콩이네)으로 연다 [#17]
    @MainActor
    private static func launchSignedIn() -> XCUIApplication {
        let app = XCUIApplication()
        app.launchArguments = ["-YakSession", "member"]
        app.launch()
        return app
    }

    @MainActor
    private func tab(_ title: String) -> XCUIElement {
        app.buttons[title]
    }

    @MainActor
    private func screen(_ identifier: String) -> XCUIElement {
        app.otherElements[identifier]
    }

    @MainActor
    func testLaunchShowsFourTabsInOrderWithTodaySelected() {
        let titles = ["오늘", "약", "기록", "가족"]
        let tabs = titles.map(tab)

        for item in tabs {
            XCTAssertTrue(item.waitForExistence(timeout: 5), "\(item) 탭이 없다")
        }
        let xs = tabs.map(\.frame.midX)
        XCTAssertEqual(xs, xs.sorted(), "탭 순서가 오늘, 약, 기록, 가족이 아니다")
        XCTAssertTrue(tab("오늘").isSelected)
        XCTAssertFalse(tab("약").isSelected)
        XCTAssertFalse(tab("기록").isSelected)
        XCTAssertFalse(tab("가족").isSelected)
        XCTAssertTrue(screen("TodayScreen").exists)
    }

    @MainActor
    func testTappingTabSelectsItAndShowsItsScreen() {
        let cases = [
            ("약", "MedicationListScreen"),
            ("기록", "HistoryScreen"),
            ("가족", "FamilyScreen"),
            ("오늘", "TodayScreen"),
        ]
        let allScreens = cases.map(\.1)

        for (title, identifier) in cases {
            tab(title).tap()

            XCTAssertTrue(tab(title).isSelected, "\(title) 탭이 켜지지 않았다")
            for other in cases.map(\.0) where other != title {
                XCTAssertFalse(tab(other).isSelected, "\(other) 탭이 켜진 채다")
            }
            XCTAssertTrue(screen(identifier).exists, "\(identifier)가 보이지 않는다")
            for other in allScreens where other != identifier {
                XCTAssertFalse(screen(other).exists, "\(other)가 함께 보인다")
            }
        }
    }

    @MainActor
    func testTappingSelectedTabKeepsIt() {
        XCTAssertTrue(tab("오늘").waitForExistence(timeout: 5))

        tab("오늘").tap()

        XCTAssertTrue(tab("오늘").isSelected)
        XCTAssertTrue(screen("TodayScreen").exists)
    }

    @MainActor
    func testEachTabIsAtLeast44Points() {
        for title in ["오늘", "약", "기록", "가족"] {
            let frame = tab(title).frame

            XCTAssertGreaterThanOrEqual(frame.width, 44, "\(title) 탭의 너비")
            XCTAssertGreaterThanOrEqual(frame.height, 44, "\(title) 탭의 높이")
        }
    }
}
