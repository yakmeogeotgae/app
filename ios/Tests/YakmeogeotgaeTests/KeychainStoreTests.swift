import Foundation
import Security
import Testing
import YakCore
@testable import Yakmeogeotgae

@Suite(.serialized)
struct KeychainStoreTests {
    private let tokens = AuthTokens(accessToken: "test-access", refreshToken: "test-refresh")

    /// 앱이 쓰는 저장소와 섞이지 않게 테스트마다 다른 이름을 쓴다.
    private func makeStore() -> KeychainStore {
        let container = SharedContainer(infoDictionary: Bundle.main.infoDictionary ?? [:])
        return KeychainStore(service: "test.\(UUID().uuidString)", accessGroup: container?.keychainAccessGroup)
    }

    @Test("저장한 토큰을 다시 읽는다 [#17 AC-26]")
    func saveAndLoad() throws {
        let store = makeStore()
        defer { try? store.clear() }

        try store.save(tokens)

        #expect(try store.load() == tokens)
    }

    @Test("다시 저장하면 새 토큰으로 바뀐다 [#17 AC-26]")
    func overwrite() throws {
        let store = makeStore()
        defer { try? store.clear() }
        let newer = AuthTokens(accessToken: "newer-access", refreshToken: "newer-refresh")

        try store.save(tokens)
        try store.save(newer)

        #expect(try store.load() == newer)
    }

    @Test("지우면 토큰이 없다. 없는 것을 지워도 오류가 아니다 [#17 AC-4]")
    func clear() throws {
        let store = makeStore()

        try store.clear()
        try store.save(tokens)
        try store.clear()

        #expect(try store.load() == nil)
    }

    @Test("토큰은 첫 잠금 해제 뒤 이 기기에서만 읽는다 [#17 AC-26, ADR-0010]")
    func accessibility() throws {
        let store = makeStore()
        defer { try? store.clear() }

        try store.save(tokens)

        let attributes = try #require(try store.savedAttributes())
        #expect(attributes[kSecAttrAccessible as String] as? String ==
            kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly as String)
    }

    @Test("앱은 Info.plist의 공유 접근 그룹으로 토큰 저장소를 만든다 [#17 AC-26]")
    func liveUsesSharedGroup() throws {
        let container = try #require(SharedContainer(infoDictionary: Bundle.main.infoDictionary ?? [:]))

        let store = try #require(AppDependencies.live().tokenStore as? KeychainStore)

        #expect(store.accessGroup == container.keychainAccessGroup)
    }
}
