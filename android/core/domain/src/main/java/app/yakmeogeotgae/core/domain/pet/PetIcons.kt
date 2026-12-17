package app.yakmeogeotgae.core.domain.pet

import app.yakmeogeotgae.core.domain.model.PetSpecies

/**
 * 반려동물 아이콘 코드(14-components 9절). 화면은 `:core:designsystem`의 `PetIcon`으로 바꾼다.
 * 백엔드는 `ICON_1~3`만 받아 종류별 넷째 아이콘은 저장하지 못한다(spec #44 "백엔드에 없는 것"). iOS `PetIcons`와 같다.
 */
object PetIcons {
    fun icons(species: PetSpecies): List<String> =
        when (species) {
            PetSpecies.DOG -> listOf("dog1", "dog2", "dog3", "dog4")
            PetSpecies.CAT -> listOf("cat1", "cat2", "cat3", "cat4")
        }

    val all: List<String> = PetSpecies.entries.flatMap(::icons)
}
