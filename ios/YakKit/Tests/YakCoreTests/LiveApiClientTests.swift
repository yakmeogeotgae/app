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
    /// 옛 토큰의 401을 이만큼 보낸 뒤에야 재발급에 답한다
    private var holdsReissueUntil = 0
    private(set) var sent: [Sent] = []

    /// `GET /v1/families`처럼. 여러 번 부르면 차례로, 마지막 것은 계속 준다
    func on(_ route: String, _ status: Int = 200, data: String = "null") {
        routes[route, default: []].append((status, "{\"result\":\"SUCCESS\",\"data\":\(data),\"error\":null}"))
    }

    func fail(_ route: String, _ status: Int, _ code: String, data: String = "null") {
        let error = "{\"status\":\(status),\"code\":\"\(code)\",\"message\":\"\",\"data\":\(data)}"
        routes[route, default: []].append((status, "{\"result\":\"ERROR\",\"data\":null,\"error\":\(error)}"))
    }

    func holdReissue(until count: Int) {
        holdsReissueUntil = count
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
        if path == "/v1/auth/reissue" {
            while sent.count(where: { $0.token == "Bearer a1" }) < holdsReissueUntil {
                await Task.yield()
            }
        }
        let token = request.value(forHTTPHeaderField: "Authorization")
        if holdsReissueUntil > 0, token == "Bearer a1" {
            let response = HTTPURLResponse(url: url, statusCode: 401, httpVersion: nil, headerFields: nil)!
            return (Data(), response)
        }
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

private let liveNow = LocalDate(year: 2026, month: 12, day: 17).at(LocalTime(hour: 8, minute: 0))

private struct FixedClock: AppClock {
    let now: Date
}

private struct Fixture {
    let transport = FakeTransport()
    let tokens = InMemoryTokenStore(tokens: AuthTokens(accessToken: "a1", refreshToken: "r1"))
    let now = liveNow

    var client: LiveApiClient {
        LiveApiClient(
            baseURL: URL(string: "https://api.example.com")!,
            tokenStore: tokens,
            transport: transport,
            clock: FixedClock(now: liveNow)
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
        await fixture.transport.holdReissue(until: 2)
        await fixture.transport.on("GET /v1/members/me", data: #"{"id":2}"#)
        await fixture.transport.on("POST /v1/auth/reissue", data: #"{"accessToken":"a2","refreshToken":"r2"}"#)
        let client = fixture.client

        async let first = client.me()
        async let second = client.me()
        _ = try await (first, second)

        #expect(await fixture.transport.sent.count { $0.path == "/v1/auth/reissue" } == 1)
    }

    @Test("재발급이 401이면 토큰을 지우고 만료를 알린다 [AC-3]", .timeLimit(.minutes(1)))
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
        await fixture.transport.on(
            "GET /v1/families/1/pets",
            data: #"[{"id":5,"type":"DOG","name":"콩이","icon":"ICON_1"}]"#
        )
        await fixture.transport.on(
            "GET /v1/families/1/star-pets",
            data: #"[{"id":4,"type":"CAT","name":"나비","icon":"ICON_2"}]"#
        )
        await fixture.transport.on("GET /v1/families/1/pets/5/prescriptions", data: """
        [{"id":9,"petId":5,"medicineId":3,"progressStatus":"ENDED","repeatType":"MONTHLY","dayOfMonth":3,
          "doseTimes":[{"time":"08:00","amount":1}],"startDate":"2026-10-01","endDate":"2026-12-31"}]
        """)
        let client = fixture.client

        let pets = try await client.pets(familyId: "1")
        let prescriptions = try await client.prescriptions(familyId: "1")

        #expect(pets.map(\.isStarred) == [false, true])
        #expect(pets.last?.icon == "cat2")
        #expect(prescriptions.first?.isEnded == true)
        #expect(prescriptions.first?.endDate == LocalDate(year: 2026, month: 12, day: 31))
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
        #expect(waits.first?.remainingSeconds == 300)
    }

    @Test("모든 요청의 메서드, 경로, 본문이 계약과 같다 [AC-2]")
    func requests() async throws {
        let fixture = Fixture()
        let transport = fixture.transport
        let pet = #"{"id":5,"type":"CAT","name":"보리","icon":"ICON_3"}"#
        let medicine = #"{"id":3,"name":"심장약","unit":"TABLET"}"#
        let rx = """
        {"id":9,"petId":5,"medicineId":3,"progressStatus":"ACTIVE","repeatType":"WEEKDAYS","weekdays":["MONDAY"],
         "doseTimes":[{"time":"08:00","amount":1}],"startDate":"2026-12-01"}
        """
        let family = #"{"id":1,"name":"콩이네"}"#
        let member = #"{"id":2,"nickname":"태풍","profileIcon":"ICON_1"}"#
        let token = #"{"accessToken":"a2","refreshToken":"r2","member":\#(member)}"#
        await transport.on("POST /v1/members", data: token)
        await transport.on("PATCH /v1/members/me", data: member)
        for route in ["POST /v1/families", "PATCH /v1/families/1", "POST /v1/families/1/members"] {
            await transport.on(route, data: family)
        }
        await transport.on("GET /v1/families/1/members", data: "[\(member)]")
        await transport.on("POST /v1/families/1/pets", data: pet)
        await transport.on("PATCH /v1/families/1/pets/5", data: pet)
        await transport.on("POST /v1/families/1/medicines", data: medicine)
        await transport.on("PUT /v1/families/1/medicines/3", data: medicine)
        await transport.on("POST /v1/families/1/pets/5/prescriptions", data: rx)
        await transport.on("PUT /v1/families/1/pets/5/prescriptions/9", data: rx)
        await transport.on("GET /v1/families/1/dose-marks?month=2026-12&petId=5", data: "[]")
        await transport.on("GET /v1/families/1/doses?date=2026-12-17", data: dose)
        await transport.on(
            "POST /v1/families/1/doses/7/skip",
            201,
            data: #"{"type":"SKIPPED","recorder":{},"recordedAt":"2026-12-17T08:00:00"}"#
        )
        for route in [
            "POST /v1/auth/logout", "PUT /v1/device-token", "DELETE /v1/members/me", "DELETE /v1/families/1",
            "DELETE /v1/families/1/members/2", "DELETE /v1/families/1/bans/2", "DELETE /v1/removal-notices/1",
            "DELETE /v1/families/1/pets/5", "POST /v1/families/1/star-pets", "DELETE /v1/families/1/star-pets/5",
            "DELETE /v1/families/1/medicines/3", "POST /v1/families/1/pets/5/ended-prescriptions",
            "DELETE /v1/families/1/pets/5/ended-prescriptions/9", "DELETE /v1/families/1/pets/5/prescriptions/9",
            "DELETE /v1/families/1/doses/7/record",
        ] {
            await transport.on(route)
        }
        let client = fixture.client
        let day = LocalDate(year: 2026, month: 12, day: 17)
        let draft = PrescriptionDraft(
            repeat: .weekdays([.monday]),
            times: [DoseTime(time: LocalTime(hour: 8, minute: 0), amount: 1)],
            startDate: day,
            endDate: nil
        )

        _ = try await client.signup(SignupRequest(
            provider: .kakao, providerToken: "t", nickname: "태풍", profileIcon: ProfileIcons.all[2],
            termsAgreed: true, privacyAgreed: true, ageConfirmed: true
        ))
        _ = try await client.updateProfile(nickname: "태풍", icon: ProfileIcons.all[1])
        try await client.logout(refreshToken: "r")
        try await client.registerDeviceToken(refreshToken: "r", deviceToken: "d")
        try await client.withdraw(nextLeaders: [NextLeader(familyId: "1", memberId: "2")], apple: nil)
        _ = try await client.createFamily(name: "콩이네")
        _ = try await client.renameFamily(familyId: "1", name: "콩이네")
        _ = try await client.joinFamily(familyId: "1", code: "C")
        try await client.deleteFamily(familyId: "1")
        try await client.removeMember(familyId: "1", memberId: "2")
        try await client.unban(familyId: "1", memberId: "2")
        try await client.confirmRemovalNotice(familyId: "1")
        _ = try await client.registerPet(familyId: "1", species: .cat, name: "보리", icon: "cat3")
        _ = try await client.updatePet(familyId: "1", petId: "5", species: .cat, name: "보리", icon: "cat3")
        try await client.starPet(familyId: "1", petId: "5")
        try await client.unstarPet(familyId: "1", petId: "5")
        try await client.deletePet(familyId: "1", petId: "5")
        _ = try await client.createMedication(familyId: "1", name: "심장약", unit: .tablet, memo: nil)
        _ = try await client.updateMedication(medicationId: "3", name: "심장약", unit: .tablet, memo: "식후")
        try await client.deleteMedication(medicationId: "3")
        _ = try await client.createPrescription(petId: "5", medicationId: "3", draft: draft)
        _ = try await client.updatePrescription(prescriptionId: "9", draft: draft, nextDoseDate: nil)
        try await client.endPrescription(prescriptionId: "9")
        try await client.reactivatePrescription(prescriptionId: "9", endDate: nil)
        try await client.deletePrescription(prescriptionId: "9")
        _ = try await client.doseMarks(familyId: "1", month: YearMonth(year: 2026, month: 12), petId: "5")
        _ = try await client.doses(familyId: "1", date: day)
        _ = try await client.skip(doseId: "7", reason: "병원")
        _ = try await client.cancelRecord(doseId: "7")

        let writes = await transport.sent
            .filter { $0.method != "GET" }
            .map { "\($0.method) \($0.path.dropFirst(3)) \($0.body)" }
        let pets = #"{"icon":"ICON_3","name":"보리","type":"CAT"}"#
        let times = #""doseTimes":[{"amount":1,"time":"08:00"}]"#
        let weekly = #""repeatType":"WEEKDAYS""#
        #expect(writes == [
            #"POST /members {"ageConfirmed":true,"nickname":"태풍","privacyAgreed":true,"profileIcon":"ICON_3","provider":"KAKAO","providerToken":"t","termsAgreed":true}"#,
            #"PATCH /members/me {"nickname":"태풍","profileIcon":"ICON_2"}"#,
            #"POST /auth/logout {"refreshToken":"r"}"#,
            #"PUT /device-token {"deviceToken":"d","refreshToken":"r"}"#,
            #"DELETE /members/me {"nextLeaders":[{"familyId":1,"memberId":2}]}"#,
            #"POST /families {"name":"콩이네"}"#,
            #"PATCH /families/1 {"name":"콩이네"}"#,
            #"POST /families/1/members {"code":"C"}"#,
            "DELETE /families/1 ",
            "DELETE /families/1/members/2 ",
            "DELETE /families/1/bans/2 ",
            "DELETE /removal-notices/1 ",
            "POST /families/1/pets \(pets)",
            "PATCH /families/1/pets/5 \(pets)",
            #"POST /families/1/star-pets {"petId":5}"#,
            "DELETE /families/1/star-pets/5 ",
            "DELETE /families/1/pets/5 ",
            #"POST /families/1/medicines {"name":"심장약","unit":"TABLET"}"#,
            #"PUT /families/1/medicines/3 {"memo":"식후","name":"심장약","unit":"TABLET"}"#,
            "DELETE /families/1/medicines/3 ",
            "POST /families/1/pets/5/prescriptions {\(times),\"medicineId\":3,\(weekly),\"startDate\":\"2026-12-17\",\"weekdays\":[\"MONDAY\"]}",
            "PUT /families/1/pets/5/prescriptions/9 {\(times),\(weekly),\"weekdays\":[\"MONDAY\"]}",
            #"POST /families/1/pets/5/ended-prescriptions {"prescriptionId":9}"#,
            "DELETE /families/1/pets/5/ended-prescriptions/9 ",
            "DELETE /families/1/pets/5/prescriptions/9 ",
            #"POST /families/1/doses/7/skip {"reason":"병원"}"#,
            "DELETE /families/1/doses/7/record ",
        ])
    }

    @Test("끝나는 날을 보내다 실패한 뒤 다시 시도하면 수정만 다시 보낸다 [AC-2, RX-8]")
    func reactivateRetry() async throws {
        let fixture = Fixture()
        let rx = #"[{"id":9,"petId":5,"medicineId":3,"progressStatus":"ENDED","repeatType":"DAILY","doseTimes":[],"startDate":"2026-12-01"}]"#
        await fixture.transport.on(
            "GET /v1/families/1/pets",
            data: #"[{"id":5,"type":"DOG","name":"콩이","icon":"ICON_1"}]"#
        )
        await fixture.transport.on("GET /v1/families/1/pets/5/prescriptions", data: rx)
        await fixture.transport.on("DELETE /v1/families/1/pets/5/ended-prescriptions/9")
        await fixture.transport.fail("PUT /v1/families/1/pets/5/prescriptions/9", 500, "DEFAULT_INTERNAL_ERROR")
        await fixture.transport.on(
            "PUT /v1/families/1/pets/5/prescriptions/9",
            data: String(rx.dropFirst().dropLast())
        )
        let client = fixture.client
        _ = try await client.prescriptions(familyId: "1")
        let end = LocalDate(year: 2026, month: 12, day: 31)

        await #expect(throws: ApiError.server) {
            try await client.reactivatePrescription(prescriptionId: "9", endDate: end)
        }
        try await client.reactivatePrescription(prescriptionId: "9", endDate: end)

        let sent = await fixture.transport.sent
        #expect(sent.count { $0.method == "DELETE" } == 1)
        #expect(sent.count { $0.method == "PUT" } == 2)
    }

    @Test("취소한 뒤 다시 읽지 못해도 기록을 뺀 복용을 준다 [AC-2]")
    func cancelWithoutReload() async throws {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/families/1/doses?date=2026-12-17", data: dose)
        await fixture.transport.fail("GET /v1/families/1/doses?date=2026-12-17", 500, "DEFAULT_INTERNAL_ERROR")
        await fixture.transport.on("DELETE /v1/families/1/doses/7/record")
        let client = fixture.client
        _ = try await client.doses(familyId: "1", date: LocalDate(fixture.now))

        let canceled = try await client.cancelRecord(doseId: "7")

        #expect(canceled.status == .pending)
        #expect(canceled.activeRecord == nil)
    }

    @Test("잔소리를 받을 수 없는 사람이 있으면 대기를 담는다 [AC-5, NOTI-16]")
    func nudgeCooldown() async throws {
        let fixture = Fixture()
        await fixture.transport.on("GET /v1/families/1/doses?date=2026-12-17", data: dose)
        await fixture.transport.fail("POST /v1/families/1/doses/7/nudges", 429, "NUDGE_RECEIVER_WAITING")
        await fixture.transport.on(
            "GET /v1/families/1/nudge-receivers",
            data: #"[{"memberId":2,"availableAt":"2026-12-17T08:01:00"}]"#
        )
        let client = fixture.client
        _ = try await client.doses(familyId: "1", date: LocalDate(fixture.now))

        await #expect(throws: ApiError.nudgeCooldown([NudgeWait(memberId: "2", remainingSeconds: 60)])) {
            try await client.nudge(doseId: "7", recipientIds: ["2"], message: "약 먹일 시간이에요")
        }
    }
}
