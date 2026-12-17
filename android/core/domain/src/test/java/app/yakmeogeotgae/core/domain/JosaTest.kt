package app.yakmeogeotgae.core.domain

import app.yakmeogeotgae.core.domain.Josa.Particle
import org.junit.Assert.assertEquals
import org.junit.Test

class JosaTest {
    @Test
    fun `숫자에 붙은 단위로 끝나면 단위를 읽은 소리를 따른다 (#68)`() {
        listOf(
            "약 5.4mg" to "약 5.4mg을",
            "약 ½g" to "약 ½g을",
            "약 1g" to "약 1g을",
            "약 50 mcg" to "약 50 mcg을",
            "약 2kg" to "약 2kg을",
            "시럽 5ml" to "시럽 5ml를",
            "시럽 5mL" to "시럽 5mL를",
            "Mg" to "Mg를",
        ).forEach { (name, expected) ->
            assertEquals(expected, Josa.attach(name, Particle.EUL_REUL))
        }
    }

    @Test
    fun `받침이 없는 이름에는 가, 를, 는, 예요를 붙인다 (#16 AC-9)`() {
        assertEquals("콩이가", Josa.attach("콩이", Particle.I_GA))
        assertEquals("초코를", Josa.attach("초코", Particle.EUL_REUL))
        assertEquals("보리는", Josa.attach("보리", Particle.EUN_NEUN))
        assertEquals("누나예요", Josa.attach("누나", Particle.IEYO_YEYO))
    }

    @Test
    fun `받침이 있는 이름에는 이, 을, 은, 이에요를 붙인다 (#16 AC-9)`() {
        assertEquals("태풍이", Josa.attach("태풍", Particle.I_GA))
        assertEquals("태풍을", Josa.attach("태풍", Particle.EUL_REUL))
        assertEquals("콩이네는", Josa.attach("콩이네", Particle.EUN_NEUN))
        assertEquals("심장약이에요", Josa.attach("심장약", Particle.IEYO_YEYO))
    }

    @Test
    fun `ㄹ 받침도 받침으로 센다 (#16 AC-9)`() {
        assertEquals("하늘이", Josa.attach("하늘", Particle.I_GA))
    }

    @Test
    fun `영문으로 끝나면 끝 글자의 한국어 읽기를 따른다 (#16 AC-10, MEM-8)`() {
        listOf(
            "Mom" to "Mom이",
            "Coco" to "Coco가",
            "Bell" to "Bell이",
            "Ben" to "Ben이",
            "Star" to "Star이",
            "MAX" to "MAX가",
            "Tom" to "Tom이",
        ).forEach { (name, expected) ->
            assertEquals(expected, Josa.attach(name, Particle.I_GA))
        }
    }

    @Test
    fun `숫자로 끝나면 숫자의 한국어 읽기를 따른다 (#16 AC-10, MEM-8)`() {
        listOf(
            "Mom2" to "Mom2가",
            "보리3" to "보리3이",
            "콩0" to "콩0이",
            "콩1" to "콩1이",
            "콩4" to "콩4가",
            "콩5" to "콩5가",
            "콩6" to "콩6이",
            "콩7" to "콩7이",
            "콩8" to "콩8이",
            "콩9" to "콩9가",
        ).forEach { (name, expected) ->
            assertEquals(expected, Josa.attach(name, Particle.I_GA))
        }
    }

    @Test
    fun `이름 뒤의 공백은 받침을 볼 때 빼고 붙인다 (#16 AC-9)`() {
        assertEquals("콩이를", Josa.attach("콩이 ", Particle.EUL_REUL))
    }

    @Test
    fun `빈 이름에는 받침이 없다고 본다`() {
        assertEquals("가", Josa.attach("", Particle.I_GA))
    }
}
