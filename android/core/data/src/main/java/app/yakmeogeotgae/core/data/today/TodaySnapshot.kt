package app.yakmeogeotgae.core.data.today

import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.Medication
import app.yakmeogeotgae.core.domain.model.Member
import app.yakmeogeotgae.core.domain.model.Pet
import java.time.LocalDate

/** 오늘 화면을 그릴 서버 값 한 벌(#21). 화면의 글자와 판정은 앱이 이 값과 지금 시각으로 만든다. iOS `TodaySnapshot`과 같다. */
data class TodaySnapshot(
    /** 가족 시간대의 오늘 */
    val day: LocalDate,
    /** 오늘 예정된 복용, 예정 시각 순서 */
    val doses: List<Dose>,
    /** 내일 예정된 복용, 예정 시각 순서. 내일 새벽 구역과 내일 첫 약에 쓴다 */
    val tomorrowDoses: List<Dose>,
    /** 별로 보낸 반려동물도 있다 */
    val pets: List<Pet>,
    val medications: List<Medication>,
    /** 가족 구성원. 없는 회원의 기록은 탈퇴한 회원이다(MEM-15) */
    val members: List<Member>,
    /** 로그인한 회원 */
    val meId: String,
) {
    /** 한 복용을 서버의 새 값으로 바꾼 스냅숏 */
    fun replacing(dose: Dose): TodaySnapshot =
        copy(
            doses = doses.map { if (it.id == dose.id) dose else it },
            tomorrowDoses = tomorrowDoses.map { if (it.id == dose.id) dose else it },
        )
}
