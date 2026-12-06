package app.yakmeogeotgae.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.PersistableBundle
import app.yakmeogeotgae.R

/**
 * 초대 코드를 클립보드에 넣고 시스템 공유 고르기 창으로 보낸다(#35 AC-7, AC-8).
 * 카카오 SDK(#41)가 붙기 전의 `카카오톡으로 보내기`다(spec #35 "AI가 정한 것"). iOS의 `copy`, `share` 클로저와 같다.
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
        val text = context.getString(R.string.family_tab_invite_share, inviterWithParticle, familyName, code)
        val send =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
        // 앱 문맥에서 여는 창이라 새 작업으로 연다.
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** `ClipDescription.EXTRA_IS_SENSITIVE`(API 33)의 값. minSdk 26에서도 같은 키를 쓴다 */
private const val EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE"
