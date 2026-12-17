import Foundation
import Testing
@testable import YakCore

struct PushPayloadTests {
    @Test("푸시의 데이터를 종류, 가족, 시각, 복용으로 읽는다 [#43 AC-6]")
    func nudge() throws {
        let payload = try #require(PushPayload(data: [
            "type": "NUDGE", "familyId": "3", "scheduledAt": "2026-12-17T08:00:00", "doseId": "41",
        ]))

        #expect(payload.kind == .nudge)
        #expect(payload.familyId == "3")
        #expect(payload.scheduledAt == LocalDate(year: 2026, month: 12, day: 17).at(LocalTime(hour: 8, minute: 0)))
        #expect(payload.doseId == "41")
    }

    @Test("모르는 종류는 other다 [#43 AC-8]")
    func unknownType() {
        #expect(PushPayload(data: ["type": "MEMBER_JOINED", "familyId": "3"])?.kind == .other)
    }

    @Test("familyId가 없거나 비었으면 읽지 않는다 [#43 AC-9]")
    func noFamily() {
        #expect(PushPayload(data: ["type": "NUDGE"]) == nil)
        #expect(PushPayload(data: ["type": "NUDGE", "familyId": ""]) == nil)
    }
}

struct DeviceRegistrationTests {
    private let saved = AuthTokens(accessToken: "a", refreshToken: "saved-refresh")

    @Test("로그인한 기기는 리프레시 토큰과 FCM 토큰을 등록한다 [#43 AC-1]")
    func register() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        let repository = AuthRepository(api: api, tokenStore: InMemoryTokenStore(tokens: saved))

        await repository.registerDevice(deviceToken: "fcm-1")

        #expect(await api.registeredDevices == [RegisteredDevice(refreshToken: "saved-refresh", deviceToken: "fcm-1")])
    }

    @Test("로그인하지 않았으면 등록하지 않는다 [#43 AC-1]")
    func signedOut() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        let repository = AuthRepository(api: api, tokenStore: InMemoryTokenStore(tokens: nil))

        await repository.registerDevice(deviceToken: "fcm-1")

        #expect(await api.registeredDevices.isEmpty)
    }

    private func account(_ api: MockApiClient, _ push: SpyPushTokens) -> AccountRepository {
        AccountRepository(
            api: api,
            tokenStore: InMemoryTokenStore(tokens: saved),
            lastFamilyStore: InMemoryLastFamilyStore(familyId: nil),
            providerStore: InMemoryLoginProviderStore(provider: .kakao),
            push: push
        )
    }

    @Test("로그아웃하면 서버가 실패해도 이 기기의 FCM 토큰을 지운다 [#43 AC-2, NOTI-8]")
    func signOut() async {
        let api = MockApiClient(clock: FixedClock(DesignTime.now))
        await api.simulateFailure(ApiError.server)
        let push = SpyPushTokens()

        await account(api, push).signOut()

        #expect(await push.deleteCount == 1)
    }

    @Test("탈퇴하면 FCM 토큰을 지우고, 실패하면 지우지 않는다 [#43 AC-2]")
    func withdraw() async throws {
        let failing = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: MockData.ID.sister)
        await failing.simulateFailure(ApiError.server)
        let push = SpyPushTokens()
        _ = try? await account(failing, push).withdraw(nextLeaders: [])
        #expect(await push.deleteCount == 0)

        let api = MockApiClient(clock: FixedClock(DesignTime.now), currentMemberId: MockData.ID.sister)
        _ = try await account(api, push).withdraw(nextLeaders: [])
        #expect(await push.deleteCount == 1)
    }
}

private actor SpyPushTokens: PushTokens {
    private(set) var deleteCount = 0

    func currentToken() -> String? {
        "fcm-1"
    }

    func deleteToken() {
        deleteCount += 1
    }
}
