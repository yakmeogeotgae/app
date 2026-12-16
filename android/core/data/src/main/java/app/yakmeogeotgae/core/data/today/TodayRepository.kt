package app.yakmeogeotgae.core.data.today

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.api.NudgeWait
import app.yakmeogeotgae.core.domain.model.Dose
import app.yakmeogeotgae.core.domain.model.Family
import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant

/** 오늘 화면의 읽기와 기록. 던지는 오류는 모두 [AppError]다(취소는 그대로 다시 던진다). iOS `TodayRepository`와 같다. */
class TodayRepository(
    private val api: ApiClient,
) {
    /** 그 가족의 오늘과 내일의 복용, 반려동물, 약, 구성원. [now]가 오늘을 정한다. 내가 그 가족에 없으면 404다. */
    suspend fun load(
        family: Family,
        now: Instant,
    ): TodaySnapshot {
        val today = FamilyCalendar.date(now)
        return call {
            coroutineScope {
                val me = async { api.me() }
                val families = async { api.families() }
                val pets = async { api.pets(family.id) }
                val medications = async { api.medications(family.id) }
                val doses = async { api.doses(family.id, today) }
                val tomorrowDoses = async { api.doses(family.id, today.plusDays(1)) }
                val current = families.await().firstOrNull { it.id == family.id } ?: throw AppError.NotFound
                TodaySnapshot(
                    day = today,
                    doses = doses.await(),
                    tomorrowDoses = tomorrowDoses.await(),
                    pets = pets.await(),
                    medications = medications.await(),
                    members = current.members,
                    meId = me.await().id,
                )
            }
        }
    }

    /** 먹였어요. 누른 시각이 남는다(DOSE-2, DOSE-13) */
    suspend fun give(doseId: String): Dose = call { api.give(doseId, null) }

    /** 건너뛰기(DOSE-15). 사유가 없으면 null이다 */
    suspend fun skip(
        doseId: String,
        reason: String?,
    ): Dose = call { api.skip(doseId, reason) }

    /** 내 기록의 취소(DOSE-7). 되돌리기와 기록 시트가 쓴다 */
    suspend fun cancel(doseId: String): Dose = call { api.cancelRecord(doseId) }

    /** 그 가족에서 지금 잔소리를 받을 수 없는 사람(NOTI-16) */
    suspend fun nudgeWaits(familyId: String): List<NudgeWait> = call { api.nudgeWaits(familyId) }

    /** 잔소리(NOTI-4). 한 명이라도 대기 중이면 [AppError.Cooldown]이다 */
    suspend fun nudge(
        doseId: String,
        recipientIds: List<String>,
        message: String,
    ) = call { api.nudge(doseId, recipientIds, message) }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun <T> call(body: suspend () -> T): T =
        try {
            body()
        } catch (error: Exception) {
            // `from`은 CancellationException을 다시 던진다.
            throw AppError.from(error)
        }
}
