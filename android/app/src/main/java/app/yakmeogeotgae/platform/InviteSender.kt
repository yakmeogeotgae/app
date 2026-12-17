package app.yakmeogeotgae.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import app.yakmeogeotgae.R

/**
 * 초대 코드를 클립보드에 넣고 시스템 공유 고르기 창으로 보낸다(#35 AC-7, AC-8).
 * 카카오 앱 키가 있으면 [KakaoInviteSender]가 `카카오톡으로 보내기`를 맡는다(#41). iOS의 `copy`, `share` 클로저와 같다.
 */
interface InviteSender {
    fun copy(code: String)

    /** `{닉네임}이 약먹었개 {가족}에 초대했어요. 초대 코드 {코드} · 24시간 동안 쓸 수 있어요`를 보낸다 */
    fun share(
        inviterWithParticle: String,
        familyName: String,
        code: String,
    )
}

class SystemInviteSender(
    private val context: Context,
) : InviteSender {
    override fun copy(code: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
        val clip = ClipData.newPlainText(context.getString(R.string.family_tab_invite_title), code)
        // 초대 코드는 참여 자격이라 클립보드 미리보기에서 가린다(Android 13부터 읽는 표시).
        clip.description.extras = PersistableBundle().apply { putBoolean(EXTRA_IS_SENSITIVE, true) }
        clipboard.setPrimaryClip(clip)
    }

    override fun share(
        inviterWithParticle: String,
        familyName: String,
        code: String,
    ) {
        send(context.inviteText(inviterWithParticle, familyName, code))
    }

    /** 시스템 공유 고르기 창으로 글을 보낸다 */
    fun send(text: String) {
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        // 앱 문맥에서 여는 창이라 새 작업으로 연다.
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

private fun Context.inviteText(
    inviterWithParticle: String,
    familyName: String,
    code: String,
): String = getString(R.string.family_tab_invite_share, inviterWithParticle, familyName, code)

/** `카카오톡으로 보내기`(10-exceptions 2절). 카카오톡으로 보내지 못하면 시스템 공유 창을 연다(spec #41 AC-8, AC-9). */
class KakaoInviteSender(
    private val context: Context,
    private val kakao: KakaoGateway,
    private val system: SystemInviteSender,
) : InviteSender {
    /** 카카오톡 공유는 서버 응답을 기다린다. 그동안 다시 누른 것은 무시한다 */
    private var isSending = false

    override fun copy(code: String) = system.copy(code)

    override fun share(
        inviterWithParticle: String,
        familyName: String,
        code: String,
    ) {
        val text = context.inviteText(inviterWithParticle, familyName, code)
        if (isSending) return
        isSending = true
        kakao.shareText(text) { sent ->
            isSending = false
            if (!sent) system.send(text)
        }
    }
}

/** `ClipDescription.EXTRA_IS_SENSITIVE`(API 33)의 값. minSdk 26에서도 같은 키를 쓴다 */
private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
