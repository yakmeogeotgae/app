@file:UseSerializers(ServerDateTimeSerializer::class, LocalDateSerializer::class, LocalTimeSerializer::class)

package app.yakmeogeotgae.core.data.api.live

import app.yakmeogeotgae.core.data.api.ApiError
import app.yakmeogeotgae.core.domain.json.LocalDateSerializer
import app.yakmeogeotgae.core.domain.json.LocalTimeSerializer
import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import app.yakmeogeotgae.core.domain.member.ProfileIcons
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseRecordKind
import app.yakmeogeotgae.core.domain.model.DoseStatus
import app.yakmeogeotgae.core.domain.model.DoseTime
import app.yakmeogeotgae.core.domain.model.DoseUnit
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.Pet
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.Prescription
import app.yakmeogeotgae.core.domain.model.RepeatRule
import app.yakmeogeotgae.core.domain.model.Weekday
import app.yakmeogeotgae.core.domain.pet.PetIcons
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.JsonElement
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// `shared/openapi.yaml`의 모양. 서버의 id는 숫자고 앱의 id는 문자열이다.

@Serializable
internal data class Envelope<T>(
    val data: T? = null,
)

@Serializable
internal data class ErrorEnvelope(
    val error: ErrorBody,
)

/** 검증 실패의 `data`는 목록이라 모양을 정하지 않고 받는다 */
@Serializable
internal data class ErrorBody(
    val code: String,
    val data: JsonElement? = null,
)

@Serializable
internal data class BlockedDto(
    val blockedUntil: Instant,
)

@Serializable
internal data class TokensDto(
    val accessToken: String,
    val refreshToken: String,
)

@Serializable
internal data class SignUpDto(
    val accessToken: String,
    val refreshToken: String,
    val member: MemberDto,
)

@Serializable
internal data class MemberDto(
    val id: Long,
    val nickname: String? = null,
    val profileIcon: String? = null,
    val leader: Boolean = false,
) {
    fun model() = Member(id.toString(), nickname, profileIcon?.let(WireIcon::profile))
}

@Serializable
internal data class FamilyDto(
    val id: Long,
    val name: String,
)

@Serializable
internal data class InvitedDto(
    val id: Long,
    val name: String,
    val joined: Boolean,
)

@Serializable
internal data class RemovalDto(
    val familyId: Long,
    val familyName: String,
)

@Serializable
internal data class InviteDto(
    val code: String,
    val expiresAt: Instant,
)

@Serializable
internal data class PetDto(
    val id: Long,
    val type: PetSpecies,
    val name: String,
    val icon: String,
) {
    fun model(
        familyId: String,
        starred: Boolean,
    ) = Pet(id.toString(), familyId, type, name, WireIcon.pet(icon, type), starredAt = null, starred = starred)
}

@Serializable
internal data class MedicineDto(
    val id: Long,
    val name: String,
    val unit: DoseUnit,
    val memo: String? = null,
) {
    fun model(familyId: String) = Medication(id.toString(), familyId, name, unit, memo)
}

@Serializable
internal data class DoseTimeDto(
    val time: LocalTime,
    val amount: Double,
)

@Serializable
internal data class PrescriptionDto(
    val id: Long,
    val petId: Long,
    val medicineId: Long,
    val progressStatus: String,
    val repeatType: String,
    val weekdays: List<String>? = null,
    val intervalDays: Int? = null,
    val intervalStartDate: LocalDate? = null,
    val dayOfMonth: Int? = null,
    val doseTimes: List<DoseTimeDto>,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
) {
    fun model(today: LocalDate): Prescription {
        val rule =
            when (repeatType) {
                "DAILY" -> RepeatRule.Daily
                "WEEKDAYS" -> RepeatRule.Weekdays(weekdays.orEmpty().mapNotNull(WireDay::weekday))
                "EVERY_N_DAYS" -> RepeatRule.EveryNDays(intervalDays ?: 1)
                "MONTHLY" -> RepeatRule.MonthlyDay(dayOfMonth ?: 1)
                else -> throw ApiError.Server
            }
        val ended = progressStatus == "ENDED"
        return Prescription(
            id = id.toString(),
            petId = petId.toString(),
            medicationId = medicineId.toString(),
            repeat = rule,
            times = doseTimes.map { DoseTime(it.time, it.amount) },
            startDate = startDate,
            // 일찍 끝낸 처방의 앞날인 끝나는 날은 기간에 보이지 않는다
            endDate = endDate?.takeUnless { ended && it >= today },
            endedAt = null,
            intervalStartDate = intervalStartDate,
            ended = ended,
        )
    }
}

@Serializable
internal data class RecorderDto(
    val memberId: Long? = null,
)

@Serializable
internal data class RecordDto(
    val type: DoseRecordKind,
    val recorder: RecorderDto,
    val recordedAt: Instant,
    val reason: String? = null,
) {
    /** 탈퇴한 회원은 id가 없다 */
    val memberId: String get() = recorder.memberId?.toString().orEmpty()

    fun model() = DoseRecord(type, memberId, recordedAt, givenAt = null, skipReason = reason, canceledAt = null)
}

@Serializable
internal data class DoseDto(
    val id: Long,
    val petId: Long,
    val medicineId: Long,
    val amount: Double,
    val scheduledAt: Instant,
    val progressStatus: DoseStatus,
    val record: RecordDto? = null,
) {
    fun model() =
        Dose(
            id = id.toString(),
            prescriptionId = "",
            petId = petId.toString(),
            medicationId = medicineId.toString(),
            scheduledAt = scheduledAt,
            amount = amount,
            status = progressStatus,
            recordedBy = record?.memberId,
            recordedAt = record?.recordedAt,
            givenAt = null,
            skipReason = record?.reason,
            history = listOfNotNull(record?.model()),
        )
}

@Serializable
internal data class ReceiverDto(
    val memberId: Long,
    val availableAt: Instant? = null,
)

/** 서버의 아이콘은 순번(`ICON_n`)이다. 회원은 [ProfileIcons]의, 반려동물은 종류 안의 순번이다. */
internal object WireIcon {
    fun profile(value: String): String = name(value, ProfileIcons.all)

    fun pet(
        value: String,
        species: PetSpecies,
    ): String = name(value, PetIcons.icons(species))

    fun value(
        icon: String,
        icons: List<String>,
    ): String = "ICON_${icons.indexOf(icon).coerceAtLeast(0) + 1}"

    private fun name(
        value: String,
        icons: List<String>,
    ): String = icons.getOrNull((value.removePrefix("ICON_").toIntOrNull() ?: 1) - 1) ?: icons.first()
}

internal object WireDay {
    fun name(day: Weekday): String = DayOfWeek.entries[day.ordinal].name

    fun weekday(name: String): Weekday? = Weekday.entries.firstOrNull { name(it) == name }
}

@Serializable
internal data class LoginBody(
    val provider: String,
    val providerToken: String,
)

@Serializable
internal data class RefreshBody(
    val refreshToken: String,
)

@Serializable
internal data class DeviceBody(
    val refreshToken: String,
    val deviceToken: String,
)

@Serializable
internal data class SignUpBody(
    val provider: String,
    val providerToken: String,
    val nickname: String,
    val profileIcon: String,
    val termsAgreed: Boolean,
    val privacyAgreed: Boolean,
    val ageConfirmed: Boolean,
)

@Serializable
internal data class ProfileBody(
    val nickname: String,
    val profileIcon: String,
)

@Serializable
internal data class LeaderBody(
    val familyId: Long,
    val memberId: Long,
)

@Serializable
internal data class WithdrawBody(
    val nextLeaders: List<LeaderBody>,
)

@Serializable
internal data class NameBody(
    val name: String,
)

@Serializable
internal data class CodeBody(
    val code: String,
)

@Serializable
internal data class PetBody(
    val type: PetSpecies,
    val name: String,
    val icon: String,
)

@Serializable
internal data class PetIdBody(
    val petId: Long,
)

@Serializable
internal data class MedicineBody(
    val name: String,
    val unit: DoseUnit,
    val memo: String?,
)

@Serializable
internal data class PrescriptionBody(
    val medicineId: Long? = null,
    val repeatType: String,
    val weekdays: List<String>? = null,
    val intervalDays: Int? = null,
    val dayOfMonth: Int? = null,
    val nextDoseDate: LocalDate? = null,
    val doseTimes: List<DoseTimeDto>,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
) {
    companion object {
        fun of(
            rule: RepeatRule,
            times: List<DoseTime>,
            endDate: LocalDate?,
            medicineId: Long? = null,
            startDate: LocalDate? = null,
            nextDoseDate: LocalDate? = null,
        ): PrescriptionBody {
            val base =
                PrescriptionBody(
                    medicineId = medicineId,
                    repeatType = "DAILY",
                    nextDoseDate = nextDoseDate,
                    doseTimes = times.map { DoseTimeDto(it.time, it.amount) },
                    startDate = startDate,
                    endDate = endDate,
                )
            return when (rule) {
                RepeatRule.Daily -> base
                is RepeatRule.Weekdays -> base.copy(repeatType = "WEEKDAYS", weekdays = rule.weekdays.map(WireDay::name))
                is RepeatRule.EveryNDays -> base.copy(repeatType = "EVERY_N_DAYS", intervalDays = rule.intervalDays)
                is RepeatRule.MonthlyDay -> base.copy(repeatType = "MONTHLY", dayOfMonth = rule.dayOfMonth)
            }
        }
    }
}

@Serializable
internal data class PrescriptionIdBody(
    val prescriptionId: Long,
)

@Serializable
internal data class GiveBody(
    val type: String = "GIVEN",
)

@Serializable
internal data class SkipBody(
    val reason: String?,
)

@Serializable
internal data class NudgeBody(
    val receiverIds: List<Long>,
    val phrase: String,
)
