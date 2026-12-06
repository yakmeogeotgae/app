package app.yakmeogeotgae.core.domain.member

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NicknameRulesTest {
    @Test
    fun `앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄인다 (#19 AC-16, MEM-7)`() {
        assertEquals("콩이 누나", NicknameRules.normalize("  콩이   누나  "))
    }

    @Test
    fun `글자 수는 줄인 값의 코드 포인트 수다 (#19 AC-16, MEM-7)`() {
        assertEquals(5, NicknameRules.count("  콩이   누나 "))
        // 보충 평면 문자(이모지)는 UTF-16 두 칸이지만 코드 포인트 하나다.
        assertEquals(1, NicknameRules.count("🐶"))
    }

    @Test
    fun `빈 값과 공백만 있는 값은 빈 오류다 (#19 AC-17, MEM-7)`() {
        assertEquals(NicknameError.EMPTY, NicknameRules.validate(""))
        assertEquals(NicknameError.EMPTY, NicknameRules.validate("   "))
    }

    @Test
    fun `30자는 받고 31자는 길이 오류다 (#19 AC-18, MEM-7)`() {
        assertNull(NicknameRules.validate("가".repeat(29)))
        assertNull(NicknameRules.validate("가".repeat(30)))
        assertEquals(NicknameError.TOO_LONG, NicknameRules.validate("가".repeat(31)))
    }

    @Test
    fun `줄인 뒤 30자면 받는다 (#19 AC-18, MEM-7)`() {
        assertNull(NicknameRules.validate("  " + "a".repeat(30) + "  "))
    }

    @Test
    fun `한글, 영문, 숫자, 띄어쓰기는 받는다 (#19 AC-19, MEM-8)`() {
        listOf("누나", "Mom2", "콩이 누나").forEach { assertNull(it, NicknameRules.validate(it)) }
    }

    @Test
    fun `낱자, 기호, 이모지, 한자, 보이지 않는 문자는 문자 오류다 (#19 AC-19, MEM-8)`() {
        listOf("ㅋㅋ", "누나!", "누나🐶", "漢字", "누​나", "누 나", "누\t나").forEach {
            assertEquals(it, NicknameError.INVALID_CHARACTERS, NicknameRules.validate(it))
        }
    }

    @Test
    fun `오류가 여럿이면 문자 오류가 길이 오류보다 먼저다 (#19 AI가 정한 것)`() {
        assertEquals(NicknameError.INVALID_CHARACTERS, NicknameRules.validate("!".repeat(31)))
    }

    @Test
    fun `프로필 아이콘은 디자인의 회원 아이콘 8개다 (#19 MEM-11)`() {
        assertEquals(listOf("sun", "flower", "leaf", "cloud", "star", "moon", "heart", "drop"), ProfileIcons.all)
    }
}
