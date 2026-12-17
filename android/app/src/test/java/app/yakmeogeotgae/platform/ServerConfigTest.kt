package app.yakmeogeotgae.platform

import app.yakmeogeotgae.launch.LaunchOptions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerConfigTest {
    @Test
    fun `https 주소이고 시작 인자가 없으면 실제 서버를 쓴다 AC-8`() {
        assertTrue(usesServer("https://api.example.com", LaunchOptions(), "google/pixel"))
    }

    @Test
    fun `임시 값이거나 http거나 시작 인자가 있거나 테스트면 목을 쓴다 AC-8`() {
        assertFalse(usesServer("PLACEHOLDER_API_BASE_URL", LaunchOptions(), "google/pixel"))
        assertFalse(usesServer("http://api.example.com", LaunchOptions(), "google/pixel"))
        assertFalse(usesServer("https://api.example.com", LaunchOptions(fillsDesignSample = true), "google/pixel"))
        assertFalse(usesServer("https://api.example.com", LaunchOptions(), "robolectric"))
    }
}
