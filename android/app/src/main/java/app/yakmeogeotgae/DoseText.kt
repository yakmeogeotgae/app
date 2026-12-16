package app.yakmeogeotgae

import android.content.Context
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.designsystem.MemberIcon
import app.yakmeogeotgae.core.designsystem.PetIcon
import app.yakmeogeotgae.core.domain.medication.DoseAmount
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.DoseRecord
import app.yakmeogeotgae.core.domain.model.DoseUnit

// 오늘 화면과 기록 화면이 함께 쓰는 복용의 글자. 화면끼리는 서로 가져오지 않아 여기에 둔다(architecture.md 의존 방향).

/** 복용 줄에 쓰는 이름과 양의 글자 */
interface DoseNames {
    val withdrawnMember: String

    fun memberName(
        nickname: String,
        isMe: Boolean,
    ): String

    /** `심장약 0.5정` */
    fun doseTitle(
        medication: String,
        amount: Double,
        unit: DoseUnit,
    ): String
}

class ResourceDoseNames(
    private val context: Context,
) : DoseNames {
    override val withdrawnMember: String get() = context.getString(R.string.today_withdrawn_member)

    override fun memberName(
        nickname: String,
        isMe: Boolean,
    ): String = if (isMe) nickname + context.getString(R.string.today_me_suffix) else nickname

    override fun doseTitle(
        medication: String,
        amount: Double,
        unit: DoseUnit,
    ): String = context.getString(R.string.today_dose_title, medication, DoseAmount.text(amount), context.getString(unit.label))
}

fun petIcon(name: String?): PetIcon = PetIcon.entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: PetIcon.Dog1

/** `심장약 0.5정` */
fun TodaySnapshot.doseTitle(
    dose: Dose,
    text: DoseNames,
): String = medications.firstOrNull { it.id == dose.medicationId }?.let { text.doseTitle(it.name, dose.amount, it.unit) }.orEmpty()

/** 기록한 사람. [name]은 나면 ` (나)`를 붙이고 [nickname]은 붙이지 않는다. */
data class DoseRecorder(
    val icon: MemberIcon?,
    val name: String,
    val nickname: String,
)

/** 가족에 없거나 닉네임을 지운 회원은 탈퇴한 회원이다(MEM-15). */
fun TodaySnapshot.recorder(
    record: DoseRecord,
    text: DoseNames,
): DoseRecorder {
    val member = members.firstOrNull { it.id == record.memberId }
    val nickname = member?.nickname ?: return DoseRecorder(null, text.withdrawnMember, text.withdrawnMember)
    return DoseRecorder(
        icon = MemberIcon.entries.firstOrNull { it.name.equals(member.icon, ignoreCase = true) },
        name = text.memberName(nickname, isMe = record.memberId == meId),
        nickname = nickname,
    )
}
