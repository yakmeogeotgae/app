package app.yakmeogeotgae.launch

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** 디버그 빌드의 시작 인자 [#19 "AI가 정한 것"] */
@RunWith(RobolectricTestRunner::class)
class LaunchOptionsReaderTest {
    @Test
    fun `인자가 없으면 기본값이다`() {
        assertEquals(LaunchOptions(), readLaunchOptions(Intent()))
        assertEquals(LaunchOptions(), readLaunchOptions(null))
    }

    @Test
    fun `인텐트 추가 값을 읽는다`() {
        val intent =
            Intent()
                .putExtra(LaunchOptions.Extras.SESSION, "member")
                .putExtra(LaunchOptions.Extras.SOCIAL_SIGNED_UP, true)
                .putExtra(LaunchOptions.Extras.SCREEN, "signupProfile")
                .putExtra(LaunchOptions.Extras.FILL_SAMPLE, true)
                .putExtra(LaunchOptions.Extras.NICKNAME, "누나!")

        assertEquals(
            LaunchOptions(
                session = LaunchSession.MEMBER,
                socialAccountSignedUp = true,
                screen = LaunchScreen.SIGNUP_PROFILE,
                fillsDesignSample = true,
                sampleNickname = "누나!",
            ),
            readLaunchOptions(intent),
        )
    }

    @Test
    fun `모르는 값은 없는 것으로 본다`() {
        val intent = Intent().putExtra(LaunchOptions.Extras.SESSION, "admin").putExtra(LaunchOptions.Extras.SCREEN, "home")

        assertEquals(LaunchOptions(), readLaunchOptions(intent))
    }

    @Test
    fun `가족 시작 화면과 목의 회원, 실패를 읽는다 (#20 "AI가 정한 것")`() {
        val intent =
            Intent()
                .putExtra(LaunchOptions.Extras.SCREEN, "joinConfirm")
                .putExtra(LaunchOptions.Extras.MEMBER, "mom")
                .putExtra(LaunchOptions.Extras.FAIL, true)

        assertEquals(
            LaunchOptions(screen = LaunchScreen.JOIN_CONFIRM, member = "mom", failsRequests = true),
            readLaunchOptions(intent),
        )
    }
}
