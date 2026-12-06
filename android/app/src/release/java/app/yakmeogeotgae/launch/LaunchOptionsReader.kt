package app.yakmeogeotgae.launch

import android.content.Intent

/** 릴리스 빌드는 시작 인자를 읽지 않고 기본값을 쓴다(spec #19 "AI가 정한 것"). */
fun readLaunchOptions(
    @Suppress("UNUSED_PARAMETER") intent: Intent?,
): LaunchOptions = LaunchOptions()
