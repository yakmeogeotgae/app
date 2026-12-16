package app.yakmeogeotgae.core.data.api

import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.model.Invite
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * 목 API의 시드: 시안의 가족 콩이네(App-2-Home, D1-MedList)와 가족 바꾸기(B7)의 자취방, 참여해 볼 본가.
 * 날짜는 목 시계의 오늘에 맞춘다.
 */
object MockData {
    object ID {
        const val FAMILY = "family-kongine"

        /** 태풍과 엄마. 가족장 엄마(B7-FamilySwitch) */
        const val STUDIO = "family-studio"

        /** 아빠 혼자. 태풍이 참여해 볼 가족 */
        const val PARENTS = "family-parents"

        const val TAEPUNG = "member-taepung"
        const val SISTER = "member-sister"
        const val MOM = "member-mom"
        const val DAD = "member-dad"

        /** 콩이네에서 내보내진 회원(G8-Blocked) */
        const val MINSU = "member-minsu"

        /** 지난 기록에만 남은 탈퇴한 회원(MEM-15) */
        const val WITHDRAWN = "member-withdrawn"

        /** 별로 보낸 초코에게 남은 지난 복용 */
        const val DOSE_CHOCO_LEFT = "dose-choco-left"

        /** 목에서 가입으로 생기는 회원 */
        const val NEW_MEMBER = "m-new"

        const val KONGI = "pet-kongi"
        const val BORI = "pet-bori"
        const val CHOCO = "pet-choco"
        const val NABI = "pet-nabi"

        const val HEART = "med-heart"
        const val JOINT = "med-joint"
        const val KIDNEY = "med-kidney"
        const val EYE_DROP = "med-eye-drop"
        const val EAR_DROP = "med-ear-drop"
        const val APOQUEL = "med-apoquel"

        const val RX_HEART_ENDED = "rx-heart-ended"
        const val RX_HEART = "rx-heart-kongi"
        const val RX_JOINT = "rx-joint-kongi"
        const val RX_KIDNEY = "rx-kidney-kongi"
        const val RX_EYE_DROP = "rx-eye-drop-bori"
        const val RX_EAR_DROP = "rx-ear-drop-bori"

        /** 내일 새벽 시나리오(H5-LateNight)에만 있다 */
        const val THYROID = "med-thyroid"

        /** 내일 새벽 시나리오에만 있다. 내일부터 오전 0:30 */
        const val RX_THYROID = "rx-thyroid-bori"

        // 오늘 복용
        const val DOSE_HEART_AM = "dose-heart-0800"
        const val DOSE_EYE_DROP = "dose-eye-drop-0800"
        const val DOSE_JOINT = "dose-joint-1300"
        const val DOSE_EAR_DROP = "dose-ear-drop-1900"
        const val DOSE_HEART_PM = "dose-heart-2000"
        const val DOSE_KIDNEY = "dose-kidney-2200"

        /** 내일 새벽 시나리오의 내일 오전 0:30 복용 */
        const val DOSE_THYROID = "dose-thyroid-d1-0030"

        /** 내일 복용. 매일 처방만 있고 귀약(2일마다)은 없다 */
        fun tomorrow(todayId: String): String = "$todayId-d1"
    }

    /** 초대 코드. 콩이네는 쓸 수 있고, 자취방은 만료됐고, 본가는 쓸 수 있다(FAM-5) */
    object Code {
        const val KONGINE = "K7Q2MX"
        const val STUDIO_EXPIRED = "OLD123"
        const val PARENTS = "KG4A2P"
    }

    /** 시안을 찍은 시각: 2026-12-04 오후 8:10 (서울) */
    val designTime: Instant = FamilyCalendar.instant(LocalDate.of(2026, 12, 4), LocalTime.of(20, 10))

    internal data class Seed(
        val members: List<Member>,
        /** 첫 가족이 콩이네다. 약, 처방, 복용은 콩이네에만 있다 */
        val families: List<Family>,
        val pets: List<Pet>,
        val medications: List<Medication>,
        val prescriptions: List<Prescription>,
        val doses: List<Dose>,
        /** 가족 ID별 초대 코드 */
        val invites: Map<String, Invite>,
        /** 가족 ID별, 회원 ID별 참여 시각 */
        val joinedAt: Map<String, Map<String, Instant>>,
        /** 가족 ID별 차단된 회원. 내보낸 순서다(FAM-14) */
        val bans: Map<String, List<Ban>>,
    )

    internal data class Ban(
        val memberId: String,
        val bannedAt: Instant,
    )

    /** 지난 3일의 복용 하나 */
    private data class PastPlan(
        val id: String,
        val prescription: Prescription,
        val hour: Int,
        val member: String? = ID.MOM,
        val minute: Int = 5,
        val recordHour: Int = hour,
        val reason: String? = null,
    )

    /** 지난 3일의 복용(App-4-History, App-4-HistoryPet). 그저께의 신장 영양제만 놓쳤다. iOS `pastDoses`와 같다. */
    private fun pastDoses(
        today: LocalDate,
        prescriptions: List<Prescription>,
    ): List<Dose> {
        fun rx(id: String) = prescriptions.first { it.id == id }
        val heartAm = PastPlan(ID.DOSE_HEART_AM, rx(ID.RX_HEART), 8, member = ID.TAEPUNG, minute = 6)
        val eyeDrop = PastPlan(ID.DOSE_EYE_DROP, rx(ID.RX_EYE_DROP), 8, minute = 15)
        val joint = PastPlan(ID.DOSE_JOINT, rx(ID.RX_JOINT), 13, member = ID.SISTER)
        val earDrop = PastPlan(ID.DOSE_EAR_DROP, rx(ID.RX_EAR_DROP), 19, member = ID.SISTER)
        val heartPm = PastPlan(ID.DOSE_HEART_PM, rx(ID.RX_HEART), 20, member = ID.SISTER)
        val kidney = PastPlan(ID.DOSE_KIDNEY, rx(ID.RX_KIDNEY), 22, member = ID.DAD)
        val days =
            listOf(
                3L to listOf(heartAm, eyeDrop, joint, heartPm, kidney),
                2L to listOf(heartAm, eyeDrop, joint, earDrop, heartPm, kidney.copy(member = null)),
                1L to
                    listOf(
                        heartAm,
                        eyeDrop,
                        joint.copy(member = ID.DAD, reason = "병원에서 쉬래요"),
                        heartPm.copy(recordHour = 21, minute = 20),
                        kidney.copy(member = ID.WITHDRAWN, minute = 2),
                    ),
            )
        val past =
            days.flatMap { (ago, plans) ->
                val day = today.minusDays(ago)
                plans.map { plan -> pastDose(plan, day, ago) }
            }
        // 별로 보낸 초코의 남은 복용. 목록과 표시에 나오지 않는다(PET-10, AC-7)
        val left =
            Dose(
                id = ID.DOSE_CHOCO_LEFT,
                prescriptionId = "rx-choco-left",
                petId = ID.CHOCO,
                medicationId = ID.HEART,
                scheduledAt = FamilyCalendar.instant(today.minusDays(3), LocalTime.of(8, 0)),
                amount = 1.0,
                status = DoseStatus.PENDING,
                recordedBy = null,
                recordedAt = null,
                givenAt = null,
                skipReason = null,
                history = emptyList(),
            )
        return past + left
    }

    private fun pastDose(
        plan: PastPlan,
        day: LocalDate,
        ago: Long,
    ): Dose {
        val rx = plan.prescription
        val kind = if (plan.reason == null) DoseRecordKind.GIVEN else DoseRecordKind.SKIPPED
        val record =
            plan.member?.let { member ->
                DoseRecord(
                    kind = kind,
                    memberId = member,
                    recordedAt = FamilyCalendar.instant(day, LocalTime.of(plan.recordHour, plan.minute)),
                    givenAt = null,
                    skipReason = plan.reason,
                    canceledAt = null,
                )
            }
        return Dose(
            id = "${plan.id}-p$ago",
            // 신장 영양제는 지금 처방에 기록이 없어 삭제할 수 있어야 한다(RX-20). 지난 기록은 다른 처방의 것이다.
            prescriptionId = if (rx.id == ID.RX_KIDNEY) "rx-kidney-past" else rx.id,
            petId = rx.petId,
            medicationId = rx.medicationId,
            scheduledAt = FamilyCalendar.instant(day, LocalTime.of(plan.hour, 0)),
            amount = rx.times.firstOrNull { it.time.hour == plan.hour }?.amount ?: 0.0,
            status =
                when {
                    record == null -> DoseStatus.PENDING
                    kind == DoseRecordKind.GIVEN -> DoseStatus.GIVEN
                    else -> DoseStatus.SKIPPED
                },
            recordedBy = record?.memberId,
            recordedAt = record?.recordedAt,
            givenAt = null,
            skipReason = record?.skipReason,
            history = listOfNotNull(record),
        )
    }

    @Suppress("LongMethod")
    internal fun seed(
        now: Instant,
        scenario: MockScenario = MockScenario.DESIGN,
    ): Seed {
        val today = FamilyCalendar.date(now)

        fun at(
            hour: Int,
            minute: Int,
        ): Instant = FamilyCalendar.instant(today, LocalTime.of(hour, minute))

        // 아이콘은 App-5-Family 시안의 것이다.
        val members =
            listOf(
                Member(ID.TAEPUNG, nickname = "태풍", icon = "cloud"),
                Member(ID.SISTER, nickname = "누나", icon = "sun"),
                Member(ID.MOM, nickname = "엄마", icon = "flower"),
                Member(ID.DAD, nickname = "아빠", icon = "leaf"),
            )
        val minsu = Member(ID.MINSU, nickname = "민수", icon = "star")

        fun daysAgo(days: Long): Instant = FamilyCalendar.instant(today.minusDays(days), LocalTime.of(10, 0))
        val family = Family(ID.FAMILY, name = "콩이네", leaderId = ID.TAEPUNG, members = members)
        val studio = Family(ID.STUDIO, name = "자취방", leaderId = ID.MOM, members = listOf(members[2], members[0]))
        val parents = Family(ID.PARENTS, name = "본가", leaderId = ID.DAD, members = listOf(members[3]))
        val pets =
            listOf(
                Pet(ID.KONGI, ID.FAMILY, PetSpecies.DOG, name = "콩이", icon = "dog1", starredAt = null),
                Pet(ID.BORI, ID.FAMILY, PetSpecies.CAT, name = "보리", icon = "cat1", starredAt = null),
                Pet(
                    ID.CHOCO,
                    ID.FAMILY,
                    PetSpecies.DOG,
                    name = "초코",
                    icon = "dog2",
                    starredAt = FamilyCalendar.instant(today.minusDays(60), LocalTime.of(10, 0)),
                ),
                Pet(ID.NABI, ID.STUDIO, PetSpecies.CAT, name = "나비", icon = "cat2", starredAt = null),
            )
        val medications =
            listOf(
                Medication(ID.HEART, ID.FAMILY, name = "심장약", unit = DoseUnit.TABLET, memo = "밥 먹고 30분 뒤에 먹여요"),
                Medication(ID.JOINT, ID.FAMILY, name = "관절 영양제", unit = DoseUnit.PIECE, memo = null),
                Medication(ID.KIDNEY, ID.FAMILY, name = "신장 영양제", unit = DoseUnit.ML, memo = null),
                Medication(ID.EYE_DROP, ID.FAMILY, name = "눈약", unit = DoseUnit.DROP, memo = null),
                Medication(ID.EAR_DROP, ID.FAMILY, name = "귀약", unit = DoseUnit.DROP, memo = null),
                Medication(ID.APOQUEL, ID.FAMILY, name = "아포퀠 5.4mg", unit = DoseUnit.TABLET, memo = null),
            )
        val started = today.minusDays(30)

        fun time(
            hour: Int,
            amount: Double,
        ) = DoseTime(LocalTime.of(hour, 0), amount)

        fun prescription(
            id: String,
            petId: String,
            medicationId: String,
            repeat: RepeatRule,
            times: List<DoseTime>,
            endDate: LocalDate? = null,
        ) = Prescription(id, petId, medicationId, repeat, times, startDate = started, endDate = endDate, endedAt = null)

        val rxHeart = prescription(ID.RX_HEART, ID.KONGI, ID.HEART, RepeatRule.Daily, listOf(time(8, 0.5), time(20, 0.5)))
        val rxJoint = prescription(ID.RX_JOINT, ID.KONGI, ID.JOINT, RepeatRule.Daily, listOf(time(13, 1.0)))
        val rxKidney = prescription(ID.RX_KIDNEY, ID.KONGI, ID.KIDNEY, RepeatRule.Daily, listOf(time(22, 2.0)))
        val rxEyeDrop = prescription(ID.RX_EYE_DROP, ID.BORI, ID.EYE_DROP, RepeatRule.Daily, listOf(time(8, 1.0)))
        val rxEarDrop =
            prescription(
                ID.RX_EAR_DROP,
                ID.BORI,
                ID.EAR_DROP,
                RepeatRule.EveryNDays(2),
                listOf(time(19, 3.0)),
                endDate = today.plusDays(6),
            )

        // D2-MedDetail의 끝난 처방. 올해의 10월 1일부터 14일까지다
        val pastEnd = LocalDate.of(today.year, 10, 14)
        val rxHeartEnded =
            Prescription(
                ID.RX_HEART_ENDED,
                ID.BORI,
                ID.HEART,
                RepeatRule.Daily,
                listOf(time(9, 1.0)),
                startDate = LocalDate.of(today.year, 10, 1),
                endDate = pastEnd,
                endedAt = FamilyCalendar.instant(pastEnd.plusDays(1), LocalTime.MIDNIGHT),
            )

        fun dose(
            id: String,
            rx: Prescription,
            hour: Int,
            givenBy: String? = null,
            recordedAt: Instant? = null,
            minute: Int = 0,
            day: LocalDate = today,
        ): Dose {
            val amount = rx.times.firstOrNull { it.time.hour == hour && it.time.minute == minute }?.amount ?: 0.0
            val record =
                if (givenBy != null && recordedAt != null) {
                    DoseRecord(DoseRecordKind.GIVEN, givenBy, recordedAt, givenAt = null, skipReason = null, canceledAt = null)
                } else {
                    null
                }
            return Dose(
                id = id,
                prescriptionId = rx.id,
                petId = rx.petId,
                medicationId = rx.medicationId,
                scheduledAt = FamilyCalendar.instant(day, LocalTime.of(hour, minute)),
                amount = amount,
                status = if (record == null) DoseStatus.PENDING else DoseStatus.GIVEN,
                recordedBy = record?.memberId,
                recordedAt = record?.recordedAt,
                givenAt = null,
                skipReason = null,
                history = listOfNotNull(record),
            )
        }

        // 시나리오가 정한 오늘의 기록. 없으면 기록 전이다
        fun given(
            member: String,
            hour: Int,
            minute: Int,
        ): Pair<String, Instant>? =
            when (scenario) {
                MockScenario.MISSED -> null
                MockScenario.DESIGN, MockScenario.CONFLICT_GIVEN, MockScenario.CONFLICT_SKIPPED, MockScenario.NUDGE_WAITING ->
                    if (hour <
                        19
                    ) {
                        member to at(hour, minute)
                    } else {
                        null
                    }
                MockScenario.ALL_DONE, MockScenario.LATE_NIGHT -> member to at(hour, minute)
            }
        val records =
            listOf(
                given(ID.MOM, 8, 3),
                given(ID.MOM, 8, 4),
                given(ID.SISTER, 13, 10),
                given(ID.SISTER, 19, 20),
                given(ID.TAEPUNG, 20, 5),
                given(ID.DAD, 21, 50),
            )
        val todayPlan =
            listOf(
                Triple(ID.DOSE_HEART_AM, rxHeart, 8),
                Triple(ID.DOSE_EYE_DROP, rxEyeDrop, 8),
                Triple(ID.DOSE_JOINT, rxJoint, 13),
                Triple(ID.DOSE_EAR_DROP, rxEarDrop, 19),
                Triple(ID.DOSE_HEART_PM, rxHeart, 20),
                Triple(ID.DOSE_KIDNEY, rxKidney, 22),
            )
        val todayDoses =
            todayPlan.zip(records) { (id, rx, hour), record ->
                dose(id, rx, hour, givenBy = record?.first, recordedAt = record?.second)
            }
        // 내일: 매일 처방만 있다. 귀약은 2일마다라 내일은 없다.
        val tomorrow = today.plusDays(1)
        val tomorrowDoses =
            todayPlan
                .filter { (_, rx, _) -> rx.repeat == RepeatRule.Daily }
                .map { (id, rx, hour) -> dose(ID.tomorrow(id), rx, hour, day = tomorrow) }

        // 내일 새벽 시나리오의 갑상선약(보리, 내일 0:30)
        val thyroid =
            Prescription(
                ID.RX_THYROID,
                ID.BORI,
                ID.THYROID,
                RepeatRule.Daily,
                listOf(DoseTime(LocalTime.of(0, 30), 1.0)),
                startDate = tomorrow,
                endDate = null,
                endedAt = null,
            )
        val isLateNight = scenario == MockScenario.LATE_NIGHT
        val past = pastDoses(today, listOf(rxHeart, rxJoint, rxKidney, rxEyeDrop, rxEarDrop))
        val doses =
            past + todayDoses + tomorrowDoses +
                if (isLateNight) listOf(dose(ID.DOSE_THYROID, thyroid, 0, minute = 30, day = tomorrow)) else emptyList()

        return Seed(
            members = members + minsu,
            families = listOf(family, studio, parents),
            pets = pets,
            medications =
                if (isLateNight) {
                    medications + Medication(ID.THYROID, ID.FAMILY, name = "갑상선약", unit = DoseUnit.TABLET, memo = null)
                } else {
                    medications
                },
            prescriptions =
                listOf(rxHeart, rxJoint, rxKidney, rxEyeDrop, rxEarDrop, rxHeartEnded) + if (isLateNight) listOf(thyroid) else emptyList(),
            doses = doses,
            invites =
                mapOf(
                    ID.FAMILY to Invite(Code.KONGINE, expiresAt = now.plusSeconds(18 * 3600L)),
                    ID.STUDIO to Invite(Code.STUDIO_EXPIRED, expiresAt = now.minusSeconds(3600L)),
                    ID.PARENTS to Invite(Code.PARENTS, expiresAt = now.plusSeconds(20 * 3600L)),
                ),
            // 아빠의 콩이네 참여는 G9-MemberMenu 시안의 11월 20일(시안 시각의 14일 전)이다.
            joinedAt =
                mapOf(
                    ID.FAMILY to mapOf(ID.TAEPUNG to daysAgo(60), ID.SISTER to daysAgo(45), ID.MOM to daysAgo(30), ID.DAD to daysAgo(14)),
                    ID.STUDIO to mapOf(ID.MOM to daysAgo(90), ID.TAEPUNG to daysAgo(80)),
                    ID.PARENTS to mapOf(ID.DAD to daysAgo(100)),
                ),
            // 민수는 G8-Blocked 시안의 12월 1일(시안 시각의 3일 전)에 내보내졌다.
            bans = mapOf(ID.FAMILY to listOf(Ban(ID.MINSU, daysAgo(3)))),
        )
    }
}
