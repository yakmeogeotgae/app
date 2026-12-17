package app.yakmeogeotgae.platform

import android.content.Context
import app.yakmeogeotgae.launch.LaunchOptions

/**
 * 실제 카카오 SDK를 쓰는지(#41). 로그인과 공유가 함께 본다. 앱 키가 있어야 하고,
 * 시작 인자를 준 실행(화면 확인, 스크린샷)과 Robolectric 테스트는 쓰지 않는다. iOS의 `AppDependencies.live`와 같다.
 */
fun usesKakaoSdk(
    appKey: String?,
    options: LaunchOptions,
    fingerprint: String?,
): Boolean = appKey != null && options == LaunchOptions() && fingerprint != "robolectric"

fun socialLoginClientFor(
    usesKakao: Boolean,
    kakao: KakaoGateway,
    others: SocialLoginClient,
): SocialLoginClient = if (usesKakao) KakaoSocialLoginClient(kakao, others) else others

fun inviteSenderFor(
    usesKakao: Boolean,
    context: Context,
    kakao: KakaoGateway,
    system: SystemInviteSender,
): InviteSender = if (usesKakao) KakaoInviteSender(context, kakao, system) else system
