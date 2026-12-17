import Foundation
import Testing
@testable import YakCore

/// 정해 둔 응답을 차례로 주고 받은 요청을 적는 전송.
private actor FakeTransport: HTTPTransport {
    struct Sent: Equatable {
        let method: String
        let path: String
        let body: String
        let token: String?
    }

    private var routes: [String: [(Int, String)]] = [:]
    private(set) var sent: [Sent] = []

    /// `GET /v1/families`처럼. 여러 번 부르면 차례로, 마지막 것은 계속 준다
    func on(_ route: String, _ status: Int = 200, data: String = "null") {
        routes[route, default: []].append((status, "{\"result\":\"SUCCESS\",\"data\":\(data),\"error\":null}"))
    }

    func fail(_ route: String, _ status: Int, _ code: String, data: String = "null") {
        let error = "{\"status\":\(status),\"code\":\"\(code)\",\"message\":\"\",\"data\":\(data)}"
        routes[route, default: []].append((status, "{\"result\":\"ERROR\",\"data\":null,\"error\":\(error)}"))
    }

    func send(_ request: URLRequest) async throws -> (Data, HTTPURLResponse) {
        let url = request.url!
        let path = url.path + (url.query.map { "?\($0)" } ?? "")
        let method = request.httpMethod ?? "GET"
        sent.append(Sent(
            method: method,
            path: path,
            body: request.httpBody.map { String(decoding: $0, as: UTF8.self) } ?? "",
            token: request.value(forHTTPHeaderField: "Authorization")
        ))
        let key = "\(method) \(path)"
        guard var queue = routes[key] else { throw URLError(.badURL) }
        let next = queue.count > 1 ? queue.removeFirst() : queue[0]
        routes[key] = queue
        return (
            Data(next.1.utf8),
            HTTPURLResponse(url: url, statusCode: next.0, httpVersion: nil, headerFields: nil)!
        )
    }
}

private struct Fixture {
    let transport = FakeTransport()
    let tokens = InMemoryTokenStore(tokens: AuthTokens(accessToken: "a1", refreshToken: "r1"))
    let now = LocalDate(year: 2026, month: 12, day: 17).at(LocalTime(hour: 8, minute: 0))

    var client: LiveApiClient {
        LiveApiClient(
            baseURL: URL(string: "https://api.example.com")!,
            tokenStore: tokens,
            transport: transport,
            clock: ShiftedClock(startingAt: now, base: SystemClock())
        )
    }
}

private let dose = """
[{"id":7,"petId":1,"medicineId":3,"amount":0.5,"scheduledAt":"2026-12-17T08:00:00","progressStatus":"PENDING"}]
"""

@Suite("LiveApiClient [#44]")
struct LiveApiClientTests {
    @Test("가족은 구성원을 더 읽어 가족장과 아이콘을 채운다 [AC-2]")
    func families() async throws {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/families", data: #"[{"id":1,"name":"콩이네","leader":false}]"#)
        await fixture.transport.on(
            "GET /v1/families/1/members",
            data: #"[{"id":2,"nickname":"태풍","profileIcon":"ICON_2","leader":true}]"#
        )

        let families = try await fixture.client.families()

        #expect(families == [Family(
            id: "1",
            name: "콩이네",
            leaderId: "2",
            members: [Member(id: "2", nickname: "태풍", icon: ProfileIcons.all[1])]
        )])
        #expect(await fixture.transport.sent.first?.token == "Bearer a1")
    }

    @Test("401이면 재발급하고 새 토큰으로 다시 보낸다 [AC-3]")
    func reissue() async throws {
        let fixture = Fixture()
        await fixture.transport.fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        await fixture.transport.on("GET /v1/members/me", data: #"{"id":2,"nickname":"태풍","profileIcon":"ICON_1"}"#)
        await fixture.transport.on("POST /v1/auth/reissue", data: #"{"accessToken":"a2","refreshToken":"r2"}"#)

        let me = try await fixture.client.me()

        #expect(me.id == "2")
        #expect(await fixture.tokens.load() == AuthTokens(accessToken: "a2", refreshToken: "r2"))
        #expect(await fixture.transport.sent.last?.token == "Bearer a2")
    }

    @Test("동시에 온 401은 재발급 하나를 같이 쓴다 [AC-3]")
    func singleReissue() async throws {
        let fixture = Fixture()
        await fixture.transport.fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        await fixture.transport.fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        await fixture.transport.on("GET /v1/members/me", data: #"{"id":2}"#)
        await fixture.transport.on("POST /v1/auth/reissue", data: #"{"accessToken":"a2","refreshToken":"r2"}"#)
        let client = fixture.client

        async let first = client.me()
        async let second = client.me()
        _ = try await (first, second)

        #expect(await fixture.transport.sent.count { $0.path == "/v1/auth/reissue" } == 1)
    }

    @Test("재발급이 401이면 토큰을 지우고 만료를 알린다 [AC-3]")
    func expired() async {
        let fixture = Fixture()
        await fixture.transport.fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        await fixture.transport.fail("POST /v1/auth/reissue", 401, "DEFAULT_UNAUTHENTICATED")
        let client = fixture.client
        var events = await client.sessionExpiry.events().makeAsyncIterator()

        await #expect(throws: ApiError.unauthorized) { try await client.me() }

        #expect(await fixture.tokens.load() == nil)
        await events.next()
    }

    @Test("재발급이 서버 오류면 토큰을 남긴다 [AC-3]")
    func reissueServerError() async {
        let fixture = Fixture()
        await fixture.transport.fail("GET /v1/members/me", 401, "DEFAULT_UNAUTHENTICATED")
        await fixture.transport.fail("POST /v1/auth/reissue", 500, "DEFAULT_INTERNAL_ERROR")

        await #expect(throws: ApiError.server) { try await fixture.client.me() }

        #expect(await fixture.tokens.load() != nil)
    }

    @Test("가입하지 않은 계정의 로그인은 가입으로 간다 [AC-4]")
    func needsSignup() async throws {
        let fixture = Fixture()
        await fixture.transport.fail("POST /v1/auth/login", 404, "MEMBER_NOT_SIGNED_UP")

        let result = try await fixture.client.login(provider: .kakao, providerToken: "t")

        #expect(result == .needsSignup)
        #expect(await fixture.transport.sent.first?.token == nil)
    }

    @Test("이미 기록한 복용은 다시 읽어 먼저 한 기록을 담는다 [AC-5, DOSE-4]")
    func alreadyRecorded() async throws {
        let fixture = Fixture()
        let route = "GET /v1/families/1/doses?date=2026-12-17"
        await fixture.transport.on(route, data: dose)
        await fixture.transport.on(route, data: """
        [{"id":7,"petId":1,"medicineId":3,"amount":0.5,"scheduledAt":"2026-12-17T08:00:00","progressStatus":"GIVEN",
          "record":{"type":"GIVEN","recorder":{"memberId":5},"recordedAt":"2026-12-17T08:01:00"}}]
        """)
        await fixture.transport.fail("POST /v1/families/1/doses/7/record", 409, "DOSE_ALREADY_RECORDED")
        let client = fixture.client
        _ = try await client.doses(familyId: "1", date: LocalDate(fixture.now))

        do {
            _ = try await client.give(doseId: "7", givenAt: nil)
            Issue.record("409여야 한다")
        } catch let ApiError.conflict(.alreadyRecorded(record)) {
            #expect(record.memberId == "5")
            #expect(record.kind == .given)
        }
    }

    @Test("먹였어요는 서버의 기록을 담은 복용을 준다 [AC-2]")
    func give() async throws {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/families/1/doses?date=2026-12-17", data: dose)
        await fixture.transport.on(
            "POST /v1/families/1/doses/7/record",
            201,
            data: #"{"type":"GIVEN","recorder":{"memberId":2},"recordedAt":"2026-12-17T08:00:05"}"#
        )
        let client = fixture.client
        _ = try await client.doses(familyId: "1", date: LocalDate(fixture.now))

        let given = try await client.give(doseId: "7", givenAt: nil)

        #expect(given.status == .given)
        #expect(given.recordedBy == "2")
        #expect(given.activeRecord?.kind == .given)
        #expect(await fixture.transport.sent.last?.body == #"{"type":"GIVEN"}"#)
    }

    @Test("잔소리는 문구를 서버의 값으로 바꿔 보낸다 [AC-2]", arguments: [
        ("약 먹일 시간이에요", "TIME_TO_GIVE"),
        ("콩이 약 챙겨 주세요", "TAKE_CARE"),
        ("먹였으면 기록해 주세요", "RECORD_IF_GIVEN"),
    ])
    func nudge(message: String, phrase: String) async throws {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/families/1/doses?date=2026-12-17", data: dose)
        await fixture.transport.on("POST /v1/families/1/doses/7/nudges", 201)
        let client = fixture.client
        _ = try await client.doses(familyId: "1", date: LocalDate(fixture.now))

        try await client.nudge(doseId: "7", recipientIds: ["2"], message: message)

        #expect(await fixture.transport.sent.last?.body == "{\"phrase\":\"\(phrase)\",\"receiverIds\":[2]}")
    }

    @Test("초대 코드 제한은 풀리는 시각을 담는다 [AC-5, FAM-21]")
    func inviteLimited() async {
        let fixture = Fixture()
        await fixture.transport.fail(
            "POST /v1/invite-code-checks",
            429,
            "FAMILY_INVITE_ATTEMPT_LIMITED",
            data: #"{"blockedUntil":"2026-12-17T08:10:00"}"#
        )
        let until = LocalDate(fixture.now).at(LocalTime(hour: 8, minute: 10))

        await #expect(throws: ApiError.inviteLimited(until: until)) {
            try await fixture.client.checkInvite(code: "AAAAAA")
        }
    }

    @Test("오류 코드를 ApiError로 바꾼다 [AC-5]", arguments: [
        (409, "PET_NAME_DUPLICATED", ApiError.petNameDuplicated),
        (409, "PET_HAS_RECORDS", .petHasRecords),
        (409, "MEDICINE_NAME_DUPLICATED", .medicationNameDuplicated),
        (409, "PRESCRIPTION_ALREADY_ACTIVE", .prescriptionAlreadyActive),
        (409, "FAMILY_NEXT_LEADER_REQUIRED", .nextLeaderRequired),
        (409, "DOSE_RECORD_CLOSED", .conflict(.stale)),
        (409, "MEDICINE_ALREADY_PRESCRIBED", .conflict(.stale)),
        (403, "FAMILY_BANNED", .familyBanned),
        (403, "DEFAULT_FORBIDDEN", .forbidden),
        (404, "DEFAULT_NOT_FOUND", .notFound),
        (400, "DEFAULT_VALIDATION_FAILED", .badRequest),
        (503, "AUTH_PROVIDER_UNAVAILABLE", .server),
    ])
    func errorCodes(status: Int, code: String, expected: ApiError) async {
        let fixture = Fixture()
        await fixture.transport.fail("GET /v1/members/me", status, code)

        await #expect(throws: expected) { try await fixture.client.me() }
    }

    @Test("디코딩하지 못한 응답은 서버 오류다 [AC-6]")
    func undecodable() async {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/members/me", data: #"{"id":"비밀"}"#)

        await #expect(throws: ApiError.server) { try await fixture.client.me() }
    }

    @Test("별이 된 아이와 끝난 처방은 시각 없이 가린다 [AC-2]")
    func petsAndPrescriptions() async throws {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/families/1/pets", data: "[]")
        await fixture.transport.on(
            "GET /v1/families/1/star-pets",
            data: #"[{"id":4,"type":"CAT","name":"나비","icon":"ICON_2"}]"#
        )
        await fixture.transport.on("GET /v1/families/1/pets/4/prescriptions", data: """
        [{"id":9,"petId":4,"medicineId":3,"progressStatus":"ENDED","repeatType":"MONTHLY","dayOfMonth":3,
          "doseTimes":[{"time":"08:00","amount":1}],"startDate":"2026-10-01","endDate":"2026-12-31"}]
        """)
        let client = fixture.client

        let pets = try await client.pets(familyId: "1")
        let prescriptions = try await client.prescriptions(familyId: "1")

        #expect(pets.map(\.isStarred) == [true])
        #expect(pets.first?.icon == "cat2")
        #expect(prescriptions.first?.isEnded == true)
        #expect(prescriptions.first?.endDate == nil)
        #expect(prescriptions.first?.repeat == .monthlyDay(3))
    }

    @Test("잔소리 대기는 남은 초로 바꾼다 [AC-2, NOTI-16]")
    func nudgeWaits() async throws {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/families/1/nudge-receivers", data: """
        [{"memberId":2,"availableAt":"2026-12-17T08:05:00"},{"memberId":3,"availableAt":"2026-12-17T07:59:00"},
         {"memberId":4}]
        """)

        let waits = try await fixture.client.nudgeWaits(familyId: "1")

        #expect(waits.map(\.memberId) == ["2"])
        #expect((298 ... 300).contains(waits.first?.remainingSeconds ?? 0))
    }
}
