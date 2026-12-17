package app.yakmeogeotgae.platform

import app.yakmeogeotgae.launch.LaunchOptions

/** 디버그 빌드가 실제 서버를 쓰는지(spec #44 AC-8). 시작 인자를 준 실행과 테스트는 목을 쓴다. */
fun usesServer(
    baseUrl: String,
    options: LaunchOptions,
    fingerprint: String?,
): Boolean = baseUrl.startsWith("https://") && options == LaunchOptions() && fingerprint != "robolectric"
