package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate

/** `shared/time-rules-cases.json`. 두 앱의 테스트가 같은 파일을 읽는다. 사례를 테스트 코드에 복사하지 않는다. */
@Serializable
data class TimeRulesCases(
    val cases: List<Row>,
    val givenTimeRange: List<GivenTimeRange>,
    val afterCancel: List<AfterCancel>,
    val skip: List<Skip>,
    val cancel: List<Cancel>,
    val nudgeCooldown: List<NudgeCooldown>,
    val tomorrowDawn: List<TomorrowDawn>,
    val nextRefresh: List<NextRefresh>,
) {
    @Serializable
    data class TomorrowDawn(
        val scheduled: String,
        val now: String,
        val inTomorrowDawn: Boolean,
    )

    @Serializable
    data class NextRefresh(
        val scheduled: String,
        val now: String,
        val next: String,
    )

    @Serializable
    data class Row(
        val scheduled: String,
        val now: String,
        val row: String,
        val canRecord: Boolean,
        val canNudge: Boolean,
        val status: String,
    )

    @Serializable
    data class GivenTimeRange(
        val scheduled: String,
        val now: String,
        val earliest: String,
        val latest: String,
    )

    @Serializable
    data class AfterCancel(
        val scheduled: String,
        val cancelAt: String,
        val status: String,
    )

    @Serializable
    data class Skip(
        val scheduled: String,
        val now: String,
        val canSkip: Boolean,
    )

    @Serializable
    data class Cancel(
        val scheduled: String,
        val now: String,
        val isRecorder: Boolean,
        val canCancel: Boolean,
    )

    @Serializable
    data class NudgeCooldown(
        val lastReceivedAt: String?,
        val now: String,
        val waitSeconds: Int,
    )

    companion object {
        /** Gradle이 시스템 속성 `timeRulesCases`로 경로를 넘긴다(core/domain/build.gradle.kts). */
        private val json = Json { ignoreUnknownKeys = true }

        val shared: TimeRulesCases by lazy {
            val path = System.getProperty("timeRulesCases") ?: error("시스템 속성 timeRulesCases가 없다")
            json.decodeFromString(serializer(), File(path).readText())
        }

        /** 사례의 기준일. 예정 시각은 늘 이 날이다. */
        val baseDay: LocalDate = LocalDate.of(2026, 12, 4)

        /** `HH:mm[:ss]`, 앞에 `+1d ` 또는 `-1d `가 붙으면 기준일의 다음 날, 전날이다. */
        fun instant(text: String): Instant {
            val parts = text.split(" ")
            val (day, clock) =
                when (parts.size) {
                    1 -> baseDay to parts[0]
                    2 ->
                        when (parts[0]) {
                            "+1d" -> baseDay.plusDays(1) to parts[1]
                            "-1d" -> baseDay.minusDays(1) to parts[1]
                            else -> error("모르는 날짜 표시: $text")
                        }
                    else -> error("모르는 시각: $text")
                }
            val numbers = clock.split(":").map { it.toInt() }
            require(numbers.size == 2 || numbers.size == 3) { "모르는 시각: $text" }
            val seconds = numbers[0] * 3600L + numbers[1] * 60L + (numbers.getOrNull(2) ?: 0)
            return FamilyCalendar.startOfDay(day).plusSeconds(seconds)
        }
    }
}
