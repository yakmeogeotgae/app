import Foundation
import Testing
import UIKit
import YakCore
import YakDesign
@testable import Yakmeogeotgae

struct AppSetupTests {
    @Test("홈 화면에 보이는 앱 이름은 약먹었개다 [#11 AC-1]")
    func displayName() {
        let name = Bundle.main.object(forInfoDictionaryKey: "CFBundleDisplayName") as? String

        #expect(name == "약먹었개")
    }

    @Test("Pretendard 글꼴이 앱에 등록되어 있다 [#11 AC-7]", arguments: [
        "Pretendard-Medium", "Pretendard-SemiBold", "Pretendard-Bold", "Pretendard-ExtraBold",
    ])
    func fontIsRegistered(name: String) {
        #expect(UIFont(name: name, size: 11) != nil)
    }

    @Test("앱의 Info.plist에서 App Group과 Keychain 접근 그룹을 읽는다 [#11 AC-8]")
    func sharedContainerFromInfoPlist() throws {
        let info = try #require(Bundle.main.infoDictionary)

        let container = try #require(SharedContainer(infoDictionary: info))

        #expect(container.appGroupID == "group.app.yakmeogeotgae")
        #expect(container.keychainAccessGroup.hasSuffix("app.yakmeogeotgae.shared"))
    }
}

struct AppTabTests {
    @Test("탭은 왼쪽부터 오늘, 약, 기록, 가족이다 [#11 AC-2]")
    func titlesInOrder() {
        #expect(AppTab.items.map(\.title) == ["오늘", "약", "기록", "가족"])
    }

    @Test("탭 아이콘은 clock, pill, cal, users다 [#11 AC-2]")
    func iconsInOrder() {
        #expect(AppTab.items.map(\.icon) == [.clock, .pill, .cal, .users])
    }
}
