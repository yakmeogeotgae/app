@file:UseSerializers(ServerDateTimeSerializer::class, LocalDateSerializer::class, LocalTimeSerializer::class)

package app.yakmeogeotgae.core.domain.model

import app.yakmeogeotgae.core.domain.json.LocalDateSerializer
import app.yakmeogeotgae.core.domain.json.LocalTimeSerializer
import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** 가족의 초대 코드. `expiresAt`부터 쓸 수 없다(FAM-5, FAM-11). */
@Serializable
data class Invite(
    val code: String,
    val expiresAt: Instant,
)
