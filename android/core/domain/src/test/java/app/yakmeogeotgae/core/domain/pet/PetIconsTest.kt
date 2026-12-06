package app.yakmeogeotgae.core.domain.pet

import app.yakmeogeotgae.core.domain.model.InviteCheck
import app.yakmeogeotgae.core.domain.model.PetSpecies
import app.yakmeogeotgae.core.domain.model.RemovalNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PetIconsTest {
    @Test
    fun `종류마다 아이콘 4개다 (#20 AC-12, 14-components 9절)`() {
        assertEquals(listOf("dog1", "dog2", "dog3", "dog4"), PetIcons.icons(PetSpecies.DOG))
        assertEquals(listOf("cat1", "cat2", "cat3", "cat4"), PetIcons.icons(PetSpecies.CAT))
        assertEquals(8, PetIcons.all.size)
    }

    @Test
    fun `확인 결과와 안내의 문자열에 가족 이름이 없다 (#20 AC-38)`() {
        assertFalse(InviteCheck("f1", "콩이네", joined = false).toString().contains("콩이네"))
        assertFalse(RemovalNotice("f1", "콩이네").toString().contains("콩이네"))
    }
}
