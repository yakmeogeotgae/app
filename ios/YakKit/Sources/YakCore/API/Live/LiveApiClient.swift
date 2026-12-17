import Foundation

/// 실제 서버의 API(`shared/openapi.yaml`, spec #44).
/// 백엔드의 경로에는 `ApiClient`가 받지 않는 `familyId`, `petId`가 있어, 앞서 읽은 목록에서 기억한다.
public actor LiveApiClient: ApiClient {
    public nonisolated let sessionExpiry = SessionExpiry()

    private let baseURL: URL
    private let tokenStore: any TokenStore
    private let transport: any HTTPTransport
    private let clock: AppClock

    private var refreshing: Task<Void, any Error>?
    private var petFamilies: [String: String] = [:]
    private var medicationFamilies: [String: String] = [:]
    private var knownPrescriptions: [String: (familyId: String, value: Prescription)] = [:]
    private var knownDoses: [String: (familyId: String, value: Dose)] = [:]

    public init(
        baseURL: URL,
        tokenStore: any TokenStore,
        transport: any HTTPTransport = URLSessionTransport(),
        clock: AppClock = SystemClock()
    ) {
        self.baseURL = baseURL
        self.tokenStore = tokenStore
        self.transport = transport
        self.clock = clock
    }

    // MARK: - 로그인과 회원

    /// 백엔드에 안내 API가 없다(spec #44 "백엔드에 없는 것")
    public func appNotice() async throws -> AppNotice {
        AppNotice()
    }

    public func login(provider: SocialProvider, providerToken: String) async throws -> LoginResult {
        do {
            let found: Wire.Tokens? = try await call(
                "POST", "auth/login",
                body: WireBody.Login(provider: provider, providerToken: providerToken),
                authorized: false
            )
            guard let tokens = found else { throw ApiError.server }
            await sessionExpiry.clear()
            return .signedIn(tokens.model)
        } catch let failure as Failure where failure.code == "MEMBER_NOT_SIGNED_UP" {
            return .needsSignup
        } catch let failure as Failure {
            throw failure.error
        }
    }

    public func signup(_ request: SignupRequest) async throws -> SignupResult {
        let response: Wire.SignUp = try await api(
            "POST", "members",
            body: WireBody.SignUp(
                provider: request.provider,
                providerToken: request.providerToken,
                nickname: request.nickname,
                profileIcon: WireIcon.value(of: request.profileIcon, in: ProfileIcons.all),
                termsAgreed: request.termsAgreed,
                privacyAgreed: request.privacyAgreed,
                ageConfirmed: request.ageConfirmed
            ),
            authorized: false
        )
        await sessionExpiry.clear()
        return SignupResult(
            tokens: AuthTokens(accessToken: response.accessToken, refreshToken: response.refreshToken),
            member: response.member.model
        )
    }

    public func me() async throws -> Member {
        let member: Wire.MemberDTO = try await api("GET", "members/me")
        return member.model
    }

    public func updateProfile(nickname: String, icon: String) async throws -> Member {
        let member: Wire.MemberDTO = try await api(
            "PATCH", "members/me",
            body: WireBody.Profile(nickname: nickname, profileIcon: WireIcon.value(of: icon, in: ProfileIcons.all))
        )
        return member.model
    }

    public func logout(refreshToken: String) async throws {
        try await send("POST", "auth/logout", body: WireBody.Refresh(refreshToken: refreshToken), authorized: false)
    }

    public func registerDeviceToken(refreshToken: String, deviceToken: String) async throws {
        try await send(
            "PUT", "device-token",
            body: WireBody.Device(refreshToken: refreshToken, deviceToken: deviceToken),
            authorized: false
        )
    }

    public func withdraw(nextLeaders: [NextLeader], apple: AppleCredential?) async throws {
        let leaders = try nextLeaders.map {
            try WireBody.Withdraw.Leader(familyId: number($0.familyId), memberId: number($0.memberId))
        }
        try await send(
            "DELETE", "members/me",
            body: WireBody.Withdraw(
                authorizationCode: apple?.authorizationCode,
                identityToken: apple?.identityToken,
                nextLeaders: leaders
            )
        )
    }

    // MARK: - 가족과 구성원

    public func families() async throws -> [Family] {
        let list: [Wire.FamilyDTO] = try await api("GET", "families")
        var result: [Family] = []
        for family in list {
            try await result.append(model(family))
        }
        return result
    }

    public func createFamily(name: String) async throws -> Family {
        let family: Wire.FamilyDTO = try await api("POST", "families", body: WireBody.Name(name: name))
        return try await model(family)
    }

    public func renameFamily(familyId: String, name: String) async throws -> Family {
        let family: Wire.FamilyDTO = try await api("PATCH", "families/\(familyId)", body: WireBody.Name(name: name))
        return try await model(family)
    }

    public func deleteFamily(familyId: String) async throws {
        try await send("DELETE", "families/\(familyId)")
    }

    public func members(familyId: String) async throws -> [FamilyMember] {
        try await memberList(familyId).map {
            FamilyMember(
                id: String($0.id),
                nickname: $0.nickname,
                icon: WireIcon.profile($0.profileIcon),
                leader: $0.leader == true,
                joinedAt: nil
            )
        }
    }

    public func checkInvite(code: String) async throws -> InviteCheck {
        let found: Wire.Invited = try await api("POST", "invite-code-checks", body: WireBody.Code(code: code))
        return InviteCheck(familyId: String(found.id), familyName: found.name, joined: found.joined)
    }

    public func joinFamily(familyId: String, code: String) async throws -> Family {
        let family: Wire.FamilyDTO = try await api(
            "POST", "families/\(familyId)/members",
            body: WireBody.Code(code: code)
        )
        return try await model(family)
    }

    public func removeMember(familyId: String, memberId: String) async throws {
        try await send("DELETE", "families/\(familyId)/members/\(memberId)")
    }

    public func bans(familyId: String) async throws -> [BannedMember] {
        let list: [Wire.MemberDTO] = try await api("GET", "families/\(familyId)/bans")
        return list.map {
            BannedMember(
                id: String($0.id),
                nickname: $0.nickname,
                icon: WireIcon.profile($0.profileIcon),
                bannedAt: nil
            )
        }
    }

    public func unban(familyId: String, memberId: String) async throws {
        try await send("DELETE", "families/\(familyId)/bans/\(memberId)")
    }

    public func removalNotices() async throws -> [RemovalNotice] {
        let list: [Wire.Removal] = try await api("GET", "removal-notices")
        return list.map { RemovalNotice(familyId: String($0.familyId), familyName: $0.familyName) }
    }

    public func confirmRemovalNotice(familyId: String) async throws {
        try await send("DELETE", "removal-notices/\(familyId)")
    }

    public func invite(familyId: String) async throws -> Invite? {
        let invite: Wire.InviteDTO? = try await optional("GET", "families/\(familyId)/invite-code")
        return invite?.model
    }

    public func createInvite(familyId: String) async throws -> Invite {
        let invite: Wire.InviteDTO = try await api("POST", "families/\(familyId)/invite-code")
        return invite.model
    }

    // MARK: - 반려동물

    public func pets(familyId: String) async throws -> [Pet] {
        let living: [Wire.PetDTO] = try await api("GET", "families/\(familyId)/pets")
        let starred: [Wire.PetDTO] = try await api("GET", "families/\(familyId)/star-pets")
        let pets = living.map { $0.model(familyId: familyId, starred: false) }
            + starred.map { $0.model(familyId: familyId, starred: true) }
        for pet in pets {
            petFamilies[pet.id] = familyId
        }
        return pets
    }

    public func registerPet(familyId: String, species: PetSpecies, name: String, icon: String) async throws -> Pet {
        let pet: Wire.PetDTO = try await api(
            "POST", "families/\(familyId)/pets",
            body: petForm(species, name, icon)
        )
        petFamilies[String(pet.id)] = familyId
        return pet.model(familyId: familyId, starred: false)
    }

    public func updatePet(
        familyId: String,
        petId: String,
        species: PetSpecies,
        name: String,
        icon: String
    ) async throws -> Pet {
        let pet: Wire.PetDTO = try await api(
            "PATCH", "families/\(familyId)/pets/\(petId)",
            body: petForm(species, name, icon)
        )
        return pet.model(familyId: familyId, starred: false)
    }

    public func deletePet(familyId: String, petId: String) async throws {
        try await send("DELETE", "families/\(familyId)/pets/\(petId)")
    }

    public func starPet(familyId: String, petId: String) async throws {
        try await send("POST", "families/\(familyId)/star-pets", body: WireBody.PetId(petId: number(petId)))
    }

    public func unstarPet(familyId: String, petId: String) async throws {
        try await send("DELETE", "families/\(familyId)/star-pets/\(petId)")
    }

    // MARK: - 약과 처방

    public func medications(familyId: String) async throws -> [Medication] {
        let list: [Wire.Medicine] = try await api("GET", "families/\(familyId)/medicines")
        for medicine in list {
            medicationFamilies[String(medicine.id)] = familyId
        }
        return list.map { $0.model(familyId: familyId) }
    }

    public func createMedication(
        familyId: String,
        name: String,
        unit: DoseUnit,
        memo: String?
    ) async throws -> Medication {
        let medicine: Wire.Medicine = try await api(
            "POST", "families/\(familyId)/medicines",
            body: WireBody.Medicine(name: name, unit: unit, memo: memo)
        )
        medicationFamilies[String(medicine.id)] = familyId
        return medicine.model(familyId: familyId)
    }

    public func updateMedication(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String?
    ) async throws -> Medication {
        let familyId = try known(medicationFamilies[medicationId])
        let medicine: Wire.Medicine = try await api(
            "PUT", "families/\(familyId)/medicines/\(medicationId)",
            body: WireBody.Medicine(name: name, unit: unit, memo: memo)
        )
        return medicine.model(familyId: familyId)
    }

    public func deleteMedication(medicationId: String) async throws {
        let familyId = try known(medicationFamilies[medicationId])
        try await send("DELETE", "families/\(familyId)/medicines/\(medicationId)")
    }

    public func prescriptions(familyId: String) async throws -> [Prescription] {
        var result: [Prescription] = []
        for pet in try await pets(familyId: familyId) {
            let list: [Wire.PrescriptionDTO] = try await api(
                "GET", "families/\(familyId)/pets/\(pet.id)/prescriptions"
            )
            try result.append(contentsOf: list.map { try remember($0, familyId: familyId) })
        }
        return result
    }

    public func createPrescription(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft
    ) async throws -> Prescription {
        let familyId = try known(petFamilies[petId])
        let created: Wire.PrescriptionDTO = try await api(
            "POST", "families/\(familyId)/pets/\(petId)/prescriptions",
            body: WireBody.Prescription(
                medicineId: number(medicationId),
                rule: draft.repeat,
                times: draft.times,
                startDate: draft.startDate,
                endDate: draft.endDate
            )
        )
        return try remember(created, familyId: familyId)
    }

    public func updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?
    ) async throws -> Prescription {
        let old = try known(knownPrescriptions[prescriptionId])
        let updated: Wire.PrescriptionDTO = try await api(
            "PUT", path(of: old),
            body: WireBody.Prescription(
                rule: draft.repeat,
                times: draft.times,
                endDate: draft.endDate,
                nextDoseDate: nextDoseDate
            )
        )
        return try remember(updated, familyId: old.familyId)
    }

    public func endPrescription(prescriptionId: String) async throws {
        let old = try known(knownPrescriptions[prescriptionId])
        try await send(
            "POST", "families/\(old.familyId)/pets/\(old.value.petId)/ended-prescriptions",
            body: WireBody.PrescriptionId(prescriptionId: number(prescriptionId))
        )
    }

    /// 서버의 다시 먹이기는 끝나는 날을 받지 않아, 정한 날이 있으면 이어서 수정한다
    public func reactivatePrescription(prescriptionId: String, endDate: LocalDate?) async throws {
        let old = try known(knownPrescriptions[prescriptionId])
        try await send(
            "DELETE",
            "families/\(old.familyId)/pets/\(old.value.petId)/ended-prescriptions/\(prescriptionId)"
        )
        guard let endDate else { return }
        var nextDoseDate: LocalDate?
        if case .everyNDays = old.value.repeat {
            nextDoseDate = LocalDate(clock.now).adding(days: 1)
        }
        try await send(
            "PUT", path(of: old),
            body: WireBody.Prescription(
                rule: old.value.repeat,
                times: old.value.times,
                endDate: endDate,
                nextDoseDate: nextDoseDate
            )
        )
    }

    public func deletePrescription(prescriptionId: String) async throws {
        try await send("DELETE", path(of: known(knownPrescriptions[prescriptionId])))
    }

    // MARK: - 복용

    public func doses(familyId: String, date: LocalDate) async throws -> [Dose] {
        let list: [Wire.DoseDTO] = try await api(
            "GET", "families/\(familyId)/doses",
            query: [URLQueryItem(name: "date", value: date.description)]
        )
        let doses = list.map(\.model)
        for dose in doses {
            knownDoses[dose.id] = (familyId, dose)
        }
        return doses
    }

    public func doseMarks(familyId: String, month: YearMonth, petId: String?) async throws -> [DoseDayMark] {
        var query = [URLQueryItem(name: "month", value: month.description)]
        if let petId {
            query.append(URLQueryItem(name: "petId", value: petId))
        }
        return try await api("GET", "families/\(familyId)/dose-marks", query: query)
    }

    public func give(doseId: String, givenAt _: Date?) async throws -> Dose {
        try await record(doseId, "record", body: WireBody.Give())
    }

    public func skip(doseId: String, reason: String?) async throws -> Dose {
        try await record(doseId, "skip", body: WireBody.Skip(reason: reason))
    }

    public func cancelRecord(doseId: String) async throws -> Dose {
        let known = try known(knownDoses[doseId])
        try await send("DELETE", "families/\(known.familyId)/doses/\(doseId)/record")
        return try await reload(known)
    }

    public func nudgeWaits(familyId: String) async throws -> [NudgeWait] {
        let receivers: [Wire.Receiver] = try await api("GET", "families/\(familyId)/nudge-receivers")
        let now = clock.now
        return receivers.compactMap { receiver in
            guard let until = receiver.availableAt, until > now else { return nil }
            return NudgeWait(
                memberId: String(receiver.memberId),
                remainingSeconds: Int(until.timeIntervalSince(now).rounded(.up))
            )
        }
    }

    public func nudge(doseId: String, recipientIds: [String], message: String) async throws {
        let familyId = try known(knownDoses[doseId]).familyId
        let phrase = switch message {
        case "약 먹일 시간이에요": "TIME_TO_GIVE"
        case "먹였으면 기록해 주세요": "RECORD_IF_GIVEN"
        default: "TAKE_CARE"
        }
        do {
            let _: Empty? = try await call(
                "POST", "families/\(familyId)/doses/\(doseId)/nudges",
                body: WireBody.Nudge(receiverIds: recipientIds.map(number), phrase: phrase)
            )
        } catch let failure as Failure where failure.code == "NUDGE_RECEIVER_WAITING" {
            throw try await ApiError.nudgeCooldown(nudgeWaits(familyId: familyId))
        } catch let failure as Failure {
            throw failure.error
        }
    }

    // MARK: - 도우미

    private func record(_ doseId: String, _ action: String, body: some Encodable) async throws -> Dose {
        let known = try known(knownDoses[doseId])
        let record: Wire.RecordDTO
        do {
            let value: Wire.RecordDTO? = try await call(
                "POST", "families/\(known.familyId)/doses/\(doseId)/\(action)",
                body: body
            )
            guard let value else { throw ApiError.server }
            record = value
        } catch let failure as Failure where failure.code == "DOSE_ALREADY_RECORDED" {
            guard let first = try await reload(known).activeRecord else { throw ApiError.conflict(.stale) }
            throw ApiError.conflict(.alreadyRecorded(first))
        } catch let failure as Failure {
            throw failure.error
        }
        let old = known.value
        let recorded = Dose(
            id: old.id,
            prescriptionId: old.prescriptionId,
            petId: old.petId,
            medicationId: old.medicationId,
            scheduledAt: old.scheduledAt,
            amount: old.amount,
            status: record.type == .given ? .given : .skipped,
            recordedBy: record.memberId,
            recordedAt: record.recordedAt,
            givenAt: nil,
            skipReason: record.reason,
            history: [record.model]
        )
        knownDoses[doseId] = (known.familyId, recorded)
        return recorded
    }

    private func reload(_ known: (familyId: String, value: Dose)) async throws -> Dose {
        let day = try await doses(familyId: known.familyId, date: LocalDate(known.value.scheduledAt))
        guard let dose = day.first(where: { $0.id == known.value.id }) else { throw ApiError.notFound }
        return dose
    }

    private func model(_ family: Wire.FamilyDTO) async throws -> Family {
        let members = try await memberList(String(family.id))
        return Family(
            id: String(family.id),
            name: family.name,
            leaderId: members.first { $0.leader == true }.map { String($0.id) } ?? "",
            members: members.map(\.model)
        )
    }

    private func memberList(_ familyId: String) async throws -> [Wire.MemberDTO] {
        try await api("GET", "families/\(familyId)/members")
    }

    private func petForm(_ species: PetSpecies, _ name: String, _ icon: String) -> WireBody.PetForm {
        WireBody.PetForm(
            type: species,
            name: name,
            icon: WireIcon.value(of: icon, in: PetIcons.icons(for: species))
        )
    }

    private func remember(_ dto: Wire.PrescriptionDTO, familyId: String) throws -> Prescription {
        let prescription = try dto.model(today: LocalDate(clock.now))
        knownPrescriptions[prescription.id] = (familyId, prescription)
        return prescription
    }

    private func path(of known: (familyId: String, value: Prescription)) -> String {
        "families/\(known.familyId)/pets/\(known.value.petId)/prescriptions/\(known.value.id)"
    }

    /// 앞서 읽지 않은 id는 서버에 없는 것과 같다
    private func known<T>(_ value: T?) throws -> T {
        guard let value else { throw ApiError.notFound }
        return value
    }

    private func number(_ id: String) throws -> Int {
        guard let value = Int(id) else { throw ApiError.notFound }
        return value
    }

    // MARK: - 요청

    private struct Empty: Decodable {}

    /// 서버가 거절한 응답. 코드로 갈라야 하는 곳이 있어 `ApiError`로 바꾸기 전에 들고 있는다
    private struct Failure: Error {
        let code: String
        let error: ApiError
    }

    /// `data`가 있어야 하는 요청
    private func api<T: Decodable>(
        _ method: String,
        _ path: String,
        query: [URLQueryItem] = [],
        body: (any Encodable)? = nil,
        authorized: Bool = true
    ) async throws -> T {
        guard let value: T = try await optional(method, path, query: query, body: body, authorized: authorized)
        else { throw ApiError.server }
        return value
    }

    private func optional<T: Decodable>(
        _ method: String,
        _ path: String,
        query: [URLQueryItem] = [],
        body: (any Encodable)? = nil,
        authorized: Bool = true
    ) async throws -> T? {
        do {
            return try await call(method, path, query: query, body: body, authorized: authorized)
        } catch let failure as Failure {
            throw failure.error
        }
    }

    /// `data`를 읽지 않는 요청
    private func send(
        _ method: String,
        _ path: String,
        body: (any Encodable)? = nil,
        authorized: Bool = true
    ) async throws {
        let _: Empty? = try await optional(method, path, body: body, authorized: authorized)
    }

    private func call<T: Decodable>(
        _ method: String,
        _ path: String,
        query: [URLQueryItem] = [],
        body: (any Encodable)? = nil,
        authorized: Bool = true
    ) async throws -> T? {
        var url = baseURL.appending(path: "v1/\(path)")
        if !query.isEmpty {
            url.append(queryItems: query)
        }
        var request = URLRequest(url: url)
        request.httpMethod = method
        if let body {
            request.httpBody = try YakJSON.makeEncoder().encode(body)
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        }

        var token: String?
        if authorized {
            token = try await tokenStore.load()?.accessToken
            if let token {
                request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization")
            }
        }
        var (data, response) = try await transport.send(request)
        if response.statusCode == 401, let token {
            try await reissue(replacing: token)
            let fresh = try await tokenStore.load()?.accessToken
            request.setValue(fresh.map { "Bearer \($0)" }, forHTTPHeaderField: "Authorization")
            (data, response) = try await transport.send(request)
            if response.statusCode == 401 {
                try await expire()
            }
        }
        return try decode(data, status: response.statusCode)
    }

    /// 디코딩 오류에는 응답의 일부(닉네임, 초대 코드)가 들어 있어 버린다
    private func decode<T: Decodable>(_ data: Data, status: Int) throws -> T? {
        let decoder = YakJSON.makeDecoder()
        if (200 ..< 300).contains(status) {
            guard let envelope = try? decoder.decode(Wire.Envelope<T>.self, from: data) else { throw ApiError.server }
            return envelope.data
        }
        let body = (try? decoder.decode(Wire.ErrorEnvelope.self, from: data))?.error
        let code = body?.code ?? ""
        throw Failure(code: code, error: Self.error(status: status, code: code, until: body?.data?.blockedUntil))
    }

    private static func error(status: Int, code: String, until: Date?) -> ApiError {
        switch code {
        case "MEMBER_ALREADY_SIGNED_UP": return .alreadySignedUp
        case "FAMILY_BANNED": return .familyBanned
        case "FAMILY_INVITE_ATTEMPT_LIMITED": return until.map { .inviteLimited(until: $0) } ?? .server
        case "FAMILY_NEXT_LEADER_REQUIRED": return .nextLeaderRequired
        case "PET_NAME_DUPLICATED": return .petNameDuplicated
        case "PET_HAS_RECORDS": return .petHasRecords
        case "MEDICINE_NAME_DUPLICATED": return .medicationNameDuplicated
        case "PRESCRIPTION_ALREADY_ACTIVE": return .prescriptionAlreadyActive
        default: break
        }
        switch status {
        case 400: return .badRequest
        case 401: return .unauthorized
        case 403: return .forbidden
        case 404: return .notFound
        case 409: return .conflict(.stale)
        default: return .server
        }
    }

    // MARK: - 토큰

    /// 재발급은 리프레시 토큰을 바꾸므로 동시에 온 401은 하나를 같이 기다린다
    private func reissue(replacing stale: String) async throws {
        if let refreshing {
            return try await refreshing.value
        }
        let task = Task {
            defer { refreshing = nil }
            guard let tokens = try await tokenStore.load() else { try await expire() }
            // 그사이 다른 요청이 바꿨으면 그대로 다시 보낸다
            guard tokens.accessToken == stale else { return }
            do {
                let fresh: Wire.Tokens? = try await call(
                    "POST", "auth/reissue",
                    body: WireBody.Refresh(refreshToken: tokens.refreshToken),
                    authorized: false
                )
                guard let fresh else { throw ApiError.server }
                // 재발급하는 사이에 로그아웃했으면 되살리지 않는다
                guard try await tokenStore.load()?.refreshToken == tokens.refreshToken else {
                    throw ApiError.unauthorized
                }
                try await tokenStore.save(fresh.model)
            } catch let failure as Failure where failure.error == .unauthorized {
                try await expire()
            } catch let failure as Failure {
                throw failure.error
            }
        }
        refreshing = task
        try await task.value
    }

    private func expire() async throws -> Never {
        try? await tokenStore.clear()
        await sessionExpiry.expire()
        throw ApiError.unauthorized
    }
}
