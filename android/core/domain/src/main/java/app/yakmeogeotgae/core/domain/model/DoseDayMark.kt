package app.yakmeogeotgae.core.domain.model

import app.yakmeogeotgae.core.domain.json.LocalDateSerializer
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** 달력 날짜의 표시(DOSE-10). 표시가 없는 날은 값이 없다. */
@Serializable
enum class DoseMark {
    /** 놓친 복용이 하나라도 있다 */
    MISSED,

    /** 모두 먹였거나 건너뛰었다 */
    COMPLETED,
}

@Serializable
data class DoseDayMark(
    @Serializable(with = LocalDateSerializer::class)
    val date: LocalDate,
    val mark: DoseMark,
)
