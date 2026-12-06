package app.yakmeogeotgae.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LegalLinksTest {
    @Test
    fun `https 주소는 그대로 연다 (#19 AI가 정한 것)`() {
        val links = LegalLinks.of(terms = "https://example.com/terms", privacy = "https://example.com/privacy")

        assertEquals("https://example.com/terms", links.terms)
        assertEquals("https://example.com/privacy", links.privacy)
    }

    @Test
    fun `임시 값, 빈 값, http, 호스트가 없는 주소는 열지 않는다 (#19 AI가 정한 것)`() {
        listOf("PLACEHOLDER_TERMS_URL", "", "http://example.com/terms", "https:///terms", "javascript:alert(1)", "not a url").forEach {
            assertNull(it, LegalLinks.of(terms = it, privacy = it).terms)
        }
    }
}
