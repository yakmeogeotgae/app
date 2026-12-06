import Foundation
import Security
import YakCore

/// Keychain을 읽거나 쓰지 못함. `status`는 Security의 `OSStatus`다.
struct KeychainError: Error, Equatable {
    let status: OSStatus
}

/// 서버 토큰을 Keychain에 둔다(ADR-0010, architecture.md 보안의 기본).
/// 첫 잠금 해제 뒤 이 기기에서만 읽고, 위젯·워치와 접근 그룹으로 나눠 쓴다.
struct KeychainStore: TokenStore {
    static let defaultService = "app.yakmeogeotgae.auth"
    private static let account = "tokens"

    let service: String
    /// nil이면 앱의 기본 접근 그룹을 쓴다(접근 그룹 설정이 없는 테스트 빌드).
    let accessGroup: String?

    init(service: String = Self.defaultService, accessGroup: String?) {
        self.service = service
        self.accessGroup = accessGroup
    }

    func load() throws -> AuthTokens? {
        var query = baseQuery()
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)
        if status == errSecItemNotFound {
            return nil
        }
        guard status == errSecSuccess, let data = item as? Data else { throw KeychainError(status: status) }
        return try JSONDecoder().decode(AuthTokens.self, from: data)
    }

    func save(_ tokens: AuthTokens) throws {
        let data = try JSONEncoder().encode(tokens)
        let attributes: [String: Any] = [
            kSecValueData as String: data,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        ]
        let updateStatus = SecItemUpdate(baseQuery() as CFDictionary, attributes as CFDictionary)
        if updateStatus == errSecSuccess {
            return
        }
        guard updateStatus == errSecItemNotFound else { throw KeychainError(status: updateStatus) }
        let addStatus = SecItemAdd(baseQuery().merging(attributes) { $1 } as CFDictionary, nil)
        guard addStatus == errSecSuccess else { throw KeychainError(status: addStatus) }
    }

    func clear() throws {
        let status = SecItemDelete(baseQuery() as CFDictionary)
        guard status == errSecSuccess || status == errSecItemNotFound else { throw KeychainError(status: status) }
    }

    /// 저장한 항목의 접근 속성. 테스트가 확인한다.
    func accessibility() throws -> String? {
        var query = baseQuery()
        query[kSecReturnAttributes as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne
        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)
        if status == errSecItemNotFound {
            return nil
        }
        guard status == errSecSuccess, let attributes = item as? [String: Any] else {
            throw KeychainError(status: status)
        }
        return attributes[kSecAttrAccessible as String] as? String
    }

    private func baseQuery() -> [String: Any] {
        var query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: Self.account,
            kSecUseDataProtectionKeychain as String: true,
        ]
        if let accessGroup {
            query[kSecAttrAccessGroup as String] = accessGroup
        }
        return query
    }
}
