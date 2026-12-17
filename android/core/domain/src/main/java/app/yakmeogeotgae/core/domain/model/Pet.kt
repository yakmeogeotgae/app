@file:UseSerializers(ServerDateTimeSerializer::class, LocalDateSerializer::class, LocalTimeSerializer::class)

package app.yakmeogeotgae.core.domain.model

import app.yakmeogeotgae.core.domain.json.LocalDateSerializer
import app.yakmeogeotgae.core.domain.json.LocalTimeSerializer
import app.yakmeogeotgae.core.domain.json.ServerDateTimeSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.Instant

/** 반려동물의 종류(PET-3). */
@Serializable
enum class PetSpecies { DOG, CAT }

/** 반려동물. 별로 보낸 반려동물은 `starredAt`이 있다(PET-6). */
@Serializable
data class Pet(
    val id: String,
    val familyId: String,
    val species: PetSpecies,
    val name: String,
    /** 준비된 아이콘의 이름(`dog1` …). 화면이 `PetIcon`으로 바꾼다. */
    val icon: String,
    val starredAt: Instant?,
    /** 서버는 보낸 시각을 주지 않아 시각과 따로 둔다(#44) */
    val starred: Boolean? = null,
) {
    val isStarred: Boolean get() = starred ?: (starredAt != null)
}
