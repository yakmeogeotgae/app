import Testing
@testable import YakCore

struct SharedContainerTests {
    @Test("Info.plist에 App Group과 Keychain 접근 그룹이 있으면 둘 다 읽는다 [#11 AC-8]")
    func readsBothNames() {
        let info: [String: Any] = [
            "YakAppGroupID": "group.app.yakmeogeotgae",
            "YakKeychainAccessGroup": "ABCDE12345.app.yakmeogeotgae.shared",
        ]

        let container = SharedContainer(infoDictionary: info)

        #expect(container == SharedContainer(
            appGroupID: "group.app.yakmeogeotgae",
            keychainAccessGroup: "ABCDE12345.app.yakmeogeotgae.shared"
        ))
    }

    @Test("App Group 이름이 없으면 읽기에 실패한다 [#11 AC-8]")
    func failsWithoutAppGroup() {
        let info: [String: Any] = ["YakKeychainAccessGroup": "ABCDE12345.app.yakmeogeotgae.shared"]

        #expect(SharedContainer(infoDictionary: info) == nil)
    }

    @Test("Keychain 접근 그룹이 없으면 읽기에 실패한다 [#11 AC-8]")
    func failsWithoutKeychainGroup() {
        let info: [String: Any] = ["YakAppGroupID": "group.app.yakmeogeotgae"]

        #expect(SharedContainer(infoDictionary: info) == nil)
    }

    @Test("값이 빈 문자열이면 읽기에 실패한다 [#11 AC-8]", arguments: [
        ["YakAppGroupID": "", "YakKeychainAccessGroup": "ABCDE12345.app.yakmeogeotgae.shared"],
        ["YakAppGroupID": "group.app.yakmeogeotgae", "YakKeychainAccessGroup": ""],
    ])
    func failsWithEmptyValue(info: [String: String]) {
        #expect(SharedContainer(infoDictionary: info) == nil)
    }

    @Test("값이 문자열이 아니면 읽기에 실패한다 [#11 AC-8]")
    func failsWithNonString() {
        let info: [String: Any] = ["YakAppGroupID": 1, "YakKeychainAccessGroup": "ABCDE12345.app.yakmeogeotgae.shared"]

        #expect(SharedContainer(infoDictionary: info) == nil)
    }
}
