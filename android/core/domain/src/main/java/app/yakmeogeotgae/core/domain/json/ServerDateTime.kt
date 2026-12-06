package app.yakmeogeotgae.core.domain.json

import app.yakmeogeotgae.core.domain.time.FamilyCalendar
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit

private val dateTimeFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss").withResolverStyle(ResolverStyle.STRICT)
private val dateFormat = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

private inline fun <T> parse(
    text: String,
    what: String,
    block: (String) -> T,
): T =
    try {
        block(text)
    } catch (e: DateTimeParseException) {
        throw SerializationException("$what 형식이 아니다", e)
    }

/** 서버 시각: 오프셋 없는 `yyyy-MM-dd'T'HH:mm:ss`이고 서울 시각이다(백엔드 spec 10 AC-14·15). 쓸 때 초 아래 자리는 버린다. */
object ServerDateTimeSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ServerDateTime", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): Instant =
        parse(decoder.decodeString(), "서버 시각") {
            LocalDateTime.parse(it, dateTimeFormat).atZone(FamilyCalendar.zone).toInstant()
        }

    override fun serialize(
        encoder: Encoder,
        value: Instant,
    ) {
        val local = value.truncatedTo(ChronoUnit.SECONDS).atZone(FamilyCalendar.zone).toLocalDateTime()
        encoder.encodeString(dateTimeFormat.format(local))
    }
}

/** 가족 시간대의 날짜 `yyyy-MM-dd` */
object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalDate = parse(decoder.decodeString(), "yyyy-MM-dd") { LocalDate.parse(it, dateFormat) }

    override fun serialize(
        encoder: Encoder,
        value: LocalDate,
    ) = encoder.encodeString(dateFormat.format(value))
}

/** 하루 중 시각 `HH:mm` */
object LocalTimeSerializer : KSerializer<LocalTime> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("LocalTime", PrimitiveKind.STRING)

    override fun deserialize(decoder: Decoder): LocalTime = parse(decoder.decodeString(), "HH:mm") { LocalTime.parse(it, timeFormat) }

    override fun serialize(
        encoder: Encoder,
        value: LocalTime,
    ) = encoder.encodeString(timeFormat.format(value))
}
