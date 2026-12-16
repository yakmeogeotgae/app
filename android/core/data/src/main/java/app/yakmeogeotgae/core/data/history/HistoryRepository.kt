package app.yakmeogeotgae.core.data.history

import app.yakmeogeotgae.core.data.api.ApiClient
import app.yakmeogeotgae.core.data.api.AppError
import app.yakmeogeotgae.core.data.today.TodaySnapshot
import app.yakmeogeotgae.core.domain.model.DoseDayMark
import app.yakmeogeotgae.core.domain.model.Family
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** 기록 탭의 서버 값 한 벌(#31). iOS `HistorySnapshot`과 같다. */
data class HistorySnapshot(
    /** 고른 달의 표시. 고른 반려동물이 있으면 그 반려동물의 것이다 */
    val marks: List<DoseDayMark>,
    /** 고른 날의 복용과 가족의 값. 고른 날이 없으면 `doses`가 비어 있다 */
    val day: TodaySnapshot,
    /** 오늘 복용의 예정 시각. 고른 날과 상관없이 다시 불러올 때를 정한다 */
    val todayScheduledAts: List<Instant>,
)

/** 기록 탭의 읽기. 던지는 오류는 모두 [AppError]다(취소는 그대로 다시 던진다). iOS `HistoryRepository`와 같다. */
class HistoryRepository(
    private val api: ApiClient,
) {
    @Suppress("TooGenericExceptionCaught")
    suspend fun load(
        family: Family,
        month: YearMonth,
        date: LocalDate?,
        petId: String?,
        today: LocalDate,
    ): HistorySnapshot =
        try {
            coroutineScope {
                val me = async { api.me() }
                val families = async { api.families() }
                val pets = async { api.pets(family.id) }
                val medications = async { api.medications(family.id) }
                val marks = async { api.doseMarks(family.id, month, petId) }
                val todayDoses = async { api.doses(family.id, today) }
                val doses =
                    when (date) {
                        null -> emptyList()
                        today -> todayDoses.await()
                        else -> api.doses(family.id, date)
                    }
                val current = families.await().firstOrNull { it.id == family.id } ?: throw AppError.NotFound
                HistorySnapshot(
                    marks = marks.await(),
                    day =
                        TodaySnapshot(
                            day = date ?: month.atDay(1),
                            doses = doses,
                            tomorrowDoses = emptyList(),
                            pets = pets.await(),
                            medications = medications.await(),
                            members = current.members,
                            meId = me.await().id,
                        ),
                    todayScheduledAts = todayDoses.await().map { it.scheduledAt },
                )
            }
        } catch (error: Exception) {
            // `from`은 CancellationException을 다시 던진다.
            throw AppError.from(error)
        }
}
