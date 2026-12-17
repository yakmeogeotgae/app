package app.yakmeogeotgae.core.data.api.live

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.ApiConflict
import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.data.api.NudgeWait
import app.yakmeogeotgae.core.data.api.SessionExpiry
import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.data.auth.SignupResult
import app.yakmeogeotgae.core.data.auth.TokenStore
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.core.domain.model.AppNotice
import app.yakmeogeotgae.core.domain.model.BannedMember
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseDayMark
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.FamilyMember
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.NextLeader
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.pet.PetIcons
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.serializer
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Retrofit
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap

/**
 * 실제 서버의 API(`shared/openapi.yaml`, spec #44). iOS `LiveApiClient`와 같다.
 * 백엔드의 경로에는 [ApiClient]가 받지 않는 `familyId`, `petId`가 있어, 앞서 읽은 목록에서 기억한다.
 */
class LiveApiClient(
    baseUrl: String,
    private val tokenStore: TokenStore,
    private val clock: Clock,
) : ApiClient {
    override val sessionExpiry = SessionExpiry()

    private val json =
        Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            encodeDefaults = true
        }

    // 본문과 헤더에 토큰이 있어 로그 인터셉터와 캐시를 두지 않는다
    private val service: YakService =
        Retrofit
            .Builder()
            .baseUrl(baseUrl.trimEnd('/') + "/v1/")
            .client(OkHttpClient.Builder().callTimeout(Duration.ofSeconds(TIMEOUT_SECONDS)).build())
            .build()
            .create(YakService::class.java)

    private val reissuing = Mutex()
    private var pending: Deferred<Unit>? = null
    private val scope = CoroutineScope(SupervisorJob())
    private val revived = ConcurrentHashMap.newKeySet<String>()
    private val petFamilies = ConcurrentHashMap<String, String>()
    private val medicationFamilies = ConcurrentHashMap<String, String>()
    private val knownPrescriptions = ConcurrentHashMap<String, Pair<String, Prescription>>()
    private val knownDoses = ConcurrentHashMap<String, Pair<String, Dose>>()

    // 로그인과 회원

    /** 백엔드에 안내 API가 없다(spec #44 "백엔드에 없는 것") */
    override suspend fun appNotice(): AppNotice = AppNotice()

    override suspend fun login(
        provider: SocialProvider,
        providerToken: String,
    ): LoginResult =
        try {
            val tokens =
                call(POST, "auth/login", body(LoginBody(provider.name, providerToken)), authorized = false)
                    .data<TokensDto>()
            sessionExpiry.clear()
            LoginResult.SignedIn(AuthTokens(tokens.accessToken, tokens.refreshToken))
        } catch (failure: Failure) {
            if (failure.code != "MEMBER_NOT_SIGNED_UP") throw failure.error
            LoginResult.NeedsSignup
        }

    override suspend fun signup(request: SignupRequest): SignupResult {
        val response =
            api<SignUpDto>(
                POST,
                "members",
                body(
                    SignUpBody(
                        provider = request.provider.name,
                        providerToken = request.providerToken,
                        nickname = request.nickname,
                        profileIcon = WireIcon.value(request.profileIcon, ProfileIcons.all),
                        termsAgreed = request.termsAgreed,
                        privacyAgreed = request.privacyAgreed,
                        ageConfirmed = request.ageConfirmed,
                    ),
                ),
                authorized = false,
            )
        sessionExpiry.clear()
        return SignupResult(AuthTokens(response.accessToken, response.refreshToken), response.member.model())
    }

    override suspend fun me(): Member = api<MemberDto>(GET, "members/me").model()

    override suspend fun updateProfile(
        nickname: String,
        icon: String,
    ): Member = api<MemberDto>(PATCH, "members/me", body(ProfileBody(nickname, WireIcon.value(icon, ProfileIcons.all)))).model()

    override suspend fun logout(refreshToken: String) = send(POST, "auth/logout", body(RefreshBody(refreshToken)), authorized = false)

    override suspend fun registerDeviceToken(
        refreshToken: String,
        deviceToken: String,
    ) = send(PUT, "device-token", body(DeviceBody(refreshToken, deviceToken)), authorized = false)

    override suspend fun withdraw(nextLeaders: List<NextLeader>) =
        send(DELETE, "members/me", body(WithdrawBody(nextLeaders.map { LeaderBody(number(it.familyId), number(it.memberId)) })))

    // 가족과 구성원

    override suspend fun families(): List<Family> = coroutineScope { list<FamilyDto>("families").map { async { model(it) } }.awaitAll() }

    override suspend fun createFamily(name: String): Family = model(api(POST, "families", body(NameBody(name))))

    override suspend fun renameFamily(
        familyId: String,
        name: String,
    ): Family = model(api(PATCH, "families/$familyId", body(NameBody(name))))

    override suspend fun deleteFamily(familyId: String) = send(DELETE, "families/$familyId")

    override suspend fun members(familyId: String): List<FamilyMember> =
        memberList(familyId).map {
            FamilyMember(it.id.toString(), it.nickname, it.profileIcon?.let(WireIcon::profile), it.leader, joinedAt = null)
        }

    override suspend fun checkInvite(code: String): InviteCheck {
        val found = api<InvitedDto>(POST, "invite-code-checks", body(CodeBody(code)))
        return InviteCheck(found.id.toString(), found.name, found.joined)
    }

    override suspend fun joinFamily(
        familyId: String,
        code: String,
    ): Family = model(api(POST, "families/$familyId/members", body(CodeBody(code))))

    override suspend fun removeMember(
        familyId: String,
        memberId: String,
    ) = send(DELETE, "families/$familyId/members/$memberId")

    override suspend fun bans(familyId: String): List<BannedMember> =
        list<MemberDto>("families/$familyId/bans").map {
            BannedMember(it.id.toString(), it.nickname, it.profileIcon?.let(WireIcon::profile), bannedAt = null)
        }

    override suspend fun unban(
        familyId: String,
        memberId: String,
    ) = send(DELETE, "families/$familyId/bans/$memberId")

    override suspend fun removalNotices(): List<RemovalNotice> =
        list<RemovalDto>("removal-notices").map { RemovalNotice(it.familyId.toString(), it.familyName) }

    override suspend fun confirmRemovalNotice(familyId: String) = send(DELETE, "removal-notices/$familyId")

    override suspend fun invite(familyId: String): Invite? =
        optional<InviteDto>(GET, "families/$familyId/invite-code")?.let { Invite(it.code, it.expiresAt) }

    override suspend fun createInvite(familyId: String): Invite =
        api<InviteDto>(POST, "families/$familyId/invite-code").let { Invite(it.code, it.expiresAt) }

    // 반려동물

    override suspend fun pets(familyId: String): List<Pet> {
        val pets =
            coroutineScope {
                val living = async { list<PetDto>("families/$familyId/pets").map { it.model(familyId, starred = false) } }
                val starred = async { list<PetDto>("families/$familyId/star-pets").map { it.model(familyId, starred = true) } }
                living.await() + starred.await()
            }
        return pets.onEach { petFamilies[it.id] = familyId }
    }

    override suspend fun registerPet(
        familyId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): Pet {
        val pet = api<PetDto>(POST, "families/$familyId/pets", petBody(species, name, icon))
        petFamilies[pet.id.toString()] = familyId
        return pet.model(familyId, starred = false)
    }

    override suspend fun updatePet(
        familyId: String,
        petId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): Pet = api<PetDto>(PATCH, "families/$familyId/pets/$petId", petBody(species, name, icon)).model(familyId, starred = false)

    override suspend fun deletePet(
        familyId: String,
        petId: String,
    ) = send(DELETE, "families/$familyId/pets/$petId")

    override suspend fun starPet(
        familyId: String,
        petId: String,
    ) = send(POST, "families/$familyId/star-pets", body(PetIdBody(number(petId))))

    override suspend fun unstarPet(
        familyId: String,
        petId: String,
    ) = send(DELETE, "families/$familyId/star-pets/$petId")

    // 약과 처방

    override suspend fun medications(familyId: String): List<Medication> =
        list<MedicineDto>("families/$familyId/medicines").map {
            medicationFamilies[it.id.toString()] = familyId
            it.model(familyId)
        }

    override suspend fun createMedication(
        familyId: String,
        name: String,
        unit: DoseUnit,
        memo: String?,
    ): Medication {
        val medicine = api<MedicineDto>(POST, "families/$familyId/medicines", body(MedicineBody(name, unit, memo)))
        medicationFamilies[medicine.id.toString()] = familyId
        return medicine.model(familyId)
    }

    override suspend fun updateMedication(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String?,
    ): Medication {
        val familyId = known(medicationFamilies[medicationId])
        val path = "families/$familyId/medicines/$medicationId"
        return api<MedicineDto>(PUT, path, body(MedicineBody(name, unit, memo))).model(familyId)
    }

    override suspend fun deleteMedication(medicationId: String) {
        val familyId = known(medicationFamilies[medicationId])
        send(DELETE, "families/$familyId/medicines/$medicationId")
    }

    /** 서버는 별이 된 아이의 처방 요청에 404를 주므로 함께 있는 아이만 읽는다 */
    override suspend fun prescriptions(familyId: String): List<Prescription> {
        val living = list<PetDto>("families/$familyId/pets").map { it.id.toString() }
        living.forEach { petFamilies[it] = familyId }
        return coroutineScope {
            living
                .map { async { list<PrescriptionDto>("families/$familyId/pets/$it/prescriptions") } }
                .awaitAll()
                .flatten()
                .map { remember(it, familyId) }
        }
    }

    override suspend fun createPrescription(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft,
    ): Prescription {
        val familyId = known(petFamilies[petId])
        val request =
            PrescriptionBody.of(
                draft.repeat,
                draft.times,
                draft.endDate,
                medicineId = number(medicationId),
                startDate = draft.startDate,
            )
        return remember(api(POST, "families/$familyId/pets/$petId/prescriptions", body(request)), familyId)
    }

    override suspend fun updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?,
    ): Prescription {
        val (familyId, old) = known(knownPrescriptions[prescriptionId])
        val request = PrescriptionBody.of(draft.repeat, draft.times, draft.endDate, nextDoseDate = nextDoseDate)
        return remember(api(PUT, path(familyId, old), body(request)), familyId)
    }

    override suspend fun endPrescription(prescriptionId: String) {
        val (familyId, old) = known(knownPrescriptions[prescriptionId])
        send(
            POST,
            "families/$familyId/pets/${old.petId}/ended-prescriptions",
            body(PrescriptionIdBody(number(prescriptionId))),
        )
    }

    /** 서버의 다시 먹이기는 끝나는 날을 받지 않아, 정한 날이 있으면 이어서 수정한다 */
    override suspend fun reactivatePrescription(
        prescriptionId: String,
        endDate: LocalDate?,
    ) {
        val (familyId, old) = known(knownPrescriptions[prescriptionId])
        // 끝나는 날을 보내다 실패한 뒤의 `다시 시도`는 살리기를 건너뛴다
        if (prescriptionId !in revived) {
            send(DELETE, "families/$familyId/pets/${old.petId}/ended-prescriptions/$prescriptionId")
        }
        if (endDate == null) {
            revived.remove(prescriptionId)
            return
        }
        revived.add(prescriptionId)
        val nextDoseDate = if (old.repeat is RepeatRule.EveryNDays) today().plusDays(1) else null
        val request = PrescriptionBody.of(old.repeat, old.times, endDate, nextDoseDate = nextDoseDate)
        send(PUT, path(familyId, old), body(request))
        revived.remove(prescriptionId)
    }

    override suspend fun deletePrescription(prescriptionId: String) {
        val (familyId, old) = known(knownPrescriptions[prescriptionId])
        send(DELETE, path(familyId, old))
    }

    // 복용

    override suspend fun doses(
        familyId: String,
        date: LocalDate,
    ): List<Dose> =
        list<DoseDto>("families/$familyId/doses?date=$date")
            .map { it.model() }
            .onEach { knownDoses[it.id] = familyId to it }

    override suspend fun doseMarks(
        familyId: String,
        month: YearMonth,
        petId: String?,
    ): List<DoseDayMark> {
        val pet = petId?.let { "&petId=$it" }.orEmpty()
        return list("families/$familyId/dose-marks?month=$month$pet")
    }

    override suspend fun give(
        doseId: String,
        givenAt: Instant?,
    ): Dose = record(doseId, "record", body(GiveBody()))

    override suspend fun skip(
        doseId: String,
        reason: String?,
    ): Dose = record(doseId, "skip", body(SkipBody(reason)))

    override suspend fun cancelRecord(doseId: String): Dose {
        val known = known(knownDoses[doseId])
        send(DELETE, "families/${known.first}/doses/$doseId/record")
        // 서버에서는 취소됐으므로 다시 읽지 못해도 실패로 알리지 않는다
        return try {
            reload(known)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cleared =
                known.second.copy(
                    status = DoseStatus.PENDING,
                    recordedBy = null,
                    recordedAt = null,
                    givenAt = null,
                    skipReason = null,
                    history = emptyList(),
                )
            knownDoses[doseId] = known.first to cleared
            cleared
        }
    }

    override suspend fun nudgeWaits(familyId: String): List<NudgeWait> {
        val now = clock.instant()
        return list<ReceiverDto>("families/$familyId/nudge-receivers").mapNotNull { receiver ->
            val until = receiver.availableAt?.takeIf { it > now } ?: return@mapNotNull null
            val millis = Duration.between(now, until).toMillis()
            NudgeWait(receiver.memberId.toString(), ((millis + MILLIS - 1) / MILLIS).toInt())
        }
    }

    override suspend fun nudge(
        doseId: String,
        recipientIds: List<String>,
        message: String,
    ) {
        val familyId = known(knownDoses[doseId]).first
        val phrase =
            when (message) {
                "약 먹일 시간이에요" -> "TIME_TO_GIVE"
                "먹였으면 기록해 주세요" -> "RECORD_IF_GIVEN"
                else -> "TAKE_CARE"
            }
        try {
            call(POST, "families/$familyId/doses/$doseId/nudges", body(NudgeBody(recipientIds.map(::number), phrase)))
        } catch (failure: Failure) {
            if (failure.code != "NUDGE_RECEIVER_WAITING") throw failure.error
            throw ApiError.NudgeCooldown(nudgeWaits(familyId))
        }
    }

    // 도우미

    private suspend fun record(
        doseId: String,
        action: String,
        request: RequestBody,
    ): Dose {
        val known = known(knownDoses[doseId])
        val (familyId, old) = known
        val record =
            try {
                call(POST, "families/$familyId/doses/$doseId/$action", request).data<RecordDto>()
            } catch (failure: Failure) {
                if (failure.code != "DOSE_ALREADY_RECORDED") throw failure.error
                val first = reload(known).activeRecord ?: throw ApiError.Conflict(ApiConflict.Stale)
                throw ApiError.Conflict(ApiConflict.AlreadyRecorded(first))
            }
        val recorded =
            old.copy(
                status = if (record.type == DoseRecordKind.GIVEN) DoseStatus.GIVEN else DoseStatus.SKIPPED,
                recordedBy = record.memberId,
                recordedAt = record.recordedAt,
                givenAt = null,
                skipReason = record.reason,
                history = listOf(record.model()),
            )
        knownDoses[doseId] = familyId to recorded
        return recorded
    }

    private suspend fun reload(known: Pair<String, Dose>): Dose {
        val (familyId, old) = known
        return doses(familyId, FamilyCalendar.date(old.scheduledAt)).firstOrNull { it.id == old.id } ?: throw ApiError.NotFound
    }

    private suspend fun model(family: FamilyDto): Family {
        val members = memberList(family.id.toString())
        val leader =
            members
                .firstOrNull { it.leader }
                ?.id
                ?.toString()
                .orEmpty()
        return Family(family.id.toString(), family.name, leader, members.map { it.model() })
    }

    private suspend fun memberList(familyId: String): List<MemberDto> = list("families/$familyId/members")

    private fun petBody(
        species: PetSpecies,
        name: String,
        icon: String,
    ) = body(PetBody(species, name, WireIcon.value(icon, PetIcons.icons(species))))

    private fun remember(
        dto: PrescriptionDto,
        familyId: String,
    ): Prescription = dto.model().also { knownPrescriptions[it.id] = familyId to it }

    private fun path(
        familyId: String,
        prescription: Prescription,
    ) = "families/$familyId/pets/${prescription.petId}/prescriptions/${prescription.id}"

    private fun today(): LocalDate = FamilyCalendar.date(clock.instant())

    /** 앞서 읽지 않은 id는 서버에 없는 것과 같다 */
    private fun <T : Any> known(value: T?): T = value ?: throw ApiError.NotFound

    private fun number(id: String): Long = id.toLongOrNull() ?: throw ApiError.NotFound

    // 요청

    /** 서버가 거절한 응답. 코드로 갈라야 하는 곳이 있어 [ApiError]로 바꾸기 전에 들고 있는다 */
    private class Failure(
        val code: String,
        val error: ApiError,
    ) : Exception(null, null, false, false)

    private class Success(
        private val json: Json,
        private val text: String,
    ) {
        /** 디코딩 오류에는 응답의 일부(닉네임, 초대 코드)가 들어 있어 버린다 */
        fun <T> dataOrNull(serializer: KSerializer<T>): T? =
            try {
                json.decodeFromString(Envelope.serializer(serializer), text).data
            } catch (_: SerializationException) {
                throw ApiError.Server
            } catch (_: IllegalArgumentException) {
                throw ApiError.Server
            }

        inline fun <reified T> data(): T = dataOrNull(serializer<T>()) ?: throw ApiError.Server
    }

    private inline fun <reified T> body(value: T): RequestBody = json.encodeToString(serializer<T>(), value).toRequestBody(JSON)

    /** `data`가 있어야 하는 요청 */
    private suspend inline fun <reified T> api(
        method: String,
        path: String,
        request: RequestBody? = null,
        authorized: Boolean = true,
    ): T = optional<T>(method, path, request, authorized) ?: throw ApiError.Server

    private suspend inline fun <reified T> optional(
        method: String,
        path: String,
        request: RequestBody? = null,
        authorized: Boolean = true,
    ): T? =
        try {
            call(method, path, request, authorized).dataOrNull(serializer<T>())
        } catch (failure: Failure) {
            throw failure.error
        }

    private suspend inline fun <reified T> list(path: String): List<T> =
        try {
            call(GET, path).dataOrNull(ListSerializer(serializer<T>())) ?: throw ApiError.Server
        } catch (failure: Failure) {
            throw failure.error
        }

    /** `data`를 읽지 않는 요청 */
    private suspend fun send(
        method: String,
        path: String,
        request: RequestBody? = null,
        authorized: Boolean = true,
    ) {
        try {
            call(method, path, request, authorized)
        } catch (failure: Failure) {
            throw failure.error
        }
    }

    private suspend fun call(
        method: String,
        path: String,
        request: RequestBody? = null,
        authorized: Boolean = true,
    ): Success {
        val token = if (authorized) tokenStore.load()?.accessToken else null
        var response = execute(method, path, request, token)
        if (response.code() == UNAUTHORIZED && token != null) {
            reissue(token)
            response = execute(method, path, request, tokenStore.load()?.accessToken)
            if (response.code() == UNAUTHORIZED) expire()
        }
        if (response.isSuccessful) return Success(json, response.body()?.string().orEmpty())
        throw failure(response.code(), response.errorBody()?.string().orEmpty())
    }

    private suspend fun execute(
        method: String,
        path: String,
        request: RequestBody?,
        token: String?,
    ): retrofit2.Response<okhttp3.ResponseBody> {
        val authorization = token?.let { "Bearer $it" }
        val body = request ?: ByteArray(0).toRequestBody()
        return when (method) {
            GET -> service.get(path, authorization)
            POST -> service.post(path, authorization, body)
            PUT -> service.put(path, authorization, body)
            PATCH -> service.patch(path, authorization, body)
            else -> service.delete(path, authorization, body)
        }
    }

    private fun failure(
        status: Int,
        text: String,
    ): Failure {
        val body = runCatching { json.decodeFromString(ErrorEnvelope.serializer(), text).error }.getOrNull()
        val code = body?.code.orEmpty()
        val until = body?.data?.let { runCatching { json.decodeFromJsonElement<BlockedDto>(it).blockedUntil }.getOrNull() }
        return Failure(code, error(status, code, until))
    }

    private fun error(
        status: Int,
        code: String,
        until: Instant?,
    ): ApiError =
        when (code) {
            "MEMBER_ALREADY_SIGNED_UP" -> ApiError.AlreadySignedUp
            "FAMILY_BANNED" -> ApiError.FamilyBanned
            "FAMILY_INVITE_ATTEMPT_LIMITED" -> until?.let { ApiError.InviteLimited(it) } ?: ApiError.Server
            "FAMILY_NEXT_LEADER_REQUIRED" -> ApiError.NextLeaderRequired
            "PET_NAME_DUPLICATED" -> ApiError.PetNameDuplicated
            "PET_HAS_RECORDS" -> ApiError.PetHasRecords
            "MEDICINE_NAME_DUPLICATED" -> ApiError.MedicationNameDuplicated
            "PRESCRIPTION_ALREADY_ACTIVE" -> ApiError.PrescriptionAlreadyActive
            else ->
                when (status) {
                    BAD_REQUEST -> ApiError.BadRequest
                    UNAUTHORIZED -> ApiError.Unauthorized
                    FORBIDDEN -> ApiError.Forbidden
                    NOT_FOUND -> ApiError.NotFound
                    CONFLICT -> ApiError.Conflict(ApiConflict.Stale)
                    else -> ApiError.Server
                }
        }

    // 토큰

    /**
     * 재발급은 리프레시 토큰을 바꾸므로 동시에 온 401은 하나를 같이 기다린다. 성공과 실패를 함께 받는다.
     * 요청한 코루틴이 취소돼도 새 토큰을 저장하도록 클라이언트의 범위에서 돈다.
     */
    private suspend fun reissue(stale: String) {
        val task =
            reissuing.withLock {
                pending?.takeIf { it.isActive } ?: scope.async { replace(stale) }.also { pending = it }
            }
        task.await()
    }

    private suspend fun replace(stale: String) {
        // 비었으면 그사이 로그아웃했거나 이미 만료를 알렸다
        val tokens = tokenStore.load() ?: throw ApiError.Unauthorized
        // 그사이 다른 요청이 바꿨으면 그대로 다시 보낸다
        if (tokens.accessToken != stale) return
        val fresh =
            try {
                call(POST, "auth/reissue", body(RefreshBody(tokens.refreshToken)), authorized = false).data<TokensDto>()
            } catch (failure: Failure) {
                if (failure.error == ApiError.Unauthorized) expire()
                throw failure.error
            }
        // 재발급하는 사이에 로그아웃했으면 되살리지 않는다
        if (tokenStore.load()?.refreshToken != tokens.refreshToken) throw ApiError.Unauthorized
        tokenStore.save(AuthTokens(fresh.accessToken, fresh.refreshToken))
    }

    private suspend fun expire(): Nothing {
        tokenStore.clear()
        sessionExpiry.expire()
        throw ApiError.Unauthorized
    }

    private companion object {
        const val GET = "GET"
        const val POST = "POST"
        const val PUT = "PUT"
        const val PATCH = "PATCH"
        const val DELETE = "DELETE"
        const val TIMEOUT_SECONDS = 15L
        const val MILLIS = 1000L
        const val BAD_REQUEST = 400
        const val UNAUTHORIZED = 401
        const val FORBIDDEN = 403
        const val NOT_FOUND = 404
        const val CONFLICT = 409
        val JSON = "application/json".toMediaType()
    }
}
