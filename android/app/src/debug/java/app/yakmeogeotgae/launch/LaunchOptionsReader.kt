package app.yakmeogeotgae.launch

import android.content.Intent
import app.yakmeogeotgae.core.data.api.MockScenario
import java.time.LocalTime
import java.time.format.DateTimeParseException

/**
 * 디버그 빌드의 시작 인자를 인텐트 추가 값에서 읽는다(spec #19 "AI가 정한 것").
 * `adb shell am start -n app.yakmeogeotgae/.MainActivity --es yakSession none --es yakScreen terms`
 * 모르는 값은 없는 것으로 본다. 릴리스 빌드의 짝은 아무것도 읽지 않는다(`src/release`).
 */
fun readLaunchOptions(intent: Intent?): LaunchOptions {
    if (intent == null) return LaunchOptions()
    return LaunchOptions(
        session = LaunchSession.of(intent.getStringExtra(LaunchOptions.Extras.SESSION)),
        socialAccountSignedUp = intent.getBooleanExtra(LaunchOptions.Extras.SOCIAL_SIGNED_UP, false),
        screen = LaunchScreen.of(intent.getStringExtra(LaunchOptions.Extras.SCREEN)),
        fillsDesignSample = intent.getBooleanExtra(LaunchOptions.Extras.FILL_SAMPLE, false),
        sampleNickname = intent.getStringExtra(LaunchOptions.Extras.NICKNAME),
        member = intent.getStringExtra(LaunchOptions.Extras.MEMBER),
        failsRequests = intent.getBooleanExtra(LaunchOptions.Extras.FAIL, false),
        dialog = LaunchDialog.of(intent.getStringExtra(LaunchOptions.Extras.DIALOG)),
        scenario = MockScenario.of(intent.getStringExtra(LaunchOptions.Extras.SCENARIO)),
        startTime = intent.getStringExtra(LaunchOptions.Extras.NOW)?.let(::parseTime),
        situation = DebugSituation.of(intent.getStringExtra(LaunchOptions.Extras.SITUATION)),
    )
}

/** `HH:mm`. 모르는 값은 없는 것으로 본다. */
private fun parseTime(value: String): LocalTime? =
    try {
        LocalTime.parse(value)
    } catch (_: DateTimeParseException) {
        null
    }
