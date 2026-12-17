package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.data.auth.SignupResult
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.medication.MedicationRules
import app.yakmeogeotgae.core.domain.medication.PrescriptionDraft
import app.yakmeogeotgae.core.domain.medication.PrescriptionRules
import app.yakmeogeotgae.core.domain.medication.occurs
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.core.domain.model.AppNotice
import app.yakmeogeotgae.core.domain.model.BannedMember
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseDayMark
import app.yakmeogeotgae.core.domain.model.DoseMark
import app.yakmeogeotgae.core.domain.model.DoseRecord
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
import app.yakmeogeotgae.core.domain.model.isOngoing
import app.yakmeogeotgae.core.domain.pet.PetIcons
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * 백엔드가 준비되기 전의 ApiClient. 서버의 판정을 [TimeRules]로 흉내 낸다.
 * 시드는 [MockData](콩이네, 자취방, 본가)이고, 409·429·403·404·400을 실제와 같은 조건에서 낸다.
 * 요청은 [Mutex]로 하나씩 처리한다.
 *
 * @param clock 기본은 기기 시계. 시안을 재현하려면 `Clock.fixed(MockData.designTime, ZoneOffset.UTC)`
 * @param currentMemberId 로그인한 회원. 기본은 가족장 태풍
 * @param socialAccountSignedUp 로그인하는 소셜 계정이 이미 회원인지. `false`면 로그인이 가입을 요구한다
 * @param failure 정하면 로그인, 가입, 가족 읽기, 가족과 반려동물 요청이 이 오류를 던진다
 */
class MockApiClient(
    private val clock: Clock = Clock.systemUTC(),
    private var currentMemberId: String = MockData.ID.TAEPUNG,
    private var socialAccountSignedUp: Boolean = true,
    failure: Exception? = null,
    private val scenario: MockScenario = MockScenario.DESIGN,
) : ApiClient {
    private val mutex = Mutex()

    override val sessionExpiry = SessionExpiry()

    /** 디버그 상황: 로그인 만료와 앱 안내 */
    private var isSessionExpired = false
    private var notice = AppNotice()

    /** 가입으로 생긴 회원. 속한 가족이 없다 */
    private var signedUpMember: Member? = null

    /** 정하면 로그인, 가입, 가족 읽기가 이 오류를 던진다. 오프라인과 5xx를 재현한다 */
    private var simulatedFailure: Exception? = failure

    /** 정하면 가족 읽기만 이 오류를 던진다. 로그인 뒤 갈 곳을 정하지 못한 경우를 재현한다 */
    private var simulatedFamiliesFailure: Exception? = null
    private var seed: MockData.Seed = MockData.seed(clock.instant(), scenario)

    /** 받는 사람마다 마지막으로 잔소리를 받은 시각(NOTI-16). 복용은 콩이네에만 있다. */
    private val lastNudgeReceivedAt =
        mutableMapOf<String, Instant>().apply {
            // C2 시안: 아빠는 4분 전에 받아서 6분이 남았다
            if (scenario == MockScenario.NUDGE_WAITING) put(MockData.ID.DAD, clock.instant().minusSeconds(240))
        }

    /** 회원별 확인하지 않은 내보내짐 안내(NOTI-6) */
    private val notices = mutableMapOf<String, MutableList<RemovalNotice>>()

    /** 회원별 최근 틀린 코드 입력 시각과 풀리는 시각(FAM-21, 백엔드 spec 63) */
    private val inviteFailures = mutableMapOf<String, List<Instant>>()
    private val inviteBlockedUntil = mutableMapOf<String, Instant>()

    /** 탈퇴한 회원 */
    private val withdrawn = mutableSetOf<String>()

    /** 새로 만든 가족과 반려동물의 번호 */
    private var nextId = 1

    // 로그인과 가입

    override suspend fun login(
        provider: SocialProvider,
        providerToken: String,
    ): LoginResult =
        mutex.withLock {
            simulatedFailure?.let { throw it }
            isSessionExpired = false
            sessionExpiry.clear()
            if (socialAccountSignedUp) LoginResult.SignedIn(mockTokens(currentMemberId)) else LoginResult.NeedsSignup
        }

    /** 서버와 같은 규칙으로 검사한다(MEM-7, MEM-8, MEM-11, MEM-13, 백엔드 spec 15). */
    override suspend fun signup(request: SignupRequest): SignupResult =
        mutex.withLock {
            simulatedFailure?.let { throw it }
            val valid =
                request.termsAgreed &&
                    request.privacyAgreed &&
                    request.ageConfirmed &&
                    NicknameRules.validate(request.nickname) == null &&
                    request.profileIcon in ProfileIcons.all
            if (!valid) throw ApiError.BadRequest
            if (socialAccountSignedUp) throw ApiError.AlreadySignedUp
            val member = Member(MockData.ID.NEW_MEMBER, nickname = NicknameRules.normalize(request.nickname), icon = request.profileIcon)
            signedUpMember = member
            currentMemberId = member.id
            socialAccountSignedUp = true
            SignupResult(mockTokens(member.id), member)
        }

    // 읽기

    override suspend fun me(): Member = mutex.withLock { currentMember() }

    override suspend fun updateProfile(
        nickname: String,
        icon: String,
    ): Member =
        mutex.withLock {
            failIfSimulated()
            if (currentMemberId in withdrawn) throw ApiError.NotFound
            if (NicknameRules.validate(nickname) != null || icon !in ProfileIcons.all) throw ApiError.BadRequest
            val updated = Member(currentMemberId, NicknameRules.normalize(nickname), icon)
            if (signedUpMember?.id == currentMemberId) signedUpMember = updated

            fun List<Member>.replacing() = map { if (it.id == updated.id) updated else it }
            seed =
                seed.copy(
                    members = seed.members.replacing(),
                    families = seed.families.map { it.copy(members = it.members.replacing()) },
                )
            updated
        }

    /** 목은 리프레시 토큰을 기록하지 않아 바꿀 것이 없다(백엔드 spec 17 AC-6). */
    override suspend fun logout(refreshToken: String) {
        mutex.withLock { failIfSimulated() }
    }

    /** 테스트가 확인하는 등록. (리프레시 토큰, FCM 토큰) */
    val registeredDevices = mutableListOf<Pair<String, String>>()

    override suspend fun registerDeviceToken(
        refreshToken: String,
        deviceToken: String,
    ) {
        mutex.withLock {
            failIfSimulated()
            registeredDevices += refreshToken to deviceToken
        }
    }

    /**
     * 다음 가족장이 필요한 가족을 모두 담지 않았거나, 담은 회원이 그 가족의 다른 구성원이 아니면 409다.
     * 혼자인 가족은 지우고, 다른 가족은 나를 빼고 담은 회원을 가족장으로 한다(FAM-22, 백엔드 spec 65).
     */
    override suspend fun withdraw(nextLeaders: List<NextLeader>) {
        mutex.withLock {
            failIfSimulated()
            if (currentMemberId in withdrawn) throw ApiError.NotFound
            val me = currentMemberId
            val next =
                seed.families
                    .filter { it.leaderId == me && isMine(it) && it.members.size > 1 }
                    .associate { family ->
                        val leader = nextLeaders.firstOrNull { it.familyId == family.id }?.memberId
                        if (leader == null || leader == me || family.members.none { it.id == leader }) {
                            throw ApiError.NextLeaderRequired
                        }
                        family.id to leader
                    }
            val alone = seed.families.filter { family -> isMine(family) && family.members.all { it.id == me } }.map { it.id }
            seed =
                seed.copy(
                    families =
                        seed.families
                            .filterNot { it.id in alone }
                            .map { family ->
                                if (!isMine(family)) {
                                    family
                                } else {
                                    family.copy(
                                        leaderId = next[family.id] ?: family.leaderId,
                                        members = family.members.filterNot { it.id == me },
                                    )
                                }
                            },
                    invites = seed.invites - alone.toSet(),
                )
            withdrawn += me
        }
    }

    /** 지금 회원이 속한 가족. 가입한 직후의 회원은 없다. 모르는 회원이면 401이다. */
    override suspend fun families(): List<Family> =
        mutex.withLock {
            failIfSessionExpired()
            (simulatedFailure ?: simulatedFamiliesFailure)?.let { throw it }
            currentMember()
            seed.families.filter(::isMine)
        }

    override suspend fun pets(familyId: String): List<Pet> =
        mutex.withLock {
            requireMember(familyId)
            seed.pets.filter { it.familyId == familyId }
        }

    /** 약과 처방은 콩이네에만 있다. 다른 가족은 빈 목록이다. */
    override suspend fun medications(familyId: String): List<Medication> =
        mutex.withLock {
            requireMember(familyId)
            seed.medications.filter { it.familyId == familyId }
        }

    override suspend fun prescriptions(familyId: String): List<Prescription> =
        mutex.withLock {
            requireMember(familyId)
            val petIds =
                seed.pets
                    .filter { it.familyId == familyId }
                    .map { it.id }
                    .toSet()
            seed.prescriptions.filter { it.petId in petIds }.map { it.copy(hasRecords = hasRecords(it.id)) }
        }

    override suspend fun doses(
        familyId: String,
        date: LocalDate,
    ): List<Dose> =
        mutex.withLock {
            if (!hasSeed(familyId)) return@withLock emptyList()
            val now = clock.instant()
            seed.doses
                .filter { FamilyCalendar.date(it.scheduledAt) == date }
                .sortedBy { it.scheduledAt }
                .map { withCurrentStatus(it, now) }
        }

    override suspend fun doseMarks(
        familyId: String,
        month: YearMonth,
        petId: String?,
    ): List<DoseDayMark> =
        mutex.withLock {
            failIfSimulated()
            if (petId != null && seed.pets.none { it.id == petId && it.familyId == familyId }) throw ApiError.NotFound
            if (!hasSeed(familyId)) return@withLock emptyList()
            val now = clock.instant()
            val starred =
                seed.pets
                    .filter { it.starredAt != null }
                    .map { it.id }
                    .toSet()
            seed.doses
                .filter { dose ->
                    YearMonth.from(FamilyCalendar.date(dose.scheduledAt)) == month &&
                        if (petId != null) dose.petId == petId else dose.petId !in starred
                }.groupBy { FamilyCalendar.date(it.scheduledAt) }
                .mapNotNull { (date, doses) ->
                    val statuses = doses.map { withCurrentStatus(it, now).status }
                    when {
                        DoseStatus.MISSED in statuses -> DoseDayMark(date, DoseMark.MISSED)
                        statuses.all { it == DoseStatus.GIVEN || it == DoseStatus.SKIPPED } -> DoseDayMark(date, DoseMark.COMPLETED)
                        else -> null
                    }
                }.sortedBy { it.date }
        }

    /** 가족장만 본다. 만료된 코드는 null이다(FAM-9, 백엔드 spec 89 AC-2). */
    override suspend fun invite(familyId: String): Invite? =
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            usableCode(familyId)?.let { seed.invites[familyId] }
        }

    override suspend fun members(familyId: String): List<FamilyMember> =
        mutex.withLock {
            failIfSimulated()
            requireMember(familyId)
            val family = seed.families.first { it.id == familyId }
            family.members.map { member ->
                FamilyMember(
                    id = member.id,
                    nickname = member.nickname,
                    icon = member.icon,
                    leader = member.id == family.leaderId,
                    joinedAt = seed.joinedAt[familyId]?.get(member.id),
                )
            }
        }

    // 기록

    override suspend fun give(
        doseId: String,
        givenAt: Instant?,
    ): Dose =
        mutex.withLock {
            recordFirstForConflict(doseId)
            val (index, dose) = findDose(doseId)
            val now = clock.instant()
            dose.activeRecord?.let { throw ApiError.Conflict(ApiConflict.AlreadyRecorded(it)) }
            if (!TimeRules.canRecord(dose.scheduledAt, now)) throw ApiError.Conflict(ApiConflict.Stale)
            if (givenAt != null) {
                val range = TimeRules.givenTimeRange(dose.scheduledAt, now)
                if (range == null || givenAt !in range) throw ApiError.BadRequest
            }
            val record = DoseRecord(DoseRecordKind.GIVEN, currentMemberId, now, givenAt = givenAt, skipReason = null, canceledAt = null)
            store(dose.recording(record), index)
        }

    override suspend fun skip(
        doseId: String,
        reason: String?,
    ): Dose =
        mutex.withLock {
            recordFirstForConflict(doseId)
            val (index, dose) = findDose(doseId)
            val now = clock.instant()
            dose.activeRecord?.let { throw ApiError.Conflict(ApiConflict.AlreadyRecorded(it)) }
            if (!TimeRules.canSkip(dose.scheduledAt, now)) throw ApiError.Conflict(ApiConflict.Stale)
            val record = DoseRecord(DoseRecordKind.SKIPPED, currentMemberId, now, givenAt = null, skipReason = reason, canceledAt = null)
            store(dose.recording(record), index)
        }

    override suspend fun cancelRecord(doseId: String): Dose =
        mutex.withLock {
            val (index, dose) = findDose(doseId)
            val now = clock.instant()
            val record = dose.activeRecord ?: throw ApiError.Conflict(ApiConflict.Stale)
            if (record.memberId != currentMemberId) throw ApiError.Forbidden
            if (!TimeRules.canCancel(dose.scheduledAt, now, isRecorder = true)) throw ApiError.Conflict(ApiConflict.Stale)
            val status = TimeRules.statusAfterCancel(dose.scheduledAt, now)
            store(dose.cancelingActiveRecord(now, status), index)
        }

    // 잔소리

    override suspend fun nudgeWaits(familyId: String): List<NudgeWait> =
        mutex.withLock {
            failIfSimulated()
            if (familyId != kongine.id) return@withLock emptyList()
            waits(kongine.members.map { it.id }.filter { it != currentMemberId })
        }

    /** 한 명이라도 대기 중이면 아무에게도 보내지 않는다(NOTI-16, D-163) */
    override suspend fun nudge(
        doseId: String,
        recipientIds: List<String>,
        message: String,
    ) {
        mutex.withLock {
            failIfSimulated()
            val (_, dose) = findDose(doseId)
            val now = clock.instant()
            val memberIds =
                kongine.members
                    .map { it.id }
                    .toSet()
            val validRecipients =
                recipientIds.isNotEmpty() &&
                    recipientIds.toSet().size == recipientIds.size &&
                    recipientIds.all { it in memberIds && it != currentMemberId }
            if (!validRecipients) throw ApiError.BadRequest
            if (dose.activeRecord != null || !TimeRules.canNudge(dose.scheduledAt, now)) {
                throw ApiError.Conflict(ApiConflict.Stale)
            }

            val waiting = waits(recipientIds)
            if (waiting.isNotEmpty()) throw ApiError.NudgeCooldown(waiting)
            recipientIds.forEach { lastNudgeReceivedAt[it] = now }
        }
    }

    private fun waits(memberIds: List<String>): List<NudgeWait> {
        val now = clock.instant()
        return memberIds.mapNotNull { id ->
            val seconds = TimeRules.nudgeWaitSeconds(lastNudgeReceivedAt[id], now)
            if (seconds > 0) NudgeWait(id, seconds) else null
        }
    }

    // 약

    override suspend fun createMedication(
        familyId: String,
        name: String,
        unit: DoseUnit,
        memo: String?,
    ): Medication =
        mutex.withLock {
            failIfSimulated()
            requireMember(familyId)
            val normalized = validatedMedicationName(name, memo, familyId, excluding = null)
            val medication = Medication(newId("medication"), familyId, normalized, unit, memo)
            seed = seed.copy(medications = seed.medications + medication)
            medication
        }

    override suspend fun updateMedication(
        medicationId: String,
        name: String,
        unit: DoseUnit,
        memo: String?,
    ): Medication =
        mutex.withLock {
            failIfSimulated()
            val old = seed.medications.firstOrNull { it.id == medicationId } ?: throw ApiError.NotFound
            requireMember(old.familyId)
            val normalized = validatedMedicationName(name, memo, old.familyId, excluding = medicationId)
            if (isPrescribed(medicationId) && (normalized != old.name || unit != old.unit)) {
                throw ApiError.Conflict(ApiConflict.Stale)
            }
            val medication = old.copy(name = normalized, unit = unit, memo = memo)
            seed = seed.copy(medications = seed.medications.map { if (it.id == medicationId) medication else it })
            medication
        }

    override suspend fun deleteMedication(medicationId: String) {
        mutex.withLock {
            failIfSimulated()
            val medication = seed.medications.firstOrNull { it.id == medicationId } ?: throw ApiError.NotFound
            requireLeader(medication.familyId)
            if (isPrescribed(medicationId)) throw ApiError.Conflict(ApiConflict.Stale)
            seed = seed.copy(medications = seed.medications.filterNot { it.id == medicationId })
        }
    }

    private fun isPrescribed(medicationId: String): Boolean = seed.prescriptions.any { it.medicationId == medicationId }

    /** 이름과 메모의 규칙(RX-10, RX-16). 줄인 이름을 돌려준다. */
    private fun validatedMedicationName(
        name: String,
        memo: String?,
        familyId: String,
        excluding: String?,
    ): String {
        if (MedicationRules.validateName(name) != null || !MedicationRules.isValidMemo(memo.orEmpty())) throw ApiError.BadRequest
        val normalized = MedicationRules.normalize(name)
        val duplicated =
            seed.medications.any {
                it.familyId == familyId && it.id != excluding && MedicationRules.isSameName(it.name, normalized)
            }
        if (duplicated) throw ApiError.MedicationNameDuplicated
        return normalized
    }

    // 처방

    override suspend fun createPrescription(
        petId: String,
        medicationId: String,
        draft: PrescriptionDraft,
    ): Prescription =
        mutex.withLock {
            failIfSimulated()
            val pet = ownPet(petId)
            val medication = seed.medications.firstOrNull { it.id == medicationId }
            if (medication?.familyId != pet.familyId) throw ApiError.NotFound
            val today = today()
            validate(draft, endFrom = draft.startDate)
            if (draft.startDate < today) throw ApiError.BadRequest
            requireNoOngoing(petId, medicationId)
            val prescription =
                Prescription(
                    id = newId("prescription"),
                    petId = petId,
                    medicationId = medicationId,
                    repeat = draft.repeat,
                    times = draft.times.sortedBy { it.time },
                    startDate = draft.startDate,
                    endDate = draft.endDate,
                    endedAt = null,
                )
            seed = seed.copy(prescriptions = seed.prescriptions + prescription)
            // 등록한 뒤의 시각만 복용이 된다(RX-12).
            addDoses(prescription, listOf(today, today.plusDays(1)), clock.instant())
            prescription.copy(hasRecords = false)
        }

    override suspend fun updatePrescription(
        prescriptionId: String,
        draft: PrescriptionDraft,
        nextDoseDate: LocalDate?,
    ): Prescription =
        mutex.withLock {
            failIfSimulated()
            val old = ownPrescription(prescriptionId)
            val today = today()
            if (!old.isOngoing(today)) throw ApiError.NotFound
            validate(draft, endFrom = maxOf(old.startDate, today))
            var anchor: LocalDate? = null
            if (draft.repeat is RepeatRule.EveryNDays) {
                if (nextDoseDate == null || nextDoseDate <= today) throw ApiError.BadRequest
                anchor = nextDoseDate
            }
            val prescription =
                old.copy(
                    repeat = draft.repeat,
                    times = draft.times.sortedBy { it.time },
                    endDate = draft.endDate,
                    hasRecords = null,
                    intervalStartDate = anchor,
                )
            replace(prescription)
            // 오늘의 복용은 그대로 두고 내일부터 바꾼다. 기록한 복용은 남긴다(RX-14, D-160).
            val tomorrow = today.plusDays(1)
            removeDoses(old.id) { FamilyCalendar.date(it.scheduledAt) >= tomorrow }
            addDoses(prescription, listOf(tomorrow), clock.instant())
            prescription.copy(hasRecords = hasRecords(old.id))
        }

    override suspend fun endPrescription(prescriptionId: String) {
        mutex.withLock {
            failIfSimulated()
            val old = ownPrescription(prescriptionId)
            val now = clock.instant()
            if (!old.isOngoing(today())) throw ApiError.NotFound
            replace(old.copy(endedAt = now))
            // 지난 시각의 복용과 기록은 남는다(RX-21).
            removeDoses(old.id) { it.scheduledAt > now }
        }
    }

    override suspend fun reactivatePrescription(
        prescriptionId: String,
        endDate: LocalDate?,
    ) {
        mutex.withLock {
            failIfSimulated()
            val old = ownPrescription(prescriptionId)
            val today = today()
            if (old.isOngoing(today)) throw ApiError.NotFound
            requireNoOngoing(old.petId, old.medicationId)
            val start = today.plusDays(1)
            if (endDate != null && endDate < start) throw ApiError.BadRequest
            val prescription =
                old.copy(startDate = start, endDate = endDate, endedAt = null, hasRecords = null, intervalStartDate = null)
            replace(prescription)
            addDoses(prescription, listOf(start), clock.instant())
        }
    }

    override suspend fun deletePrescription(prescriptionId: String) {
        mutex.withLock {
            failIfSimulated()
            val old = ownPrescription(prescriptionId)
            if (hasRecords(old.id)) throw ApiError.Conflict(ApiConflict.Stale)
            seed =
                seed.copy(
                    prescriptions = seed.prescriptions.filterNot { it.id == old.id },
                    doses = seed.doses.filterNot { it.prescriptionId == old.id },
                )
        }
    }

    private fun today(): LocalDate = FamilyCalendar.date(clock.instant())

    private fun hasRecords(prescriptionId: String): Boolean =
        // 취소하면 기록이 없는 것이다(PET-9, RX-20, D-158).
        seed.doses.any { it.prescriptionId == prescriptionId && it.activeRecord != null } ||
            // 시드의 지난 처방은 복용이 없지만 먹인 적이 있는 것으로 본다.
            prescriptionId == MockData.ID.RX_HEART_ENDED ||
            prescriptionId == MockData.ID.RX_HEART

    private fun ownPet(petId: String): Pet {
        val pet = seed.pets.firstOrNull { it.id == petId }
        if (pet == null || pet.starredAt != null) throw ApiError.NotFound
        requireMember(pet.familyId)
        return pet
    }

    private fun ownPrescription(id: String): Prescription {
        val prescription = seed.prescriptions.firstOrNull { it.id == id } ?: throw ApiError.NotFound
        ownPet(prescription.petId)
        return prescription
    }

    private fun replace(prescription: Prescription) {
        seed = seed.copy(prescriptions = seed.prescriptions.map { if (it.id == prescription.id) prescription else it })
    }

    private fun removeDoses(
        prescriptionId: String,
        where: (Dose) -> Boolean,
    ) {
        seed = seed.copy(doses = seed.doses.filterNot { it.prescriptionId == prescriptionId && it.history.isEmpty() && where(it) })
    }

    private fun requireNoOngoing(
        petId: String,
        medicationId: String,
    ) {
        val today = today()
        val taken = seed.prescriptions.any { it.petId == petId && it.medicationId == medicationId && it.isOngoing(today) }
        if (taken) throw ApiError.PrescriptionAlreadyActive
    }

    private fun validate(
        draft: PrescriptionDraft,
        endFrom: LocalDate,
    ) {
        val times = draft.times.map { it.time }
        val timesValid =
            times.isNotEmpty() &&
                times.toSet().size == times.size &&
                draft.times.all { it.amount > 0 && it.amount <= PrescriptionRules.AMOUNT_MAX }
        val repeatValid =
            when (val repeat = draft.repeat) {
                RepeatRule.Daily -> true
                is RepeatRule.Weekdays -> repeat.weekdays.isNotEmpty()
                is RepeatRule.EveryNDays -> repeat.intervalDays >= PrescriptionRules.INTERVAL_MIN
                is RepeatRule.MonthlyDay -> repeat.dayOfMonth in 1..31
            }
        val endValid = draft.endDate?.let { it >= endFrom } ?: true
        if (!timesValid || !repeatValid || !endValid) throw ApiError.BadRequest
    }

    private fun addDoses(
        prescription: Prescription,
        days: List<LocalDate>,
        now: Instant,
    ) {
        days
            .filter { day ->
                day >= prescription.startDate &&
                    (prescription.endDate?.let { day <= it } ?: true) &&
                    prescription.repeat.occurs(day, prescription.anchorDate)
            }.forEach { day ->
                prescription.times.forEach { slot ->
                    val scheduledAt = FamilyCalendar.instant(day, slot.time)
                    val exists = seed.doses.any { it.prescriptionId == prescription.id && it.scheduledAt == scheduledAt }
                    if (scheduledAt > now && !exists) {
                        seed =
                            seed.copy(
                                doses =
                                    seed.doses +
                                        Dose(
                                            id = newId("dose"),
                                            prescriptionId = prescription.id,
                                            petId = prescription.petId,
                                            medicationId = prescription.medicationId,
                                            scheduledAt = scheduledAt,
                                            amount = slot.amount,
                                            status = DoseStatus.PENDING,
                                            recordedBy = null,
                                            recordedAt = null,
                                            givenAt = null,
                                            skipReason = null,
                                            history = emptyList(),
                                        ),
                            )
                    }
                }
            }
    }

    // 가족과 반려동물

    /** 이름 규칙은 닉네임과 같다(FAM-10, MEM-7, MEM-8). */
    override suspend fun createFamily(name: String): Family =
        mutex.withLock {
            failIfSimulated()
            if (NicknameRules.validate(name) != null) throw ApiError.BadRequest
            val me = currentMember()
            val family = Family(newId("family"), name = NicknameRules.normalize(name), leaderId = me.id, members = listOf(me))
            seed = seed.copy(families = seed.families + family)
            family
        }

    /** 걸렸으면 코드를 찾기 전에 거절한다. 틀린 입력만 센다(FAM-21, 백엔드 spec 63 AC-5·AC-10). */
    override suspend fun checkInvite(code: String): InviteCheck =
        mutex.withLock {
            failIfSimulated()
            requireNotLimited()
            val family = seed.families.firstOrNull { usableCode(it.id) == code.uppercase() } ?: throw inviteFailure()
            if (isBanned(family.id)) throw ApiError.FamilyBanned
            InviteCheck(family.id, family.name, joined = isMine(family))
        }

    override suspend fun joinFamily(
        familyId: String,
        code: String,
    ): Family =
        mutex.withLock {
            failIfSimulated()
            requireNotLimited()
            val index = seed.families.indexOfFirst { it.id == familyId }
            if (index < 0 || usableCode(familyId) != code.uppercase()) throw inviteFailure()
            if (isBanned(familyId)) throw ApiError.FamilyBanned
            val family = seed.families[index]
            if (isMine(family)) return@withLock family
            val joined = family.copy(members = family.members + currentMember())
            seed = seed.copy(families = seed.families.toMutableList().also { it[index] = joined })
            notices[currentMemberId]?.removeAll { it.familyId == familyId }
            joined
        }

    /** 같은 가족 안에서 영문 대소문자만 다른 이름도 같은 이름이다. 별로 보낸 반려동물도 센다(PET-8). */
    override suspend fun registerPet(
        familyId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): Pet =
        mutex.withLock {
            failIfSimulated()
            requireMember(familyId)
            if (NicknameRules.validate(name) != null || icon !in PetIcons.all) throw ApiError.BadRequest
            val normalized = NicknameRules.normalize(name)
            if (seed.pets.any { it.familyId == familyId && it.name.lowercase() == normalized.lowercase() }) {
                throw ApiError.PetNameDuplicated
            }
            val pet = Pet(newId("pet"), familyId, species, name = normalized, icon = icon, starredAt = null)
            seed = seed.copy(pets = seed.pets + pet)
            pet
        }

    override suspend fun updatePet(
        familyId: String,
        petId: String,
        species: PetSpecies,
        name: String,
        icon: String,
    ): Pet =
        mutex.withLock {
            failIfSimulated()
            requireMember(familyId)
            val old = familyPet(familyId, petId, starred = false)
            if (NicknameRules.validate(name) != null || icon !in PetIcons.all) throw ApiError.BadRequest
            val normalized = NicknameRules.normalize(name)
            if (seed.pets.any { it.familyId == familyId && it.id != petId && it.name.lowercase() == normalized.lowercase() }) {
                throw ApiError.PetNameDuplicated
            }
            val pet = old.copy(species = species, name = normalized, icon = icon)
            replacePet(pet)
            pet
        }

    override suspend fun deletePet(
        familyId: String,
        petId: String,
    ) {
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            familyPet(familyId, petId, starred = false)
            if (seed.prescriptions.any { it.petId == petId && hasRecords(it.id) }) throw ApiError.PetHasRecords
            seed =
                seed.copy(
                    pets = seed.pets.filterNot { it.id == petId },
                    prescriptions = seed.prescriptions.filterNot { it.petId == petId },
                    doses = seed.doses.filterNot { it.petId == petId },
                )
        }
    }

    /** 진행 중인 처방을 끝내고, 놓침이 아닌 기록 없는 복용을 지운다(PET-6, 백엔드 spec 132·171). */
    override suspend fun starPet(
        familyId: String,
        petId: String,
    ) {
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            val pet = familyPet(familyId, petId, starred = false)
            val now = clock.instant()
            val today = today()
            seed =
                seed.copy(
                    doses =
                        seed.doses.filterNot {
                            it.petId == petId &&
                                it.activeRecord == null &&
                                TimeRules.unrecordedStatus(it.scheduledAt, now) != DoseStatus.MISSED
                        },
                    prescriptions =
                        seed.prescriptions.map {
                            if (it.petId == petId && it.isOngoing(today)) it.copy(endedAt = now) else it
                        },
                )
            replacePet(pet.copy(starredAt = now))
        }
    }

    override suspend fun unstarPet(
        familyId: String,
        petId: String,
    ) {
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            replacePet(familyPet(familyId, petId, starred = true).copy(starredAt = null))
        }
    }

    private fun familyPet(
        familyId: String,
        petId: String,
        starred: Boolean,
    ): Pet {
        val pet = seed.pets.firstOrNull { it.id == petId && it.familyId == familyId }
        if (pet == null || (pet.starredAt != null) != starred) throw ApiError.NotFound
        return pet
    }

    private fun replacePet(pet: Pet) {
        seed = seed.copy(pets = seed.pets.map { if (it.id == pet.id) pet else it })
    }

    override suspend fun removalNotices(): List<RemovalNotice> =
        mutex.withLock {
            failIfSimulated()
            notices[currentMemberId].orEmpty().toList()
        }

    override suspend fun confirmRemovalNotice(familyId: String) {
        mutex.withLock {
            failIfSimulated()
            val list = notices[currentMemberId]
            if (list == null || list.none { it.familyId == familyId }) throw ApiError.NotFound
            list.removeAll { it.familyId == familyId }
        }
    }

    // 가족 관리 (가족장)

    /** 영문 대문자와 숫자 6자리, 24시간 동안 쓴다. 이전 코드는 바로 쓸 수 없다(FAM-5, FAM-11, FAM-12). */
    override suspend fun createInvite(familyId: String): Invite =
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            val used =
                seed.invites.values
                    .map { it.code }
                    .toSet()
            var code: String
            do {
                code = (1..INVITE_CODE_LENGTH).map { CODE_CHARACTERS.random() }.joinToString("")
            } while (code in used)
            val invite = Invite(code, expiresAt = clock.instant().plusSeconds(INVITE_LIFETIME_SECONDS))
            seed = seed.copy(invites = seed.invites + (familyId to invite))
            invite
        }

    /** 내보내면 차단하고 안내를 남긴다. 가족장 자신은 409다(FAM-14, 백엔드 spec 62 AC-1~AC-3). */
    override suspend fun removeMember(
        familyId: String,
        memberId: String,
    ) {
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            if (memberId == currentMemberId) throw ApiError.Conflict(ApiConflict.Stale)
            val family = seed.families.firstOrNull { it.id == familyId }
            if (family == null || family.members.none { it.id == memberId }) throw ApiError.NotFound
            remove(memberId, familyId)
        }
    }

    /** 이름 규칙은 만들 때와 같다(FAM-10, 백엔드 spec 64 AC-1·AC-2). */
    override suspend fun renameFamily(
        familyId: String,
        name: String,
    ): Family =
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            if (NicknameRules.validate(name) != null) throw ApiError.BadRequest
            val index = seed.families.indexOfFirst { it.id == familyId }
            val renamed = seed.families[index].copy(name = NicknameRules.normalize(name))
            seed = seed.copy(families = seed.families.toMutableList().also { it[index] = renamed })
            renamed
        }

    /** 다른 구성원이 있으면 409다. 초대 코드와 차단 기록을 지우고, 내보내짐 안내는 남긴다(FAM-16, 백엔드 spec 64 AC-5~AC-8). */
    override suspend fun deleteFamily(familyId: String) {
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            if (seed.families
                    .first { it.id == familyId }
                    .members.size > 1
            ) {
                throw ApiError.Conflict(ApiConflict.Stale)
            }
            val petIds =
                seed.pets
                    .filter { it.familyId == familyId }
                    .map { it.id }
                    .toSet()
            seed =
                seed.copy(
                    families = seed.families.filterNot { it.id == familyId },
                    invites = seed.invites - familyId,
                    bans = seed.bans - familyId,
                    prescriptions = seed.prescriptions.filterNot { it.petId in petIds },
                    doses = seed.doses.filterNot { it.petId in petIds },
                )
        }
    }

    override suspend fun bans(familyId: String): List<BannedMember> =
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            seed.bans[familyId].orEmpty().mapNotNull { ban ->
                seed.members.firstOrNull { it.id == ban.memberId }?.let {
                    BannedMember(it.id, it.nickname, it.icon, ban.bannedAt)
                }
            }
        }

    /** 풀어도 구성원이 되지 않는다. 차단되지 않은 회원은 404다(FAM-15, 백엔드 spec 62 AC-9·AC-10). */
    override suspend fun unban(
        familyId: String,
        memberId: String,
    ) {
        mutex.withLock {
            failIfSimulated()
            requireLeader(familyId)
            val bans = seed.bans[familyId].orEmpty()
            if (bans.none { it.memberId == memberId }) throw ApiError.NotFound
            seed = seed.copy(bans = seed.bans + (familyId to bans.filterNot { it.memberId == memberId }))
        }
    }

    // 앱 안내 (#39)

    override suspend fun appNotice(): AppNotice =
        mutex.withLock {
            simulatedFailure?.let { throw it }
            notice
        }

    // 테스트와 디버그

    /** 다시 로그인하기 전까지 읽기와 가족·약 쓰기가 401이다. 기록 요청은 그대로다 */
    suspend fun simulateSessionExpiry() {
        mutex.withLock { isSessionExpired = true }
        sessionExpiry.expire()
    }

    suspend fun simulateSignedUpAccount() {
        mutex.withLock { socialAccountSignedUp = true }
    }

    suspend fun simulateNotice(value: AppNotice) {
        mutex.withLock { notice = value }
    }

    /** 지금 회원을 그 가족에서 내보낸 것처럼 만든다. 차단하고 안내를 남긴다(FAM-14, NOTI-6). */
    suspend fun simulateRemoval(familyId: String) {
        mutex.withLock { remove(currentMemberId, familyId) }
    }

    /** 로그인한 회원을 바꾼다. 내보내진 회원의 안내나 다시 참여를 확인하려고 쓴다. */
    suspend fun switchMember(memberId: String) {
        mutex.withLock { currentMemberId = memberId }
    }

    /** 콩이네를 태풍 혼자, 반려동물 없음, 초대 코드 없음으로 만든다(App-5-FamilyNew). */
    suspend fun simulateFreshFamily() {
        mutex.withLock {
            val index = seed.families.indexOfFirst { it.id == MockData.ID.FAMILY }
            if (index < 0) return@withLock
            val family = seed.families[index]
            val fresh = family.copy(members = family.members.filter { it.id == family.leaderId })
            val petIds =
                seed.pets
                    .filter { it.familyId == family.id }
                    .map { it.id }
                    .toSet()
            seed =
                seed.copy(
                    families = seed.families.toMutableList().also { it[index] = fresh },
                    pets = seed.pets.filterNot { it.familyId == family.id },
                    prescriptions = seed.prescriptions.filterNot { it.petId in petIds },
                    doses = seed.doses.filterNot { it.petId in petIds },
                    invites = seed.invites - family.id,
                    bans = seed.bans - family.id,
                )
        }
    }

    /** 그 가족의 초대 코드를 정한다. 시안의 코드와 남은 시간을 재현한다(App-5-Family). */
    suspend fun simulateInvite(
        familyId: String,
        code: String,
        expiresAt: Instant,
    ) {
        mutex.withLock { seed = seed.copy(invites = seed.invites + (familyId to Invite(code, expiresAt))) }
    }

    /** 로그인, 가입, 가족 읽기가 던질 오류. null이면 정상으로 돌아간다. */
    suspend fun simulateFailure(error: Exception?) {
        mutex.withLock { simulatedFailure = error }
    }

    /** 가족 읽기만 던질 오류. null이면 정상으로 돌아간다. */
    suspend fun simulateFamiliesFailure(error: Exception?) {
        mutex.withLock { simulatedFamiliesFailure = error }
    }

    /**
     * 다른 구성원이 지금 이 복용을 먼저 기록한 것처럼 만든다. 동시 기록(DOSE-3)을 재현한다.
     * 이미 기록이 있으면 409 이미 기록됨이다. 기록은 많아야 하나다(R-MED-11).
     */
    suspend fun simulateRecord(
        doseId: String,
        by: String,
        kind: DoseRecordKind,
    ) {
        mutex.withLock {
            val (index, dose) = findDose(doseId)
            dose.activeRecord?.let { throw ApiError.Conflict(ApiConflict.AlreadyRecorded(it)) }
            val record = DoseRecord(kind, by, clock.instant(), givenAt = null, skipReason = null, canceledAt = null)
            store(dose.recording(record), index)
        }
    }

    // 내부. 아래 함수는 mutex를 잡은 채로만 부른다.

    /** 동시 기록 시나리오(#22)는 내 요청보다 누나의 기록이 먼저 들어온 것으로 만든다(DOSE-3). */
    private fun recordFirstForConflict(doseId: String) {
        val kind =
            when (scenario) {
                MockScenario.CONFLICT_GIVEN -> DoseRecordKind.GIVEN
                MockScenario.CONFLICT_SKIPPED -> DoseRecordKind.SKIPPED
                else -> return
            }
        val (index, dose) = findDose(doseId)
        if (dose.activeRecord != null) return
        val record = DoseRecord(kind, MockData.ID.SISTER, clock.instant(), givenAt = null, skipReason = null, canceledAt = null)
        store(dose.recording(record), index)
    }

    private fun mockTokens(memberId: String) = AuthTokens(accessToken = "mock-access-$memberId", refreshToken = "mock-refresh-$memberId")

    private val kongine: Family
        get() = seed.families.firstOrNull { it.id == MockData.ID.FAMILY } ?: seed.families.first()

    private fun currentMember(): Member {
        if (currentMemberId in withdrawn) throw ApiError.Unauthorized
        return signedUpMember?.takeIf { it.id == currentMemberId }
            ?: seed.members.firstOrNull { it.id == currentMemberId }
            ?: throw ApiError.Unauthorized
    }

    /** 약과 복용의 목 데이터는 콩이네에만 있다. 내가 속한 다른 가족은 비어 있고, 모르는 가족은 404다(#21). */
    private fun hasSeed(familyId: String): Boolean {
        if (familyId == MockData.ID.FAMILY) return true
        requireMember(familyId)
        return false
    }

    private fun isMine(family: Family): Boolean = family.members.any { it.id == currentMemberId }

    private fun failIfSessionExpired() {
        if (isSessionExpired) throw ApiError.Unauthorized
    }

    /** 구성원이 아니거나 없는 가족이면 404다(백엔드 spec 107 AC-9). */
    private fun requireMember(familyId: String) {
        failIfSessionExpired()
        val family = seed.families.firstOrNull { it.id == familyId }
        if (family == null || !isMine(family)) throw ApiError.NotFound
    }

    private fun failIfSimulated() {
        failIfSessionExpired()
        simulatedFailure?.let { throw it }
    }

    private fun newId(prefix: String): String = "$prefix-new-${nextId++}"

    private fun isBanned(familyId: String): Boolean = seed.bans[familyId].orEmpty().any { it.memberId == currentMemberId }

    /** 가족장이 아니면 403, 구성원이 아니면 404다(FAM-9, 백엔드 spec 62 AC-4·AC-5). */
    private fun requireLeader(familyId: String) {
        requireMember(familyId)
        if (seed.families.firstOrNull { it.id == familyId }?.leaderId != currentMemberId) throw ApiError.Forbidden
    }

    /** 구성원에서 빼고 차단하고 안내를 남긴다(FAM-14, NOTI-6). */
    private fun remove(
        memberId: String,
        familyId: String,
    ) {
        val index = seed.families.indexOfFirst { it.id == familyId }
        if (index < 0) return
        val family = seed.families[index]
        val removed = family.copy(members = family.members.filterNot { it.id == memberId })
        seed =
            seed.copy(
                families = seed.families.toMutableList().also { it[index] = removed },
                bans = seed.bans + (familyId to seed.bans[familyId].orEmpty() + MockData.Ban(memberId, clock.instant())),
            )
        notices.getOrPut(memberId) { mutableListOf() } += RemovalNotice(familyId, family.name)
    }

    /** 지금 쓸 수 있는 그 가족의 코드. 만료됐으면 null이다(FAM-5). */
    private fun usableCode(familyId: String): String? {
        val invite = seed.invites[familyId] ?: return null
        return invite.code.takeIf { clock.instant() < invite.expiresAt }
    }

    /** 풀리는 시각이 되면 풀린다(백엔드 spec 63 AC-6). */
    private fun requireNotLimited() {
        val until = inviteBlockedUntil[currentMemberId] ?: return
        if (clock.instant() < until) throw ApiError.InviteLimited(until)
        inviteBlockedUntil.remove(currentMemberId)
    }

    /** 최근 10분 안의 틀린 입력이 5번이 되면 10분 동안 막는다. 막으면 앞의 입력은 세지 않는다(FAM-21, 백엔드 spec 63 AC-2·3·7). */
    private fun inviteFailure(): ApiError {
        val now = clock.instant()
        val recent = inviteFailures[currentMemberId].orEmpty().filter { Duration.between(it, now).seconds < INVITE_WINDOW_SECONDS }
        if (recent.size + 1 < INVITE_MAX_FAILURES) {
            inviteFailures[currentMemberId] = recent + now
            return ApiError.NotFound
        }
        inviteFailures[currentMemberId] = emptyList()
        val until = now.plusSeconds(INVITE_WINDOW_SECONDS)
        inviteBlockedUntil[currentMemberId] = until
        return ApiError.InviteLimited(until)
    }

    private companion object {
        /** FAM-21: 10분 동안 5번 */
        const val INVITE_WINDOW_SECONDS = 10 * 60L
        const val INVITE_MAX_FAILURES = 5

        /** FAM-5: 24시간 */
        const val INVITE_LIFETIME_SECONDS = 24 * 3600L

        /** FAM-11: 영문 대문자와 숫자 6자리 */
        const val INVITE_CODE_LENGTH = 6
        const val CODE_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    }

    private fun findDose(doseId: String): Pair<Int, Dose> {
        val index = seed.doses.indexOfFirst { it.id == doseId }
        if (index < 0) throw ApiError.NotFound
        return index to withCurrentStatus(seed.doses[index], clock.instant())
    }

    private fun store(
        dose: Dose,
        index: Int,
    ): Dose {
        seed = seed.copy(doses = seed.doses.toMutableList().also { it[index] = dose })
        return dose
    }

    /** 기록이 없는 복용의 상태는 지금 시각이 정한다(DOSE-5, R-MED-16). */
    private fun withCurrentStatus(
        dose: Dose,
        now: Instant,
    ): Dose =
        if (dose.activeRecord != null) {
            dose
        } else {
            dose.withoutRecord(TimeRules.unrecordedStatus(dose.scheduledAt, now), dose.history)
        }
}

private fun Dose.recording(record: DoseRecord): Dose =
    copy(
        status = if (record.kind == DoseRecordKind.GIVEN) DoseStatus.GIVEN else DoseStatus.SKIPPED,
        recordedBy = record.memberId,
        recordedAt = record.recordedAt,
        givenAt = record.givenAt,
        skipReason = record.skipReason,
        history = history + record,
    )

private fun Dose.cancelingActiveRecord(
    canceledAt: Instant,
    status: DoseStatus,
): Dose = withoutRecord(status, history.map { if (it.canceledAt == null) it.copy(canceledAt = canceledAt) else it })

/** 기록이 없는 상태로 바꾼다. */
private fun Dose.withoutRecord(
    status: DoseStatus,
    history: List<DoseRecord>,
): Dose = copy(status = status, recordedBy = null, recordedAt = null, givenAt = null, skipReason = null, history = history)
