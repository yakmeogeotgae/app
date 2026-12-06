package app.yakmeogeotgae.core.domain.pet

import app.yakmeogeotgae.core.domain.model.PetSpecies

/**
 * 반려동물 아이콘 코드(14-components 9절). 화면은 `:core:designsystem`의 `PetIcon`으로 바꾼다.
 * 백엔드는 임시로 `ICON_1~3`이다. 실제 API 연결(#44)에서 맞춘다. iOS `PetIcons`와 같다.
 */
object PetIcons {
    fun icons(species: PetSpecies): List<String> =
        when (species) {
            PetSpecies.DOG -> listOf("dog1", "dog2", "dog3", "dog4")
            PetSpecies.CAT -> listOf("cat1", "cat2", "cat3", "cat4")
        }

    val all: List<String> = PetSpecies.entries.flatMap(::icons)
}
