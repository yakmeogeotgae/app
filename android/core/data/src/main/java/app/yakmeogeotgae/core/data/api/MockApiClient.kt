package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.data.auth.LoginResult
import app.yakmeogeotgae.core.data.auth.SignupResult
import app.yakmeogeotgae.core.domain.TimeRules
import app.yakmeogeotgae.core.domain.auth.AuthTokens
import app.yakmeogeotgae.core.domain.auth.SignupRequest
import app.yakmeogeotgae.core.domain.auth.SocialProvider
import app.yakmeogeotgae.core.domain.member.NicknameRules
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/**
 * 백엔드가 준비되기 전의 ApiClient. 서버의 판정을 [TimeRules]로 흉내 낸다.
 * 시드는 [MockData](콩이네)이고, 409·429·403·404·400을 실제와 같은 조건에서 낸다.
 * 요청은 [Mutex]로 하나씩 처리한다.
 *
 * @param clock 기본은 기기 시계. 시안을 재현하려면 `Clock.fixed(MockData.designTime, ZoneOffset.UTC)`
 * @param currentMemberId 로그인한 회원. 기본은 가족장 태풍
 * @param socialAccountSignedUp 로그인하는 소셜 계정이 이미 회원인지. `false`면 로그인이 가입을 요구한다
 */
class MockApiClient(
    private val clock: Clock = Clock.systemUTC(),
    private var currentMemberId: String = MockData.ID.TAEPUNG,
    private var socialAccountSignedUp: Boolean = true,
) : ApiClient {
    private val mutex = Mutex()

    /** 가입으로 생긴 회원. 속한 가족이 없다 */
    private var signedUpMember: Member? = null

    /** 정하면 로그인, 가입, 가족 읽기가 이 오류를 던진다. 오프라인과 5xx를 재현한다 */
    private var simulatedFailure: Exception? = null

    /** 정하면 가족 읽기만 이 오류를 던진다. 로그인 뒤 갈 곳을 정하지 못한 경우를 재현한다 */
    private var simulatedFamiliesFailure: Exception? = null
    private var seed: MockData.Seed = MockData.seed(clock.instant())

    /** 받는 사람마다 마지막으로 잔소리를 받은 시각(NOTI-16). 목은 가족이 하나다. */
    private val lastNudgeReceivedAt = mutableMapOf<String, Instant>()

    // 로그인과 가입

    override suspend fun login(
        provider: SocialProvider,
        providerToken: String,
    ): LoginResult =
        mutex.withLock {
            simulatedFailure?.let { throw it }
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

    override suspend fun me(): Member =
        mutex.withLock {
            signedUpMember?.takeIf { it.id == currentMemberId }
                ?: seed.members.firstOrNull { it.id == currentMemberId }
                ?: throw ApiError.Unauthorized
        }

    /** 지금 회원이 속한 가족. 가입으로 생긴 회원은 없다. 모르는 회원이면 401이다. */
    override suspend fun families(): List<Family> =
        mutex.withLock {
            (simulatedFailure ?: simulatedFamiliesFailure)?.let { throw it }
            when {
                seed.family.members.any { it.id == currentMemberId } -> listOf(seed.family)
                signedUpMember?.id == currentMemberId -> emptyList()
                else -> throw ApiError.Unauthorized
            }
        }

    override suspend fun pets(familyId: String): List<Pet> =
        mutex.withLock {
            requireFamily(familyId)
            seed.pets
        }

    override suspend fun medications(familyId: String): List<Medication> =
        mutex.withLock {
            requireFamily(familyId)
            seed.medications
        }

    override suspend fun prescriptions(familyId: String): List<Prescription> =
        mutex.withLock {
            requireFamily(familyId)
            seed.prescriptions
        }

    override suspend fun doses(
        familyId: String,
        date: LocalDate,
    ): List<Dose> =
        mutex.withLock {
            requireFamily(familyId)
            val now = clock.instant()
            seed.doses
                .filter { FamilyCalendar.date(it.scheduledAt) == date }
                .sortedBy { it.scheduledAt }
                .map { withCurrentStatus(it, now) }
        }

    override suspend fun invite(familyId: String): Invite? =
        mutex.withLock {
            requireFamily(familyId)
            seed.invite
        }

    // 기록

    override suspend fun give(
        doseId: String,
        givenAt: Instant?,
    ): Dose =
        mutex.withLock {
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

    override suspend fun nudge(
        doseId: String,
        recipientIds: List<String>,
        message: String,
    ): NudgeResult =
        mutex.withLock {
            val (_, dose) = findDose(doseId)
            val now = clock.instant()
            val memberIds =
                seed.family.members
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

            val sentTo = mutableListOf<String>()
            val waiting = mutableListOf<NudgeWait>()
            recipientIds.forEach { id ->
                val seconds = TimeRules.nudgeWaitSeconds(lastNudgeReceivedAt[id], now)
                if (seconds > 0) waiting += NudgeWait(id, seconds) else sentTo += id
            }
            if (sentTo.isEmpty()) throw ApiError.NudgeCooldown(waiting)
            sentTo.forEach { lastNudgeReceivedAt[it] = now }
            NudgeResult(sentTo = sentTo, waiting = waiting)
        }

    // 약

    override suspend fun deleteMedication(medicationId: String) {
        mutex.withLock {
            if (seed.medications.none { it.id == medicationId }) throw ApiError.NotFound
            if (currentMemberId != seed.family.leaderId) throw ApiError.Forbidden
            if (seed.prescriptions.any { it.medicationId == medicationId }) throw ApiError.Conflict(ApiConflict.Stale)
            seed = seed.copy(medications = seed.medications.filterNot { it.id == medicationId })
        }
    }

    // 테스트와 디버그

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

    private fun mockTokens(memberId: String) = AuthTokens(accessToken = "mock-access-$memberId", refreshToken = "mock-refresh-$memberId")

    private fun requireFamily(familyId: String) {
        if (familyId != seed.family.id) throw ApiError.NotFound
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
