import Foundation

/// 앱, 위젯, 워치가 함께 쓰는 저장소의 이름. 토큰은 Keychain 접근 그룹에, 설정은 App Group에 둔다.
public struct SharedContainer: Sendable, Equatable {
    public let appGroupID: String
    public let keychainAccessGroup: String

    public init(appGroupID: String, keychainAccessGroup: String) {
        self.appGroupID = appGroupID
        self.keychainAccessGroup = keychainAccessGroup
    }

    /// Info.plist의 `YakAppGroupID`, `YakKeychainAccessGroup`을 읽는다. 둘 중 하나라도 없거나 비었으면 nil이다.
    public init?(infoDictionary: [String: Any]) {
        guard let appGroupID = infoDictionary["YakAppGroupID"] as? String,
              let keychainAccessGroup = infoDictionary["YakKeychainAccessGroup"] as? String,
              !appGroupID.isEmpty, !keychainAccessGroup.isEmpty
        else { return nil }
        self.init(appGroupID: appGroupID, keychainAccessGroup: keychainAccessGroup)
    }
}
